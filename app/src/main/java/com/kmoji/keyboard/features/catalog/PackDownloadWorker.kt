@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.features.catalog

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.kmoji.keyboard.BuildConfig
import com.kmoji.keyboard.KmojiApplication
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import com.kmoji.keyboard.data.remote.CatalogApiService
import com.kmoji.keyboard.data.remote.dto.PackManifestDto
import com.kmoji.keyboard.data.remote.dto.PackStickerDto
import com.kmoji.keyboard.data.repository.VietnameseTagNormalizer
import com.kmoji.keyboard.security.ImageFormat
import com.kmoji.keyboard.security.ImageMagicBytesValidator
import com.kmoji.keyboard.security.InputSanitizer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

data class PackDownloadConfig(
    val baseUrl: String = BuildConfig.CATALOG_BASE_URL,
    val allowCleartextForTests: Boolean = false,
    val maxDownloadBytes: Long = PackDownloadWorker.MAX_UNCOMPRESSED_BYTES,
    val maxUncompressedBytes: Long = PackDownloadWorker.MAX_UNCOMPRESSED_BYTES,
    val maxZipEntries: Int = PackDownloadWorker.MAX_ZIP_ENTRIES
)

data class PackDownloadDependencies(
    val database: KmojiDatabase,
    val fileStore: StickerFileStore,
    val okHttpClient: OkHttpClient,
    val config: PackDownloadConfig = PackDownloadConfig(),
    val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    val clockMs: () -> Long = { System.currentTimeMillis() }
)

private data class ValidatedInput(
    val packId: String,
    val downloadUrl: String,
    val expectedSha256: String,
    val expectedSizeBytes: Long
)

private data class WorkerError(
    val errorCode: String,
    val userMessage: String
)

private sealed interface StepOutcome<out T> {
    data class Ok<T>(val value: T) : StepOutcome<T>
    data class Err(val error: WorkerError) : StepOutcome<Nothing>
}

private data class PreparedPackInstall(
    val manifest: PackManifestDto,
    val stickers: List<StickerEntity>,
    val totalStickerBytes: Long
)

/**
 * WorkManager worker that downloads static catalog sticker packs with HTTP `Range` resume,
 * enforces storage checks, SHA-256 verification, Zip Slip and Zip Bomb guards, and commits
 * extracted packs atomically into Room + FTS4.
 */
