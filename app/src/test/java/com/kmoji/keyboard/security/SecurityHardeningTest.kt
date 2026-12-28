@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.security

import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.PersistableBundle
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.core.content.FileProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.KmojiFileProvider
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import com.kmoji.keyboard.data.repository.StickerRepository
import com.kmoji.keyboard.data.repository.UtilityRepository
import com.kmoji.keyboard.features.catalog.PackDownloadConfig
import com.kmoji.keyboard.features.catalog.PackDownloadDependencies
import com.kmoji.keyboard.features.catalog.PackDownloadWorker
import com.kmoji.keyboard.features.studio.ImageImportHelper
import com.kmoji.keyboard.features.studio.ImageImportResult
import com.kmoji.keyboard.ime.clipboard.ClipboardMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SecurityHardeningTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var database: KmojiDatabase
    private lateinit var fileStore: StickerFileStore
    private lateinit var gifCacheStore: GifCacheStore
    private lateinit var pngCacheStore: PngCacheStore
    private lateinit var stickerRepository: StickerRepository
    private lateinit var utilityRepository: UtilityRepository
    private lateinit var server: MockWebServer
    private lateinit var testScope: CoroutineScope
    private var originalAppFlags: Int = 0
    private var availableStorageBytes: Long = DEFAULT_STORAGE_BYTES
    private var fakeNowMs: Long = BASE_TIMESTAMP_MS

    @Before
    fun setUp() {
        resetFileProviderCache()
        context = RuntimeEnvironment.getApplication()
        originalAppFlags = context.applicationInfo.flags
        database = KmojiDatabase.createInMemory(context)
        availableStorageBytes = DEFAULT_STORAGE_BYTES
        fakeNowMs = BASE_TIMESTAMP_MS
        fileStore = StickerFileStore(context) { availableStorageBytes }
        gifCacheStore = GifCacheStore.create(context)
        pngCacheStore = PngCacheStore.create(context)
        stickerRepository = StickerRepository(
            database = database,
            stickerFileStore = fileStore,
            gifCacheStore = gifCacheStore,
            pngCacheStore = pngCacheStore,
            ioDispatcher = Dispatchers.Unconfined,
            clockMs = { fakeNowMs }
        )
        utilityRepository = UtilityRepository(
            context = context,
            database = database,
            stickerFileStore = fileStore,
            ioDispatcher = Dispatchers.Unconfined,
            clockMs = { fakeNowMs }
        )
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        server = MockWebServer()
        server.start()
        cleanWorkerDirs()
    }

    @After
    fun tearDown() {
        context.applicationInfo.flags = originalAppFlags
        testScope.cancel()
        server.shutdown()
        database.close()
        cleanWorkerDirs()
        resetFileProviderCache()
    }

    @Test
    fun zipBombExceeding30MbIsRejectedAndCleansTempFiles(): Unit = runBlocking {
        val bombZip = buildZeroFilledZipBomb(uncompressedBytes = 31 * 1024 * 1024)
        enqueueZip(bombZip)

        val failure = runPackDownload(sha256Hex(bombZip))

        assertThat(failure.outputData.getString(PackDownloadWorker.KEY_ERROR_CODE))
            .isEqualTo(PackDownloadWorker.ERROR_ZIP_BOMB)
        assertWorkerArtifactsCleaned()
    }

    @Test
    fun zipBombExceeding100EntriesIsRejectedAndCleansTempFiles(): Unit = runBlocking {
        val entries = (1..101).map { index ->
            "sticker_$index.webp" to createSampleWebpBytes(index)
        }
        val manyEntriesZip = buildZipBytes(entries)
        enqueueZip(manyEntriesZip)

        val failure = runPackDownload(sha256Hex(manyEntriesZip))

        assertThat(failure.outputData.getString(PackDownloadWorker.KEY_ERROR_CODE))
            .isEqualTo(PackDownloadWorker.ERROR_ZIP_BOMB)
        assertWorkerArtifactsCleaned()
    }

    @Test
    fun zipSlipEntryIsRejectedWithoutEscapingOrWritingDb(): Unit = runBlocking {
        val slipEntries = listOf(
            "../evil.webp" to createSampleWebpBytes(1),
            "sub/../../escape.webp" to createSampleWebpBytes(2),
            "pack.json" to "{}".toByteArray(Charsets.UTF_8)
        )
        val slipZip = buildZipBytes(slipEntries)
        enqueueZip(slipZip)

        val failure = runPackDownload(sha256Hex(slipZip))

        assertThat(failure.outputData.getString(PackDownloadWorker.KEY_ERROR_CODE))
            .isEqualTo(PackDownloadWorker.ERROR_ZIP_SLIP)
        assertThat(File(context.cacheDir, "evil.webp").exists()).isFalse()
        assertThat(File(context.cacheDir, "escape.webp").exists()).isFalse()
        assertWorkerArtifactsCleaned()
    }

    @Test
    fun imageBomb15000x15000AndOversizedBytesAreRejected() {
        val helper = ImageImportHelper()
        val bombHeader = buildPngHeader(width = 15_000, height = 15_000)

        val boundsCheck = ImageMagicBytesValidator.validateImageBounds(
            width = 15_000,
            height = 15_000,
            actualBytes = bombHeader.size.toLong()
        )
        assertThat(boundsCheck.isFailure).isTrue()

        val bombResult = helper.importFromBytes(bombHeader)
        assertThat(bombResult).isInstanceOf(ImageImportResult.Error::class.java)
        val bombError = bombResult as? ImageImportResult.Error ?: error("Expected Error")
        assertThat(bombError.errorCode).isEqualTo(ImageImportHelper.ERROR_CODE_IMAGE_DECODE)

        val oversized = ByteArray((ImageImportHelper.MAX_INPUT_BYTES + 1L).toInt())
        buildPngHeader(width = 64, height = 64).copyInto(oversized)
        val oversizedResult = helper.importFromBytes(oversized)
        assertThat(oversizedResult).isInstanceOf(ImageImportResult.Error::class.java)
    }

    @Test
    fun fakeWebpExecutableAndTextBytesAreRejected() {
        val helper = ImageImportHelper()
        val payloads = listOf(
            "MZ\u0090\u0000fake_pe_binary".toByteArray(Charsets.US_ASCII),
            byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte(), 0x02, 0x01),
            "plain text disguised as sticker.webp".toByteArray(Charsets.UTF_8)
        )

        for ((index, bytes) in payloads.withIndex()) {
            assertThat(ImageMagicBytesValidator.detectFormat(bytes)).isEqualTo(ImageFormat.UNKNOWN)
            val bytesResult = helper.importFromBytes(bytes)
            assertThat(bytesResult).isInstanceOf(ImageImportResult.Error::class.java)

            val fakeFile = tempFolder.newFile("spoofed_$index.webp").apply { writeBytes(bytes) }
            val uriResult = helper.importFromUri(context, Uri.fromFile(fakeFile))
            assertThat(uriResult).isInstanceOf(ImageImportResult.Error::class.java)
        }
    }

    @Test
    fun sqlAndFts4InjectionPayloadsAreNeutralizedWithoutDataLeak(): Unit = runBlocking {
        seedSearchableStickers()
        val payloads = listOf(
            "\"*) OR 1=1--",
            "'; DROP TABLE stickers;--",
            "NEAR/0",
            "\u0000\u0000",
            "\u0000'; DROP TABLE stickers;--\u0000",
            "\" OR \"\"=\"",
            "NOT het"
        )

        for (payload in payloads) {
            val matches = stickerRepository.searchStickersFts(payload)
            assertThat(matches).isEmpty()
        }

        val remaining = stickerRepository.observeStickersInPack(SEARCH_PACK_ID).first()
        assertThat(remaining).hasSize(2)
        val legitimate = stickerRepository.searchStickersFts("het cuu")
        assertThat(legitimate.map { it.stickerId }).containsExactly("${SEARCH_PACK_ID}_01")
    }

    @Test
    fun appIntegrityGuardDetectsDebuggableAndMismatchedSignatureInRelease() {
        context.applicationInfo.flags =
            context.applicationInfo.flags or ApplicationInfo.FLAG_DEBUGGABLE

        val bothTampered = AppIntegrityGuard.verify(
            context = context,
            isDebugBuild = false,
            expectedCertSha256 = EXPECTED_CERT_SHA256,
            actualCertsProvider = { listOf(WRONG_CERT_SHA256) },
            isDebuggerConnected = { false }
        )
        assertThat(bothTampered).isInstanceOf(IntegrityStatus.Tampered::class.java)
        val bothReasons = (bothTampered as? IntegrityStatus.Tampered)?.reasons.orEmpty()
        assertThat(bothReasons).containsExactly("DEBUGGABLE_FLAG", "SIGNATURE_MISMATCH")

        context.applicationInfo.flags =
            context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE.inv()

        val mismatchOnly = AppIntegrityGuard.verify(
            context = context,
            isDebugBuild = false,
            expectedCertSha256 = EXPECTED_CERT_SHA256,
            actualCertsProvider = { listOf(WRONG_CERT_SHA256) },
            isDebuggerConnected = { false }
        )
        assertThat(mismatchOnly)
            .isEqualTo(IntegrityStatus.Tampered(listOf("SIGNATURE_MISMATCH")))
    }

    @Test
    fun fileProviderAllowsOnlyFiveDirsAndBlocksOutsidePaths() {
        val allowedFiles = listOf(
            File(fileStore.packsRootDir, "pack_a/sticker.webp"),
            File(fileStore.customPacksRootDir, "custom_a/sticker.webp"),
            File(fileStore.gifCacheDir, "sample.gif"),
            File(fileStore.pngCacheDir, "sample.png"),
            File(fileStore.cameraTempDir, "temp.jpg")
        )
        val expectedAuthority = KmojiFileProvider.authority(context)
        for (allowed in allowedFiles) {
            allowed.parentFile?.mkdirs()
            allowed.writeText("ok")
            val uri = KmojiFileProvider.getUriForFile(context, allowed)
            assertThat(uri.scheme).isEqualTo("content")
            assertThat(uri.authority).isEqualTo(expectedAuthority)
        }

        val forbiddenFiles = listOf(
            File(context.filesDir, "private_db_dump.txt"),
            File(context.cacheDir, "${PackDownloadWorker.DOWNLOADS_DIR_NAME}/temp.zip.part"),
            File(context.cacheDir, "outside.txt")
        )
        for (forbidden in forbiddenFiles) {
            forbidden.parentFile?.mkdirs()
            forbidden.writeText("secret")
            assertThrows(IllegalArgumentException::class.java) {
                KmojiFileProvider.getUriForFile(context, forbidden)
            }
        }
    }

    @Test
    fun fileStoreResolveSafeSubpathBlocksTraversalAndNullBytes() {
        val baseDir = File(fileStore.packsRootDir, "pack_safe").apply { mkdirs() }
        val traversalInputs = listOf(
            "../evil.webp",
            "nested/../../secret.txt",
            "/etc/passwd",
            "\\system\\build.prop",
            "sticker\u0000.webp",
            "   "
        )
        for (input in traversalInputs) {
            assertThrows(SecurityException::class.java) {
                fileStore.resolveSafeSubpath(baseDir, input)
            }
        }
    }

    @Test
    fun clipboardMonitorIgnoresSensitiveClipsAndImageUris(): Unit = runBlocking {
        val monitor = ClipboardMonitor(context, utilityRepository, testScope)
        monitor.updateEditorInfo(EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT })

        val sensitiveClip = ClipData.newPlainText("otp", "123456").apply {
            description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        val legacySensitiveClip = ClipData.newPlainText("pin", "9999").apply {
            description.extras = PersistableBundle().apply {
                putBoolean(LEGACY_EXTRA_IS_SENSITIVE, true)
            }
        }
        val imageUri = Uri.parse("content://${KmojiFileProvider.authority(context)}/gif_cache/s.gif")
        val imageClip = ClipData(
            ClipDescription("sticker_image", arrayOf("image/png")),
            ClipData.Item(imageUri)
        )
        val textMimeUriOnlyClip = ClipData(
            ClipDescription("uri_only", arrayOf(ClipDescription.MIMETYPE_TEXT_PLAIN)),
            ClipData.Item(imageUri)
        )

        assertThat(monitor.processClipData(sensitiveClip)).isFalse()
        assertThat(monitor.processClipData(legacySensitiveClip)).isFalse()
        assertThat(monitor.processClipData(imageClip)).isFalse()
        assertThat(monitor.processClipData(textMimeUriOnlyClip)).isFalse()
        assertThat(utilityRepository.observeClipboardItems().first()).isEmpty()
    }

    @Test
    fun clipboardMonitorIgnoresSensitiveEditorInfoFields(): Unit = runBlocking {
        val monitor = ClipboardMonitor(context, utilityRepository, testScope)
        val sensitiveInputTypes = listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_CLASS_NUMBER,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        )

        for (type in sensitiveInputTypes) {
            monitor.updateEditorInfo(EditorInfo().apply { inputType = type })
            val clip = ClipData.newPlainText("secret", "sensitive_$type")
            assertThat(monitor.processClipData(clip)).isFalse()
        }
        assertThat(utilityRepository.observeClipboardItems().first()).isEmpty()

        monitor.updateEditorInfo(EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT })
        val normalClip = ClipData.newPlainText("note", "Xin chao Kmoji")
        assertThat(monitor.processClipData(normalClip)).isTrue()
        val stored = utilityRepository.observeClipboardItems().first()
        assertThat(stored.map { it.content }).containsExactly("Xin chao Kmoji")
    }

    private suspend fun runPackDownload(expectedSha256: String): ListenableWorker.Result.Failure {
        val worker = buildWorker(expectedSha256)
        val result = worker.doWork()
        assertThat(result).isInstanceOf(ListenableWorker.Result.Failure::class.java)
        return result as? ListenableWorker.Result.Failure ?: error("Expected Failure")
    }

    private fun buildWorker(expectedSha256: String): PackDownloadWorker {
        val client = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .build()
        val dependencies = PackDownloadDependencies(
            database = database,
            fileStore = fileStore,
            okHttpClient = client,
            config = PackDownloadConfig(
                baseUrl = server.url("/v1/").toString(),
                allowCleartextForTests = true
            ),
            ioDispatcher = Dispatchers.Unconfined,
            clockMs = { fakeNowMs }
        )
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters
            ): ListenableWorker {
                return PackDownloadWorker(appContext, workerParameters) { dependencies }
            }
        }
        return TestListenableWorkerBuilder.from(context, PackDownloadWorker::class.java)
            .setInputData(
                PackDownloadWorker.buildInputData(
                    packId = ATTACK_PACK_ID,
                    downloadUrl = "packs/$ATTACK_PACK_ID/$ATTACK_PACK_ID.zip",
                    expectedSha256 = expectedSha256
                )
            )
            .setWorkerFactory(factory)
            .build()
    }

    private suspend fun assertWorkerArtifactsCleaned() {
        val downloadsDir = File(context.cacheDir, PackDownloadWorker.DOWNLOADS_DIR_NAME)
        assertThat(File(downloadsDir, "$ATTACK_PACK_ID.zip.part").exists()).isFalse()
        assertThat(File(downloadsDir, "${ATTACK_PACK_ID}_staging").exists()).isFalse()
        assertThat(File(fileStore.packsRootDir, ATTACK_PACK_ID).exists()).isFalse()
        assertThat(database.stickerDao().getPackById(ATTACK_PACK_ID)).isNull()
    }

    private suspend fun seedSearchableStickers() {
        val dao = database.stickerDao()
        dao.insertPack(
            StickerPackEntity(
                packId = SEARCH_PACK_ID,
                name = "Bo mau bao mat",
                author = "Kmoji",
                license = "CC0",
                category = "vn_meme",
                sourceType = "CATALOG",
                stickerCount = 2,
                installedAt = fakeNowMs,
                updatedAt = fakeNowMs
            )
        )
        dao.insertStickers(
            listOf(
                StickerEntity(
                    stickerId = "${SEARCH_PACK_ID}_01",
                    packId = SEARCH_PACK_ID,
                    filePath = "packs/$SEARCH_PACK_ID/01.webp",
                    fileSha256 = "a".repeat(64),
                    tagsRaw = "hết cứu, deadline",
                    tagsNormalized = "het cuu deadline",
                    position = 1,
                    createdAt = fakeNowMs
                ),
                StickerEntity(
                    stickerId = "${SEARCH_PACK_ID}_02",
                    packId = SEARCH_PACK_ID,
                    filePath = "packs/$SEARCH_PACK_ID/02.webp",
                    fileSha256 = "b".repeat(64),
                    tagsRaw = "xin chào, cảm ơn",
                    tagsNormalized = "xin chao cam on",
                    position = 2,
                    createdAt = fakeNowMs + 1L
                )
            )
        )
    }

    private fun enqueueZip(zipBytes: ByteArray) {
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(zipBytes)))
    }

    private fun cleanWorkerDirs() {
        File(context.cacheDir, PackDownloadWorker.DOWNLOADS_DIR_NAME).deleteRecursively()
        fileStore.packsRootDir.deleteRecursively()
        fileStore.customPacksRootDir.deleteRecursively()
        fileStore.gifCacheDir.deleteRecursively()
        fileStore.pngCacheDir.deleteRecursively()
        fileStore.cameraTempDir.deleteRecursively()
    }

    private fun buildZipBytes(entries: List<Pair<String, ByteArray>>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun buildZeroFilledZipBomb(uncompressedBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(64 * 1024)
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("bomb.bin"))
            var remaining = uncompressedBytes
            while (remaining > 0) {
                val count = minOf(remaining, chunk.size)
                zos.write(chunk, 0, count)
                remaining -= count
            }
            zos.closeEntry()
        }
        return out.toByteArray()
    }

    private fun buildPngHeader(width: Int, height: Int): ByteArray {
        val signature = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47,
            0x0D, 0x0A, 0x1A, 0x0A
        )
        val ihdr = ByteBuffer.allocate(17).apply {
            put("IHDR".toByteArray(Charsets.US_ASCII))
            putInt(width)
            putInt(height)
            put(8)
            put(6)
            put(0)
            put(0)
            put(0)
        }.array()
        val crc = CRC32().apply { update(ihdr) }.value.toInt()
        val iend = byteArrayOf(
            0x00, 0x00, 0x00, 0x00,
            0x49, 0x45, 0x4E, 0x44,
            0xAE.toByte(), 0x42, 0x60, 0x82.toByte()
        )
        return ByteBuffer.allocate(signature.size + 4 + ihdr.size + 4 + iend.size).apply {
            put(signature)
            putInt(13)
            put(ihdr)
            putInt(crc)
            put(iend)
        }.array()
    }

    private fun createSampleWebpBytes(seed: Int): ByteArray {
        return byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            0x14, 0x00, 0x00, 0x00,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
            'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), 'L'.code.toByte(),
            0x08, 0x00, 0x00, 0x00,
            seed.toByte(), 0x01, 0x02, 0x03
        )
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { byte -> String.format(Locale.ROOT, "%02x", byte) }
    }

    private fun resetFileProviderCache() {
        val field = FileProvider::class.java.getDeclaredField("sCache")
        field.isAccessible = true
        val cache = field.get(null) as? MutableMap<*, *>
        cache?.clear()
    }

    private companion object {
        const val ATTACK_PACK_ID = "pack_attack_test"
        const val SEARCH_PACK_ID = "pack_search_guard"
        const val DEFAULT_STORAGE_BYTES = 200L * 1024L * 1024L
        const val BASE_TIMESTAMP_MS = 1_700_000_000L
        const val LEGACY_EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
        const val EXPECTED_CERT_SHA256 = "AA:BB:CC:DD:EE:FF"
        const val WRONG_CERT_SHA256 = "112233445566"
    }
}
