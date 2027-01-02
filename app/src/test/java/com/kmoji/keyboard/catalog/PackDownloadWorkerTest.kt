@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.catalog

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.features.catalog.PackDownloadConfig
import com.kmoji.keyboard.features.catalog.PackDownloadDependencies
import com.kmoji.keyboard.features.catalog.PackDownloadWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PackDownloadWorkerTest {

    private lateinit var context: Context
    private lateinit var database: KmojiDatabase
    private lateinit var server: MockWebServer
    private var availableStorageBytes: Long = 200L * 1024L * 1024L
    private var fakeNowMs: Long = 1_700_000_000L

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        database = KmojiDatabase.createInMemory(context)
        server = MockWebServer()
        server.start()
        availableStorageBytes = 200L * 1024L * 1024L
        fakeNowMs = 1_700_000_000L
        File(context.cacheDir, PackDownloadWorker.DOWNLOADS_DIR_NAME).deleteRecursively()
        File(context.filesDir, StickerFileStore.PACKS_DIR_NAME).deleteRecursively()
    }

    @After
    fun tearDown() {
        server.shutdown()
        database.close()
        File(context.cacheDir, PackDownloadWorker.DOWNLOADS_DIR_NAME).deleteRecursively()
        File(context.filesDir, StickerFileStore.PACKS_DIR_NAME).deleteRecursively()
    }

    @Test
    fun lowStorageFailsWithStorageLowAndSkipsNetwork(): Unit = runBlocking {
        availableStorageBytes = 10L * 1024L * 1024L
        val worker = buildWorker(
            packId = TEST_PACK_ID,
            downloadUrl = "packs/$TEST_PACK_ID/$TEST_PACK_ID.zip",
            expectedSha256 = "a".repeat(64)
        )

        val result = worker.doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Failure::class.java)
        val failure = result as? ListenableWorker.Result.Failure ?: error("Expected Failure")
        assertThat(failure.outputData.getString(PackDownloadWorker.KEY_ERROR_CODE))
            .isEqualTo(PackDownloadWorker.ERROR_STORAGE_LOW)
        assertThat(server.requestCount).isEqualTo(0)
        assertThat(database.stickerDao().getPackById(TEST_PACK_ID)).isNull()
    }

    @Test
    fun zipSlipEntryIsBlockedAndTempArtifactsCleaned(): Unit = runBlocking {
        val maliciousZip = buildZipBytes(
            listOf(
                "../evil.webp" to createSampleWebpBytes(1),
                "pack.json" to "{}".toByteArray(Charsets.UTF_8)
            )
        )
        val sha256 = sha256Hex(maliciousZip)
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(maliciousZip)))

        val worker = buildWorker(
            packId = TEST_PACK_ID,
            downloadUrl = "packs/$TEST_PACK_ID/$TEST_PACK_ID.zip",
            expectedSha256 = sha256
        )
        val result = worker.doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Failure::class.java)
        val failure = result as? ListenableWorker.Result.Failure ?: error("Expected Failure")
        assertThat(failure.outputData.getString(PackDownloadWorker.KEY_ERROR_CODE))
            .isEqualTo(PackDownloadWorker.ERROR_ZIP_SLIP)
        assertThat(File(context.cacheDir, "evil.webp").exists()).isFalse()
        assertThat(partFileFor(TEST_PACK_ID).exists()).isFalse()
        assertThat(stagingDirFor(TEST_PACK_ID).exists()).isFalse()
        assertThat(database.stickerDao().getPackById(TEST_PACK_ID)).isNull()
    }

    @Test
    fun zipBombExceedingMaxUncompressedBytesAbortsAndCleansUp(): Unit = runBlocking {
        val bombZip = buildZipBombBytes(uncompressedBytes = 31 * 1024 * 1024)
        val sha256 = sha256Hex(bombZip)
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(bombZip)))

        val worker = buildWorker(
            packId = TEST_PACK_ID,
            downloadUrl = "packs/$TEST_PACK_ID/$TEST_PACK_ID.zip",
            expectedSha256 = sha256
        )
        val result = worker.doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Failure::class.java)
        val failure = result as? ListenableWorker.Result.Failure ?: error("Expected Failure")
        assertThat(failure.outputData.getString(PackDownloadWorker.KEY_ERROR_CODE))
            .isEqualTo(PackDownloadWorker.ERROR_ZIP_BOMB)
        assertThat(partFileFor(TEST_PACK_ID).exists()).isFalse()
        assertThat(stagingDirFor(TEST_PACK_ID).exists()).isFalse()
        assertThat(database.stickerDao().getPackById(TEST_PACK_ID)).isNull()
    }

    @Test
    fun zipBombExceedingMaxEntriesAbortsAndCleansUp(): Unit = runBlocking {
        val manyEntries = (1..105).map { idx ->
            "entry_$idx.txt" to "x".toByteArray(Charsets.UTF_8)
        }
        val manyEntriesZip = buildZipBytes(manyEntries)
        val sha256 = sha256Hex(manyEntriesZip)
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(manyEntriesZip)))

        val worker = buildWorker(
            packId = TEST_PACK_ID,
            downloadUrl = "packs/$TEST_PACK_ID/$TEST_PACK_ID.zip",
            expectedSha256 = sha256
        )
        val result = worker.doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Failure::class.java)
        val failure = result as? ListenableWorker.Result.Failure ?: error("Expected Failure")
        assertThat(failure.outputData.getString(PackDownloadWorker.KEY_ERROR_CODE))
            .isEqualTo(PackDownloadWorker.ERROR_ZIP_BOMB)
        assertThat(partFileFor(TEST_PACK_ID).exists()).isFalse()
        assertThat(stagingDirFor(TEST_PACK_ID).exists()).isFalse()
        assertThat(database.stickerDao().getPackById(TEST_PACK_ID)).isNull()
    }

    @Test
    fun checksumMismatchFailsDeletesPartFileAndLeavesDbEmpty(): Unit = runBlocking {
        val validZip = buildValidPackZipBytes(TEST_PACK_ID)
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(validZip)))

        val worker = buildWorker(
            packId = TEST_PACK_ID,
            downloadUrl = "packs/$TEST_PACK_ID/$TEST_PACK_ID.zip",
            expectedSha256 = "0".repeat(64)
        )
        val result = worker.doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Failure::class.java)
        val failure = result as? ListenableWorker.Result.Failure ?: error("Expected Failure")
        assertThat(failure.outputData.getString(PackDownloadWorker.KEY_ERROR_CODE))
            .isEqualTo(PackDownloadWorker.ERROR_CHECKSUM_MISMATCH)
        assertThat(partFileFor(TEST_PACK_ID).exists()).isFalse()
        assertThat(File(context.filesDir, "${StickerFileStore.PACKS_DIR_NAME}/$TEST_PACK_ID").exists()).isFalse()
        assertThat(database.stickerDao().getPackById(TEST_PACK_ID)).isNull()
    }

    @Test
    fun validPackZipExtractsFilesAndPersistsPackStickersAndFts(): Unit = runBlocking {
        val validZip = buildValidPackZipBytes(TEST_PACK_ID)
        val expectedSha = sha256Hex(validZip)
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(validZip)))

        val worker = buildWorker(
            packId = TEST_PACK_ID,
            downloadUrl = "packs/$TEST_PACK_ID/$TEST_PACK_ID.zip",
            expectedSha256 = expectedSha,
            expectedSizeBytes = validZip.size.toLong()
        )
        val result = worker.doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Success::class.java)
        val success = result as? ListenableWorker.Result.Success ?: error("Expected Success")
        assertThat(success.outputData.getInt(PackDownloadWorker.KEY_STICKER_COUNT, 0)).isEqualTo(2)
        assertThat(partFileFor(TEST_PACK_ID).exists()).isFalse()

        val packDir = File(context.filesDir, "${StickerFileStore.PACKS_DIR_NAME}/$TEST_PACK_ID")
        assertThat(File(packDir, "cover.webp").isFile).isTrue()
        assertThat(File(packDir, "01_het_cuu.webp").isFile).isTrue()
        assertThat(File(packDir, "02_qua_mon.webp").isFile).isTrue()

        val dao = database.stickerDao()
        val pack = requireNotNull(dao.getPackById(TEST_PACK_ID))
        assertThat(pack.sourceType).isEqualTo("CATALOG")
        assertThat(pack.sha256).isEqualTo(expectedSha)
        assertThat(pack.stickerCount).isEqualTo(2)
        assertThat(pack.coverPath).isEqualTo("packs/$TEST_PACK_ID/cover.webp")

        val stickers = dao.observeStickersInPack(TEST_PACK_ID).first()
        assertThat(stickers).hasSize(2)
        val ftsMatches = dao.searchStickersFts("het* cuu*", 10)
        assertThat(ftsMatches.map { it.stickerId }).containsExactly("${TEST_PACK_ID}_01")
    }

    @Test
    fun resumesInterruptedDownloadViaHttpRange206AndInstallsPack(): Unit = runBlocking {
        val fullZip = buildValidPackZipBytes(TEST_PACK_ID)
        val expectedSha = sha256Hex(fullZip)
        val splitPoint = fullZip.size / 2
        val firstHalf = fullZip.copyOfRange(0, splitPoint)
        val secondHalf = fullZip.copyOfRange(splitPoint, fullZip.size)

        val partFile = partFileFor(TEST_PACK_ID)
        partFile.parentFile?.mkdirs()
        partFile.writeBytes(firstHalf)

        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .addHeader("Content-Range", "bytes $splitPoint-${fullZip.size - 1}/${fullZip.size}")
                .setBody(Buffer().write(secondHalf))
        )

        val worker = buildWorker(
            packId = TEST_PACK_ID,
            downloadUrl = "packs/$TEST_PACK_ID/$TEST_PACK_ID.zip",
            expectedSha256 = expectedSha,
            expectedSizeBytes = fullZip.size.toLong()
        )
        val result = worker.doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Success::class.java)
        val recordedRequest = server.takeRequest()
        assertThat(recordedRequest.path).isEqualTo("/v1/packs/$TEST_PACK_ID/$TEST_PACK_ID.zip")
        assertThat(recordedRequest.getHeader("Range")).isEqualTo("bytes=$splitPoint-")
        assertThat(partFile.exists()).isFalse()
        assertThat(database.stickerDao().getPackById(TEST_PACK_ID)?.stickerCount).isEqualTo(2)
    }

    @Test
    fun rejectsCleartextHttpByDefaultAndMaps404ToPackNotFound(): Unit = runBlocking {
        val strictWorker = buildWorker(
            packId = TEST_PACK_ID,
            downloadUrl = "packs/$TEST_PACK_ID/$TEST_PACK_ID.zip",
            expectedSha256 = "a".repeat(64),
            allowCleartextForTests = false
        )
        val strictResult = strictWorker.doWork()
        assertThat(strictResult).isInstanceOf(ListenableWorker.Result.Failure::class.java)
        val strictFailure = strictResult as? ListenableWorker.Result.Failure ?: error("Expected Failure")
        assertThat(strictFailure.outputData.getString(PackDownloadWorker.KEY_ERROR_CODE))
            .isEqualTo(PackDownloadWorker.ERROR_CATALOG_PARSE)
        assertThat(server.requestCount).isEqualTo(0)

        server.enqueue(MockResponse().setResponseCode(404))
        val notFoundWorker = buildWorker(
            packId = TEST_PACK_ID,
            downloadUrl = "packs/$TEST_PACK_ID/$TEST_PACK_ID.zip",
            expectedSha256 = "a".repeat(64),
            allowCleartextForTests = true
        )
        val notFoundResult = notFoundWorker.doWork()
        assertThat(notFoundResult).isInstanceOf(ListenableWorker.Result.Failure::class.java)
        val notFoundFailure = notFoundResult as? ListenableWorker.Result.Failure ?: error("Expected Failure")
        assertThat(notFoundFailure.outputData.getString(PackDownloadWorker.KEY_ERROR_CODE))
            .isEqualTo(PackDownloadWorker.ERROR_PACK_NOT_FOUND)
    }

    private fun buildWorker(
        packId: String,
        downloadUrl: String,
        expectedSha256: String,
        expectedSizeBytes: Long = 0L,
        allowCleartextForTests: Boolean = true
    ): PackDownloadWorker {
        val fileStore = StickerFileStore(context) { availableStorageBytes }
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
                allowCleartextForTests = allowCleartextForTests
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
                    packId = packId,
                    downloadUrl = downloadUrl,
                    expectedSha256 = expectedSha256,
                    expectedSizeBytes = expectedSizeBytes
                )
            )
            .setWorkerFactory(factory)
            .build()
    }

    private fun partFileFor(packId: String): File {
        return File(File(context.cacheDir, PackDownloadWorker.DOWNLOADS_DIR_NAME), "$packId.zip.part")
    }

    private fun stagingDirFor(packId: String): File {
        return File(File(context.cacheDir, PackDownloadWorker.DOWNLOADS_DIR_NAME), "${packId}_staging")
    }

    private fun buildValidPackZipBytes(packId: String): ByteArray {
        val coverBytes = createSampleWebpBytes(0)
        val sticker1Bytes = createSampleWebpBytes(1)
        val sticker2Bytes = createSampleWebpBytes(2)
        val manifestJson = """
            {
              "schema_version": 1,
              "pack_id": "$packId",
              "name": "Sinh viên & Deadline",
              "author": "Kmoji Original",
              "license": "CC0",
              "attribution_url": "https://github.com/NgQKhanh2906/Kmoji",
              "category": "vn_meme",
              "version": 1,
              "cover_file": "cover.webp",
              "stickers": [
                {
                  "sticker_id": "${packId}_01",
                  "file": "01_het_cuu.webp",
                  "sha256": "${sha256Hex(sticker1Bytes)}",
                  "mime_type": "image/webp",
                  "width": 512,
                  "height": 512,
                  "size_bytes": ${sticker1Bytes.size},
                  "position": 1,
                  "tags": ["hết cứu", "toang", "deadline"]
                },
                {
                  "sticker_id": "${packId}_02",
                  "file": "02_qua_mon.webp",
                  "sha256": "${sha256Hex(sticker2Bytes)}",
                  "mime_type": "image/webp",
                  "width": 512,
                  "height": 512,
                  "size_bytes": ${sticker2Bytes.size},
                  "position": 2,
                  "tags": ["qua môn", "điểm cao"]
                }
              ]
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        return buildZipBytes(
            listOf(
                "pack.json" to manifestJson,
                "cover.webp" to coverBytes,
                "01_het_cuu.webp" to sticker1Bytes,
                "02_qua_mon.webp" to sticker2Bytes
            )
        )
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

    private fun buildZipBombBytes(uncompressedBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val zeroChunk = ByteArray(64 * 1024)
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("bomb.bin"))
            var remaining = uncompressedBytes
            while (remaining > 0) {
                val toWrite = minOf(remaining, zeroChunk.size)
                zos.write(zeroChunk, 0, toWrite)
                remaining -= toWrite
            }
            zos.closeEntry()
        }
        return out.toByteArray()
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

    companion object {
        private const val TEST_PACK_ID = "pack_kmoji_student_pack"
    }
}