class PackDownloadWorker(
    appContext: Context,
    workerParams: WorkerParameters,
    private val dependenciesProvider: () -> PackDownloadDependencies
) : CoroutineWorker(appContext, workerParams) {

    constructor(
        appContext: Context,
        workerParams: WorkerParameters
    ) : this(
        appContext = appContext,
        workerParams = workerParams,
        dependenciesProvider = { resolveAppDependencies(appContext) }
    )

    override suspend fun doWork(): Result {
        val deps = dependenciesProvider()
        return withContext(deps.ioDispatcher) {
            executeDownloadAndInstall(deps)
        }
    }

    private suspend fun executeDownloadAndInstall(deps: PackDownloadDependencies): Result {
        val validated = when (val inputResult = parseAndValidateInput(deps.config)) {
            is StepOutcome.Ok -> inputResult.value
            is StepOutcome.Err -> return failureResult(inputResult.error)
        }
        if (!deps.fileStore.hasEnoughStorage()) {
            return failureResult(WorkerError(ERROR_STORAGE_LOW, MSG_STORAGE_LOW))
        }

        val downloadsDir = File(applicationContext.cacheDir, DOWNLOADS_DIR_NAME).apply { mkdirs() }
        val partFile = deps.fileStore.resolveSafeSubpath(downloadsDir, "${validated.packId}$PART_SUFFIX")
        val stagingDir = deps.fileStore.resolveSafeSubpath(downloadsDir, "${validated.packId}$STAGING_SUFFIX")

        val downloadOutcome = downloadZipArchive(deps, validated, partFile)
        if (downloadOutcome is StepOutcome.Err) {
            return failureResult(downloadOutcome.error)
        }

        val verifyOutcome = verifyZipChecksumAndStorage(deps, validated.expectedSha256, partFile)
        if (verifyOutcome is StepOutcome.Err) {
            partFile.delete()
            return failureResult(verifyOutcome.error)
        }

        return extractAndCommitPack(deps, validated, partFile, stagingDir)
    }

    private fun parseAndValidateInput(config: PackDownloadConfig): StepOutcome<ValidatedInput> {
        val packId = inputData.getString(KEY_PACK_ID)?.trim().orEmpty()
        val rawUrl = inputData.getString(KEY_DOWNLOAD_URL)?.trim().orEmpty()
        val expectedSha = inputData.getString(KEY_EXPECTED_SHA256)?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val expectedSize = inputData.getLong(KEY_EXPECTED_SIZE_BYTES, 0L).coerceAtLeast(0L)

        if (!InputSanitizer.validatePackId(packId) || !SHA256_REGEX.matches(expectedSha)) {
            return StepOutcome.Err(WorkerError(ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE))
        }
        val resolvedUrl = try {
            CatalogApiService.resolveCatalogUrl(
                baseUrl = config.baseUrl,
                relativePath = rawUrl,
                requireHttps = !config.allowCleartextForTests
            )
        } catch (_: IllegalArgumentException) {
            return StepOutcome.Err(WorkerError(ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE))
        }
        return StepOutcome.Ok(
            ValidatedInput(
                packId = packId,
                downloadUrl = resolvedUrl,
                expectedSha256 = expectedSha,
                expectedSizeBytes = expectedSize
            )
        )
    }

    private suspend fun downloadZipArchive(
        deps: PackDownloadDependencies,
        input: ValidatedInput,
        partFile: File
    ): StepOutcome<Unit> {
        val downloader = PackZipDownloader(
            okHttpClient = deps.okHttpClient,
            fileStore = deps.fileStore,
            maxDownloadBytes = deps.config.maxDownloadBytes
        )
        return downloader.download(
            url = input.downloadUrl,
            partFile = partFile,
            expectedSha256 = input.expectedSha256,
            fallbackTotalBytes = input.expectedSizeBytes
        ) { downloadedBytes, totalBytes, percent ->
            setProgress(
                workDataOf(
                    KEY_PROGRESS_PERCENT to percent,
                    KEY_DOWNLOADED_BYTES to downloadedBytes,
                    KEY_TOTAL_BYTES to totalBytes
                )
            )
        }
    }

    private fun verifyZipChecksumAndStorage(
        deps: PackDownloadDependencies,
        expectedSha256: String,
        partFile: File
    ): StepOutcome<Unit> {
        val actualSha = try {
            deps.fileStore.calculateSha256(partFile)
        } catch (_: IOException) {
            return StepOutcome.Err(WorkerError(ERROR_DISK_IO, MSG_DISK_IO))
        }
        return when {
            !actualSha.equals(expectedSha256, ignoreCase = true) ->
                StepOutcome.Err(WorkerError(ERROR_CHECKSUM_MISMATCH, MSG_CHECKSUM_MISMATCH))
            !deps.fileStore.hasEnoughStorage() ->
                StepOutcome.Err(WorkerError(ERROR_STORAGE_LOW, MSG_STORAGE_LOW))
            else -> StepOutcome.Ok(Unit)
        }
    }

    private suspend fun extractAndCommitPack(
        deps: PackDownloadDependencies,
        input: ValidatedInput,
        partFile: File,
        stagingDir: File
    ): Result {
        val extractor = PackArchiveExtractor(
            fileStore = deps.fileStore,
            maxUncompressedBytes = deps.config.maxUncompressedBytes,
            maxZipEntries = deps.config.maxZipEntries
        )
        val nowMs = deps.clockMs()
        val extracted = when (val result = extractor.extractAndValidate(partFile, stagingDir, input.packId, nowMs)) {
            is StepOutcome.Ok -> result.value
            is StepOutcome.Err -> {
                cleanupQuietly(deps.fileStore, stagingDir)
                partFile.delete()
                return failureResult(result.error)
            }
        }

        val targetPackDir = deps.fileStore.packDir(input.packId)
        val backupDir = File(stagingDir.parentFile, "${input.packId}$BACKUP_SUFFIX")
        val swapOutcome = swapStagingIntoTarget(deps.fileStore, stagingDir, targetPackDir, backupDir)
        if (swapOutcome is StepOutcome.Err) {
            cleanupQuietly(deps.fileStore, stagingDir)
            partFile.delete()
            return failureResult(swapOutcome.error)
        }

        return commitDatabaseTransaction(deps, input, extracted, nowMs, targetPackDir, backupDir, partFile)
    }

    @Suppress("LongParameterList")
    private suspend fun commitDatabaseTransaction(
        deps: PackDownloadDependencies,
        input: ValidatedInput,
        prepared: PreparedPackInstall,
        nowMs: Long,
        targetPackDir: File,
        backupDir: File,
        partFile: File
    ): Result {
        return try {
            deps.database.withTransaction {
                val dao = deps.database.stickerDao()
                val existing = dao.getPackById(input.packId)
                val packEntity = StickerPackEntity(
                    packId = input.packId,
                    name = prepared.manifest.name.trim(),
                    author = prepared.manifest.author.trim(),
                    license = prepared.manifest.license.trim(),
                    attributionUrl = prepared.manifest.attributionUrl.trim(),
                    category = prepared.manifest.category.trim(),
                    sourceType = SOURCE_TYPE_CATALOG,
                    version = prepared.manifest.version,
                    coverPath = "${StickerFileStore.PACKS_DIR_NAME}/${input.packId}/${prepared.manifest.coverFile}",
                    isVisibleOnKeyboard = existing?.isVisibleOnKeyboard ?: true,
                    sortOrder = existing?.sortOrder ?: 0,
                    stickerCount = prepared.stickers.size,
                    sizeBytes = prepared.totalStickerBytes,
                    sha256 = input.expectedSha256,
                    installedAt = existing?.installedAt ?: nowMs,
                    updatedAt = nowMs
                )
                dao.insertPack(packEntity)
                dao.insertStickers(prepared.stickers)
            }
            cleanupQuietly(deps.fileStore, backupDir)
            partFile.delete()
            Result.success(
                workDataOf(
                    KEY_PACK_ID to input.packId,
                    KEY_STICKER_COUNT to prepared.stickers.size
                )
            )
        } catch (_: SQLiteException) {
            rollbackTargetSwap(deps.fileStore, targetPackDir, backupDir)
            partFile.delete()
            failureResult(WorkerError(ERROR_DISK_IO, MSG_DISK_IO))
        }
    }

    private fun swapStagingIntoTarget(
        fileStore: StickerFileStore,
        stagingDir: File,
        targetPackDir: File,
        backupDir: File
    ): StepOutcome<Unit> {
        return try {
            cleanupQuietly(fileStore, backupDir)
            targetPackDir.parentFile?.mkdirs()
            if (targetPackDir.exists()) {
                moveDirectory(fileStore, targetPackDir, backupDir)
            }
            moveDirectory(fileStore, stagingDir, targetPackDir)
            StepOutcome.Ok(Unit)
        } catch (_: IOException) {
            rollbackTargetSwap(fileStore, targetPackDir, backupDir)
            StepOutcome.Err(WorkerError(ERROR_DISK_IO, MSG_DISK_IO))
        }
    }

    private fun rollbackTargetSwap(
        fileStore: StickerFileStore,
        targetPackDir: File,
        backupDir: File
    ) {
        cleanupQuietly(fileStore, targetPackDir)
        if (!backupDir.exists()) {
            return
        }
        try {
            moveDirectory(fileStore, backupDir, targetPackDir)
        } catch (_: IOException) {
            cleanupQuietly(fileStore, backupDir)
        }
    }

    private fun moveDirectory(fileStore: StickerFileStore, source: File, dest: File) {
        if (source.renameTo(dest)) {
            return
        }
        source.copyRecursively(dest, overwrite = true)
        cleanupQuietly(fileStore, source)
    }

    private fun cleanupQuietly(fileStore: StickerFileStore, dir: File) {
        try {
            if (dir.exists()) {
                fileStore.deleteDirectoryRecursively(dir)
            }
        } catch (_: SecurityException) {
            // Outside app storage root; never delete.
        }
    }

    private fun failureResult(error: WorkerError): Result {
        return Result.failure(
            workDataOf(
                KEY_ERROR_CODE to error.errorCode,
                KEY_ERROR_MESSAGE to error.userMessage
            )
        )
    }

    companion object {
        const val KEY_PACK_ID = "pack_id"
        const val KEY_DOWNLOAD_URL = "download_url"
        const val KEY_EXPECTED_SHA256 = "expected_sha256"
        const val KEY_EXPECTED_SIZE_BYTES = "expected_size_bytes"
        const val KEY_PROGRESS_PERCENT = "progress_percent"
        const val KEY_DOWNLOADED_BYTES = "downloaded_bytes"
        const val KEY_TOTAL_BYTES = "total_bytes"
        const val KEY_ERROR_CODE = "error_code"
        const val KEY_ERROR_MESSAGE = "error_message"
        const val KEY_STICKER_COUNT = "sticker_count"

        const val ERROR_STORAGE_LOW = "KMOJI_ERR_STORAGE_LOW"
        const val ERROR_ZIP_SLIP = "KMOJI_ERR_ZIP_SLIP"
        const val ERROR_ZIP_BOMB = "KMOJI_ERR_ZIP_BOMB"
        const val ERROR_CHECKSUM_MISMATCH = "KMOJI_ERR_CHECKSUM_MISMATCH"
        const val ERROR_PACK_NOT_FOUND = CatalogApiService.ERROR_PACK_NOT_FOUND
        const val ERROR_NET_OFFLINE = CatalogApiService.ERROR_NET_OFFLINE
        const val ERROR_NET_TIMEOUT = CatalogApiService.ERROR_NET_TIMEOUT
        const val ERROR_CATALOG_PARSE = CatalogApiService.ERROR_CATALOG_PARSE
        const val ERROR_DISK_IO = "KMOJI_ERR_DISK_IO"

        const val MAX_UNCOMPRESSED_BYTES: Long = 30L * 1024L * 1024L
        const val MAX_ZIP_ENTRIES: Int = 100
        const val DOWNLOADS_DIR_NAME: String = "downloads"

        private const val PART_SUFFIX = ".zip.part"
        private const val STAGING_SUFFIX = "_staging"
        private const val BACKUP_SUFFIX = "_backup"
        private const val SOURCE_TYPE_CATALOG = "CATALOG"

        private const val MSG_STORAGE_LOW =
            "Bộ nhớ máy gần đầy (cần tối thiểu 50 MB). Vui lòng dọn bớt bộ nhớ."
        private const val MSG_CHECKSUM_MISMATCH =
            "Tệp tải về bị lỗi hoặc không trọn vẹn."
        private const val MSG_CATALOG_PARSE =
            "Không đọc được danh mục kho sticker."
        private const val MSG_DISK_IO =
            "Không thể ghi dữ liệu sticker vào bộ nhớ máy."

        private val SHA256_REGEX = Regex("^[0-9a-f]{64}$")

        fun uniqueWorkName(packId: String): String = "pack_download_$packId"

        fun buildInputData(
            packId: String,
            downloadUrl: String,
            expectedSha256: String,
            expectedSizeBytes: Long = 0L
        ): Data {
            return workDataOf(
                KEY_PACK_ID to packId,
                KEY_DOWNLOAD_URL to downloadUrl,
                KEY_EXPECTED_SHA256 to expectedSha256,
                KEY_EXPECTED_SIZE_BYTES to expectedSizeBytes
            )
        }

        fun createWorkRequest(
            packId: String,
            downloadUrl: String,
            expectedSha256: String,
            expectedSizeBytes: Long = 0L
        ): OneTimeWorkRequest {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            return OneTimeWorkRequestBuilder<PackDownloadWorker>()
                .setConstraints(constraints)
                .setInputData(buildInputData(packId, downloadUrl, expectedSha256, expectedSizeBytes))
                .build()
        }

        private fun resolveAppDependencies(context: Context): PackDownloadDependencies {
            val app = context.applicationContext as? KmojiApplication
                ?: error("PackDownloadWorker requires KmojiApplication or explicit PackDownloadDependencies")
            val container = app.appContainer
            return PackDownloadDependencies(
                database = container.database,
                fileStore = container.stickerFileStore,
                okHttpClient = CatalogApiService.createDefaultClient(),
                config = PackDownloadConfig(baseUrl = BuildConfig.CATALOG_BASE_URL)
            )
        }
    }
}

