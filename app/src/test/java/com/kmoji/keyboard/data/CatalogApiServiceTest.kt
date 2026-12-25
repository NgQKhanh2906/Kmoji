package com.kmoji.keyboard.data

import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.remote.CatalogApiService
import com.kmoji.keyboard.data.remote.CatalogFetchResponse
import com.kmoji.keyboard.data.repository.CatalogLoadResult
import com.kmoji.keyboard.data.repository.CatalogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CatalogApiServiceTest {

    private lateinit var database: KmojiDatabase
    private lateinit var server: MockWebServer
    private var fakeNowMs: Long = 1_700_000_000L

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        database = KmojiDatabase.createInMemory(context)
        server = MockWebServer()
        server.start()
        fakeNowMs = 1_700_000_000L
    }

    @After
    fun tearDown() {
        server.shutdown()
        database.close()
    }

    @Test
    fun resolveCatalogUrlPreservesV1PrefixAndRejectsHttpAndTraversal() {
        val resolvedNoLeadingSlash = CatalogApiService.resolveCatalogUrl(
            baseUrl = "https://kmoji.example.com/v1/",
            relativePath = "packs/pack_a/cover.webp"
        )
        assertThat(resolvedNoLeadingSlash).isEqualTo("https://kmoji.example.com/v1/packs/pack_a/cover.webp")

        val resolvedLeadingSlash = CatalogApiService.resolveCatalogUrl(
            baseUrl = "https://kmoji.example.com/v1",
            relativePath = "/packs/pack_a/pack.json"
        )
        assertThat(resolvedLeadingSlash).isEqualTo("https://kmoji.example.com/v1/packs/pack_a/pack.json")

        assertThrows(IllegalArgumentException::class.java) {
            CatalogApiService.resolveCatalogUrl(
                baseUrl = "http://evil.example.com/v1/",
                relativePath = "catalog.json"
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            CatalogApiService.resolveCatalogUrl(
                baseUrl = "https://kmoji.example.com/v1/",
                relativePath = "http://evil.example.com/payload.json"
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            CatalogApiService.resolveCatalogUrl(
                baseUrl = "https://kmoji.example.com/v1/",
                relativePath = "../secret/catalog.json"
            )
        }
    }

    @Test
    fun fetchCatalogRejectsCleartextHttpByDefaultAndCapsOversizedPayload(): Unit = runBlocking {
        val strictService = CatalogApiService(
            baseUrl = server.url("/v1/").toString(),
            ioDispatcher = Dispatchers.Unconfined
        )
        val cleartextResult = strictService.fetchCatalogJson()
        assertThat(cleartextResult).isInstanceOf(CatalogFetchResponse.Error::class.java)
        val cleartextError = cleartextResult as? CatalogFetchResponse.Error ?: error("Expected Error")
        assertThat(cleartextError.errorCode).isEqualTo(CatalogApiService.ERROR_CATALOG_PARSE)
        assertThat(server.requestCount).isEqualTo(0)

        val oversizedPayload = "x".repeat(CatalogApiService.MAX_CATALOG_PAYLOAD_BYTES.toInt() + 128)
        server.enqueue(MockResponse().setResponseCode(200).setBody(oversizedPayload))

        val localService = createLocalService()
        val cappedResult = localService.fetchCatalogJson()
        assertThat(cappedResult).isInstanceOf(CatalogFetchResponse.Error::class.java)
        val cappedError = cappedResult as? CatalogFetchResponse.Error ?: error("Expected Error")
        assertThat(cappedError.errorCode).isEqualTo(CatalogApiService.ERROR_CATALOG_PARSE)
    }

    @Test
    fun repositoryHandles200CacheSave304NotModifiedAndOfflineFallback(): Unit = runBlocking {
        val repository = createRepository()

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("ETag", "\"etag-v1\"")
                .setBody(SAMPLE_CATALOG_JSON)
        )
        val first = repository.loadCatalog()
        assertThat(first).isInstanceOf(CatalogLoadResult.Fresh::class.java)
        val fresh = first as? CatalogLoadResult.Fresh ?: error("Expected Fresh")
        assertThat(fresh.etag).isEqualTo("\"etag-v1\"")
        assertThat(fresh.data.packs).hasSize(1)
        assertThat(fresh.data.packs.first().packId).isEqualTo("pack_kmoji_student_pack")

        val firstRequest = server.takeRequest()
        assertThat(firstRequest.path).isEqualTo("/v1/catalog.json")
        assertThat(firstRequest.getHeader("If-None-Match")).isNull()

        val cachedDbRow = requireNotNull(
            database.catalogCacheDao().getByKey(CatalogRepository.CACHE_KEY_CATALOG_MAIN)
        )
        assertThat(cachedDbRow.etag).isEqualTo("\"etag-v1\"")

        fakeNowMs += 5_000L
        server.enqueue(MockResponse().setResponseCode(304).addHeader("ETag", "\"etag-v1\""))
        val second = repository.loadCatalog()
        assertThat(second).isInstanceOf(CatalogLoadResult.Cached::class.java)
        val cached = second as? CatalogLoadResult.Cached ?: error("Expected Cached")
        assertThat(cached.fetchedAt).isEqualTo(fakeNowMs)
        assertThat(cached.data.packs.first().name).isEqualTo("Sinh viên & Deadline")

        val secondRequest = server.takeRequest()
        assertThat(secondRequest.getHeader("If-None-Match")).isEqualTo("\"etag-v1\"")

        // Shut down MockWebServer to simulate offline network failure and verify OfflineCached fallback.
        server.shutdown()
        val third = repository.loadCatalog()
        assertThat(third).isInstanceOf(CatalogLoadResult.OfflineCached::class.java)
        val offline = third as? CatalogLoadResult.OfflineCached ?: error("Expected OfflineCached")
        assertThat(offline.errorCode).isEqualTo(CatalogApiService.ERROR_NET_OFFLINE)
        assertThat(offline.data.packs).hasSize(1)
    }

    @Test
    fun loadPackManifestReturnsPackNotFoundOn404AndParsesValidManifest(): Unit = runBlocking {
        val repository = createRepository()

        server.enqueue(MockResponse().setResponseCode(404))
        val missing = repository.loadPackManifest("pack_missing_01")
        assertThat(missing).isInstanceOf(CatalogLoadResult.Failure::class.java)
        val failure = missing as? CatalogLoadResult.Failure ?: error("Expected Failure")
        assertThat(failure.errorCode).isEqualTo(CatalogApiService.ERROR_PACK_NOT_FOUND)

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("ETag", "\"manifest-1\"")
                .setBody(SAMPLE_MANIFEST_JSON)
        )
        val valid = repository.loadPackManifest("pack_kmoji_student_pack")
        assertThat(valid).isInstanceOf(CatalogLoadResult.Fresh::class.java)
        val fresh = valid as? CatalogLoadResult.Fresh ?: error("Expected Fresh")
        assertThat(fresh.data.packId).isEqualTo("pack_kmoji_student_pack")
        assertThat(fresh.data.stickers).hasSize(1)
        assertThat(fresh.data.stickers.first().tags).containsExactly("deadline", "code")
    }

    private fun createLocalService(): CatalogApiService {
        val client = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .build()
        return CatalogApiService(
            baseUrl = server.url("/v1/").toString(),
            okHttpClient = client,
            allowCleartextForTests = true,
            ioDispatcher = Dispatchers.Unconfined
        )
    }

    private fun createRepository(): CatalogRepository {
        return CatalogRepository(
            database = database,
            apiService = createLocalService(),
            ioDispatcher = Dispatchers.Unconfined,
            clockMs = { fakeNowMs }
        )
    }

    companion object {
        private val SAMPLE_CATALOG_JSON = """
            {
              "schema_version": 1,
              "catalog_version": 20261225,
              "updated_at": "2026-12-25T00:00:00Z",
              "categories": [
                { "id": "all", "label": "Tất cả" },
                { "id": "vn_meme", "label": "Meme Việt Nam" }
              ],
              "packs": [
                {
                  "pack_id": "pack_kmoji_student_pack",
                  "name": "Sinh viên & Deadline",
                  "author": "Kmoji Original",
                  "license": "CC0",
                  "attribution_url": "https://github.com/NgQKhanh2906/Kmoji",
                  "category": "vn_meme",
                  "version": 1,
                  "sticker_count": 16,
                  "size_bytes": 334782,
                  "sha256": "b79828dd855808aeb40c63e3c6478ea8ada3830a2ade4df169c937fdcd09b78a",
                  "cover_url": "packs/pack_kmoji_student_pack/cover.webp",
                  "manifest_url": "packs/pack_kmoji_student_pack/pack.json",
                  "download_url": "packs/pack_kmoji_student_pack/pack_kmoji_student_pack.zip",
                  "preview_urls": ["packs/pack_kmoji_student_pack/previews/01_chay_deadline.webp"],
                  "sample_tags": ["deadline", "ngủ"]
                }
              ]
            }
        """.trimIndent()

        private val SAMPLE_MANIFEST_JSON = """
            {
              "schema_version": 1,
              "pack_id": "pack_kmoji_student_pack",
              "name": "Sinh viên & Deadline",
              "author": "Kmoji Original",
              "license": "CC0",
              "attribution_url": "https://github.com/NgQKhanh2906/Kmoji",
              "category": "vn_meme",
              "version": 1,
              "cover_file": "cover.webp",
              "stickers": [
                {
                  "sticker_id": "pack_kmoji_student_pack_01",
                  "file": "01_chay_deadline.webp",
                  "sha256": "d5cefafa6b85232c4c1dfc6cd01410afc5d7ecf6cf6d43db99f9e69c0654861a",
                  "mime_type": "image/webp",
                  "width": 512,
                  "height": 512,
                  "size_bytes": 19118,
                  "position": 1,
                  "tags": ["deadline", "code"]
                }
              ]
            }
        """.trimIndent()
    }
}