private class PackZipDownloader(
    private val okHttpClient: OkHttpClient,
    private val fileStore: StickerFileStore,
    private val maxDownloadBytes: Long
) {

    suspend fun download(
        url: String,
        partFile: File,
        expectedSha256: String,
        fallbackTotalBytes: Long,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit
    ): StepOutcome<Unit> {
        val existingOffset = if (partFile.isFile) partFile.length() else 0L
        return executeDownloadAttempt(
            url = url,
            partFile = partFile,
            existingOffset = existingOffset,
            expectedSha256 = expectedSha256,
            fallbackTotalBytes = fallbackTotalBytes,
            allowRangeResetRetry = true,
            onProgress = onProgress
        )
    }

    @Suppress("LongParameterList")
    private suspend fun executeDownloadAttempt(
        url: String,
        partFile: File,
        existingOffset: Long,
        expectedSha256: String,
        fallbackTotalBytes: Long,
        allowRangeResetRetry: Boolean,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit
    ): StepOutcome<Unit> {
        val requestBuilder = Request.Builder().url(url).get()
        if (existingOffset > 0L) {
            requestBuilder.header("Range", "bytes=$existingOffset-")
        }
        return try {
            okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                handleDownloadResponse(
                    response = response,
                    url = url,
                    partFile = partFile,
                    existingOffset = existingOffset,
                    expectedSha256 = expectedSha256,
                    fallbackTotalBytes = fallbackTotalBytes,
                    allowRangeResetRetry = allowRangeResetRetry,
                    onProgress = onProgress
                )
            }
        } catch (_: SocketTimeoutException) {
            StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_NET_TIMEOUT, MSG_NET_TIMEOUT))
        } catch (_: IOException) {
            StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_NET_OFFLINE, MSG_NET_OFFLINE))
        }
    }

    @Suppress("LongParameterList")
    private suspend fun handleDownloadResponse(
        response: Response,
        url: String,
        partFile: File,
        existingOffset: Long,
        expectedSha256: String,
        fallbackTotalBytes: Long,
        allowRangeResetRetry: Boolean,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit
    ): StepOutcome<Unit> {
        return when (response.code) {
            HttpURLConnection.HTTP_OK -> streamResponseToFile(
                response = response,
                partFile = partFile,
                append = false,
                initialBytes = 0L,
                fallbackTotalBytes = fallbackTotalBytes,
                onProgress = onProgress
            )
            HttpURLConnection.HTTP_PARTIAL -> streamResponseToFile(
                response = response,
                partFile = partFile,
                append = existingOffset > 0L,
                initialBytes = existingOffset,
                fallbackTotalBytes = fallbackTotalBytes,
                onProgress = onProgress
            )
            HTTP_RANGE_NOT_SATISFIABLE -> handleRangeNotSatisfiable(
                url = url,
                partFile = partFile,
                expectedSha256 = expectedSha256,
                fallbackTotalBytes = fallbackTotalBytes,
                allowRangeResetRetry = allowRangeResetRetry,
                onProgress = onProgress
            )
            else -> mapFailureStatus(response.code, partFile)
        }
    }

    @Suppress("LongParameterList")
    private suspend fun handleRangeNotSatisfiable(
        url: String,
        partFile: File,
        expectedSha256: String,
        fallbackTotalBytes: Long,
        allowRangeResetRetry: Boolean,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit
    ): StepOutcome<Unit> {
        if (partFile.isFile && fileStore.calculateSha256(partFile).equals(expectedSha256, ignoreCase = true)) {
            return StepOutcome.Ok(Unit)
        }
        partFile.delete()
        if (!allowRangeResetRetry) {
            return StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_DISK_IO, MSG_DISK_IO))
        }
        return executeDownloadAttempt(
            url = url,
            partFile = partFile,
            existingOffset = 0L,
            expectedSha256 = expectedSha256,
            fallbackTotalBytes = fallbackTotalBytes,
            allowRangeResetRetry = false,
            onProgress = onProgress
        )
    }

    @Suppress("LongParameterList")
    private suspend fun streamResponseToFile(
        response: Response,
        partFile: File,
        append: Boolean,
        initialBytes: Long,
        fallbackTotalBytes: Long,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit
    ): StepOutcome<Unit> {
        val body = response.body
            ?: return StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE))
        val declaredTotal = resolveTotalBytes(response, initialBytes, body.contentLength(), fallbackTotalBytes)
        if (declaredTotal > maxDownloadBytes) {
            partFile.delete()
            return StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_ZIP_BOMB, MSG_ZIP_BOMB))
        }
        val withinLimit = copyBoundedBody(body, partFile, append, initialBytes, declaredTotal, onProgress)
        if (!withinLimit) {
            partFile.delete()
            return StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_ZIP_BOMB, MSG_ZIP_BOMB))
        }
        return StepOutcome.Ok(Unit)
    }

    @Suppress("LongParameterList")
    private suspend fun copyBoundedBody(
        body: ResponseBody,
        partFile: File,
        append: Boolean,
        initialBytes: Long,
        declaredTotal: Long,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit
    ): Boolean {
        body.byteStream().use { input ->
            return writeBoundedStream(input, partFile, append, initialBytes, declaredTotal, onProgress)
        }
    }

    @Suppress("LongParameterList")
    private suspend fun writeBoundedStream(
        input: InputStream,
        partFile: File,
        append: Boolean,
        initialBytes: Long,
        declaredTotal: Long,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit
    ): Boolean {
        var totalWritten = initialBytes
        var lastPercent = -1
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        FileOutputStream(partFile, append).use { output ->
            var read = input.read(buffer)
            while (read != -1) {
                totalWritten += read
                if (totalWritten > maxDownloadBytes) {
                    return false
                }
                output.write(buffer, 0, read)
                val percent = computePercent(totalWritten, declaredTotal)
                if (percent != lastPercent) {
                    lastPercent = percent
                    onProgress(totalWritten, declaredTotal, percent)
                }
                read = input.read(buffer)
            }
        }
        return true
    }

    private fun resolveTotalBytes(
        response: Response,
        initialBytes: Long,
        contentLength: Long,
        fallbackTotalBytes: Long
    ): Long {
        val contentRangeTotal = response.header("Content-Range")
            ?.substringAfter('/', missingDelimiterValue = "")
            ?.toLongOrNull()
        return when {
            contentRangeTotal != null && contentRangeTotal > 0L -> contentRangeTotal
            contentLength > 0L -> initialBytes + contentLength
            else -> fallbackTotalBytes
        }
    }

    private fun computePercent(downloadedBytes: Long, totalBytes: Long): Int {
        if (totalBytes <= 0L) {
            return 0
        }
        return ((downloadedBytes * PERCENT_MAX) / totalBytes).toInt().coerceIn(0, PERCENT_MAX)
    }

    private fun mapFailureStatus(statusCode: Int, partFile: File): StepOutcome.Err {
        return when (statusCode) {
            HttpURLConnection.HTTP_NOT_FOUND -> {
                partFile.delete()
                StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_PACK_NOT_FOUND, MSG_PACK_NOT_FOUND))
            }
            HttpURLConnection.HTTP_CLIENT_TIMEOUT,
            HttpURLConnection.HTTP_UNAVAILABLE,
            HttpURLConnection.HTTP_GATEWAY_TIMEOUT ->
                StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_NET_TIMEOUT, MSG_NET_TIMEOUT))
            else ->
                StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE))
        }
    }

    companion object {
        private const val HTTP_RANGE_NOT_SATISFIABLE = 416
        private const val STREAM_BUFFER_SIZE = 8192
        private const val PERCENT_MAX = 100
        private const val MSG_NET_OFFLINE =
            "Không có kết nối mạng. Bạn vẫn dùng được các bộ sticker đã tải."
        private const val MSG_NET_TIMEOUT = "Kết nối quá chậm hoặc máy chủ tạm bận."
        private const val MSG_PACK_NOT_FOUND = "Bộ sticker này hiện không còn khả dụng."
        private const val MSG_CATALOG_PARSE = "Không đọc được danh mục kho sticker."
        private const val MSG_DISK_IO = "Không thể ghi dữ liệu sticker vào bộ nhớ máy."
        private const val MSG_ZIP_BOMB = "Gói sticker vượt quá giới hạn an toàn và đã bị chặn."
    }
}

private class PackArchiveExtractor(
    private val fileStore: StickerFileStore,
    private val maxUncompressedBytes: Long,
    private val maxZipEntries: Int
) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    fun extractAndValidate(
        zipFile: File,
        stagingDir: File,
        expectedPackId: String,
        nowMs: Long
    ): StepOutcome<PreparedPackInstall> {
        prepareCleanStagingDir(stagingDir)
        val unzipOutcome = extractZipSafely(zipFile, stagingDir)
        if (unzipOutcome is StepOutcome.Err) {
            return unzipOutcome
        }
        val manifest = when (val manifestResult = readAndValidateManifest(stagingDir, expectedPackId)) {
            is StepOutcome.Ok -> manifestResult.value
            is StepOutcome.Err -> return manifestResult
        }
        return validateExtractedAssets(stagingDir, manifest, nowMs)
    }

    private fun prepareCleanStagingDir(stagingDir: File) {
        if (stagingDir.exists()) {
            fileStore.deleteDirectoryRecursively(stagingDir)
        }
        stagingDir.mkdirs()
    }

    private fun extractZipSafely(zipFile: File, stagingDir: File): StepOutcome<Unit> {
        return try {
            ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zis ->
                extractAllEntries(zis, stagingDir.canonicalFile)
            }
        } catch (_: ZipException) {
            StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE))
        } catch (_: IOException) {
            StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_DISK_IO, MSG_DISK_IO))
        }
    }

    private fun extractAllEntries(zis: ZipInputStream, canonicalRoot: File): StepOutcome<Unit> {
        val rootPrefix = canonicalRoot.path + File.separator
        var entryCount = 0
        var totalExtractedBytes = 0L
        var entry = zis.nextEntry
        while (entry != null) {
            entryCount += 1
            if (entryCount > maxZipEntries) {
                return StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_ZIP_BOMB, MSG_ZIP_BOMB))
            }
            when (val step = extractSingleEntry(zis, entry, canonicalRoot, rootPrefix, totalExtractedBytes)) {
                is StepOutcome.Ok -> totalExtractedBytes = step.value
                is StepOutcome.Err -> return step
            }
            zis.closeEntry()
            entry = zis.nextEntry
        }
        return if (entryCount == 0) {
            StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE))
        } else {
            StepOutcome.Ok(Unit)
        }
    }

    private fun extractSingleEntry(
        zis: ZipInputStream,
        entry: ZipEntry,
        canonicalRoot: File,
        rootPrefix: String,
        currentTotalBytes: Long
    ): StepOutcome<Long> {
        val destFile = resolveZipDestination(canonicalRoot, rootPrefix, entry.name)
            ?: return StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_ZIP_SLIP, MSG_ZIP_SLIP))
        if (entry.isDirectory) {
            destFile.mkdirs()
            return StepOutcome.Ok(currentTotalBytes)
        }
        return writeEntryBounded(zis, destFile, currentTotalBytes)
    }

    private fun resolveZipDestination(canonicalRoot: File, rootPrefix: String, rawName: String): File? {
        if (!isSafeZipEntryName(rawName)) {
            return null
        }
        val target = File(canonicalRoot, rawName).canonicalFile
        return target.takeIf { it.path.startsWith(rootPrefix) }
    }

    private fun writeEntryBounded(
        zis: ZipInputStream,
        destFile: File,
        currentTotalBytes: Long
    ): StepOutcome<Long> {
        destFile.parentFile?.mkdirs()
        var runningTotal = currentTotalBytes
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        FileOutputStream(destFile).use { output ->
            var read = zis.read(buffer)
            while (read != -1) {
                runningTotal += read
                if (runningTotal > maxUncompressedBytes) {
                    return StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_ZIP_BOMB, MSG_ZIP_BOMB))
                }
                output.write(buffer, 0, read)
                read = zis.read(buffer)
            }
        }
        return StepOutcome.Ok(runningTotal)
    }

    private fun readAndValidateManifest(
        stagingDir: File,
        expectedPackId: String
    ): StepOutcome<PackManifestDto> {
        val manifestFile = File(stagingDir, MANIFEST_FILE_NAME)
        val rawText = readManifestTextOrError(manifestFile)
        val text = when (rawText) {
            is StepOutcome.Ok -> rawText.value
            is StepOutcome.Err -> return rawText
        }
        val manifest = parseManifestOrNull(text)
        val isValid = manifest != null &&
            manifest.schemaVersion == SUPPORTED_SCHEMA_VERSION &&
            manifest.packId == expectedPackId &&
            manifest.name.isNotBlank() &&
            manifest.stickers.isNotEmpty()
        return if (isValid && manifest != null) {
            StepOutcome.Ok(manifest)
        } else {
            StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE))
        }
    }

    private fun readManifestTextOrError(manifestFile: File): StepOutcome<String> {
        if (!manifestFile.isFile || manifestFile.length() == 0L || manifestFile.length() > MAX_MANIFEST_BYTES) {
            return StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE))
        }
        return try {
            StepOutcome.Ok(manifestFile.readText(Charsets.UTF_8))
        } catch (_: IOException) {
            StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_DISK_IO, MSG_DISK_IO))
        }
    }

    private fun parseManifestOrNull(rawText: String): PackManifestDto? {
        return try {
            json.decodeFromString<PackManifestDto>(rawText)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun validateExtractedAssets(
        stagingDir: File,
        manifest: PackManifestDto,
        nowMs: Long
    ): StepOutcome<PreparedPackInstall> {
        val coverFile = resolveSafeStagingFile(stagingDir, manifest.coverFile)
            ?: return StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_ZIP_SLIP, MSG_ZIP_SLIP))
        if (!isValidWebpFile(coverFile)) {
            return StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE))
        }

        val entities = ArrayList<StickerEntity>(manifest.stickers.size)
        var totalSizeBytes = 0L
        for ((index, stickerDto) in manifest.stickers.withIndex()) {
            when (val outcome = buildValidatedSticker(stagingDir, manifest.packId, stickerDto, index + 1, nowMs)) {
                is StepOutcome.Ok -> {
                    entities.add(outcome.value)
                    totalSizeBytes += outcome.value.sizeBytes
                }
                is StepOutcome.Err -> return outcome
            }
        }
        return StepOutcome.Ok(PreparedPackInstall(manifest, entities, totalSizeBytes))
    }

    private fun buildValidatedSticker(
        stagingDir: File,
        packId: String,
        dto: PackStickerDto,
        fallbackPosition: Int,
        nowMs: Long
    ): StepOutcome<StickerEntity> {
        val stickerFile = resolveSafeStagingFile(stagingDir, dto.file)
            ?: return StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_ZIP_SLIP, MSG_ZIP_SLIP))
        if (dto.stickerId.isBlank() || !isValidWebpFile(stickerFile)) {
            return StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE))
        }
        val actualSha = fileStore.calculateSha256(stickerFile)
        val expectedSha = dto.sha256.trim()
        if (expectedSha.isNotEmpty() && !actualSha.equals(expectedSha, ignoreCase = true)) {
            return StepOutcome.Err(WorkerError(PackDownloadWorker.ERROR_CHECKSUM_MISMATCH, MSG_CHECKSUM_MISMATCH))
        }
        return StepOutcome.Ok(toStickerEntity(packId, dto, stickerFile, actualSha, fallbackPosition, nowMs))
    }

    @Suppress("LongParameterList")
    private fun toStickerEntity(
        packId: String,
        dto: PackStickerDto,
        stickerFile: File,
        actualSha: String,
        fallbackPosition: Int,
        nowMs: Long
    ): StickerEntity {
        val tagsRaw = VietnameseTagNormalizer.cleanRawTags(dto.tags.joinToString(", "))
        val tagsNormalized = VietnameseTagNormalizer.normalize(tagsRaw)
        return StickerEntity(
            stickerId = dto.stickerId,
            packId = packId,
            filePath = "${StickerFileStore.PACKS_DIR_NAME}/$packId/${dto.file}",
            fileSha256 = actualSha,
            mimeType = dto.mimeType.ifBlank { DEFAULT_MIME_TYPE },
            width = dto.width.takeIf { it > 0 } ?: DEFAULT_STICKER_SIZE_PX,
            height = dto.height.takeIf { it > 0 } ?: DEFAULT_STICKER_SIZE_PX,
            sizeBytes = stickerFile.length(),
            tagsRaw = tagsRaw,
            tagsNormalized = tagsNormalized,
            isFavorite = false,
            position = dto.position.takeIf { it > 0 } ?: fallbackPosition,
            createdAt = nowMs
        )
    }

    private fun resolveSafeStagingFile(stagingDir: File, relativePath: String): File? {
        return try {
            fileStore.resolveSafeSubpath(stagingDir, relativePath)
        } catch (_: SecurityException) {
            null
        }
    }

    private fun isValidWebpFile(file: File): Boolean {
        if (!file.isFile || file.length() < WEBP_HEADER_BYTES) {
            return false
        }
        val header = ByteArray(WEBP_HEADER_BYTES)
        file.inputStream().use { input ->
            if (input.read(header) < WEBP_HEADER_BYTES) {
                return false
            }
        }
        return ImageMagicBytesValidator.detectFormat(header) == ImageFormat.WEBP
    }

    private fun isSafeZipEntryName(rawName: String): Boolean {
        val invalid = rawName.isBlank() ||
            rawName.contains('\u0000') ||
            rawName.contains('\\') ||
            rawName.startsWith('/') ||
            WINDOWS_DRIVE_PREFIX.containsMatchIn(rawName)
        if (invalid) {
            return false
        }
        val trimmed = rawName.trimEnd('/')
        return trimmed.isNotEmpty() &&
            trimmed.split('/').none { it.isEmpty() || it == "." || it == ".." }
    }

    companion object {
        private const val SUPPORTED_SCHEMA_VERSION = 1
        private const val MANIFEST_FILE_NAME = "pack.json"
        private const val MAX_MANIFEST_BYTES = 1L * 1024L * 1024L
        private const val STREAM_BUFFER_SIZE = 8192
        private const val WEBP_HEADER_BYTES = 12
        private const val DEFAULT_MIME_TYPE = "image/webp"
        private const val DEFAULT_STICKER_SIZE_PX = 512

        private const val MSG_ZIP_SLIP =
            "Gói sticker không hợp lệ và đã bị chặn vì lý do an toàn."
        private const val MSG_ZIP_BOMB =
            "Gói sticker vượt quá giới hạn an toàn và đã bị chặn."
        private const val MSG_CHECKSUM_MISMATCH =
            "Tệp tải về bị lỗi hoặc không trọn vẹn."
        private const val MSG_CATALOG_PARSE =
            "Không đọc được danh mục kho sticker."
        private const val MSG_DISK_IO =
            "Không thể ghi dữ liệu sticker vào bộ nhớ máy."

        private val WINDOWS_DRIVE_PREFIX = Regex("^[A-Za-z]:")
    }
}
