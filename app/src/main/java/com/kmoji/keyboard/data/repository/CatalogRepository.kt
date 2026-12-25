package com.kmoji.keyboard.data.repository

import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.entity.CatalogCacheEntity
import com.kmoji.keyboard.data.remote.CatalogApiService
import com.kmoji.keyboard.data.remote.CatalogFetchResponse
import com.kmoji.keyboard.data.remote.dto.CatalogDto
import com.kmoji.keyboard.data.remote.dto.PackManifestDto
import com.kmoji.keyboard.security.InputSanitizer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

sealed interface CatalogLoadResult<out T> {
    data class Fresh<T>(
        val data: T,
        val etag: String?,
        val fetchedAt: Long
    ) : CatalogLoadResult<T>

    data class Cached<T>(
        val data: T,
        val etag: String?,
        val fetchedAt: Long
    ) : CatalogLoadResult<T>

    data class OfflineCached<T>(
        val data: T,
        val fetchedAt: Long,
        val errorCode: String,
        val userMessage: String
    ) : CatalogLoadResult<T>

    data class Failure(
        val errorCode: String,
        val userMessage: String
    ) : CatalogLoadResult<Nothing>
}

/**
 * Coordinates static sticker catalog loading with Room `catalog_cache` ETag persistence
 * and resilient offline fallback.
 */
class CatalogRepository(
    database: KmojiDatabase,
    private val apiService: CatalogApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {

    private val catalogCacheDao = database.catalogCacheDao()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    fun resolveMediaUrl(relativePath: String): String = apiService.resolveCatalogUrl(relativePath)

    suspend fun loadCatalog(forceRefresh: Boolean = false): CatalogLoadResult<CatalogDto> =
        withContext(ioDispatcher) {
            loadWithCache(
                cacheKey = CACHE_KEY_CATALOG_MAIN,
                forceRefresh = forceRefresh,
                fetcher = { etag -> apiService.fetchCatalogJson(etag) },
                parser = ::parseCatalogJson
            )
        }

    suspend fun loadPackManifest(
        packId: String,
        manifestPath: String? = null,
        forceRefresh: Boolean = false
    ): CatalogLoadResult<PackManifestDto> = withContext(ioDispatcher) {
        if (!InputSanitizer.validatePackId(packId)) {
            return@withContext CatalogLoadResult.Failure(
                CatalogApiService.ERROR_CATALOG_PARSE,
                MSG_CATALOG_PARSE
            )
        }
        loadWithCache(
            cacheKey = "$CACHE_KEY_PACK_MANIFEST_PREFIX$packId",
            forceRefresh = forceRefresh,
            fetcher = { etag -> apiService.fetchPackManifestJson(packId, manifestPath, etag) },
            parser = ::parsePackManifestJson
        )
    }

    private suspend fun <T> loadWithCache(
        cacheKey: String,
        forceRefresh: Boolean,
        fetcher: suspend (String?) -> CatalogFetchResponse,
        parser: (String) -> T?
    ): CatalogLoadResult<T> {
        val cachedEntry = catalogCacheDao.getByKey(cacheKey)
        val requestEtag = if (forceRefresh) null else cachedEntry?.etag
        val response = fetcher(requestEtag)
        val nowMs = clockMs()

        return when (response) {
            is CatalogFetchResponse.Success -> handleFreshResponse(cacheKey, response, nowMs, parser)
            is CatalogFetchResponse.NotModified -> handleNotModified(cacheKey, cachedEntry, response, nowMs, parser)
            is CatalogFetchResponse.Error -> handleErrorResponse(cachedEntry, response, parser)
        }
    }

    private suspend fun <T> handleFreshResponse(
        cacheKey: String,
        response: CatalogFetchResponse.Success,
        nowMs: Long,
        parser: (String) -> T?
    ): CatalogLoadResult<T> {
        val parsed = parser(response.bodyJson)
            ?: return CatalogLoadResult.Failure(CatalogApiService.ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE)
        catalogCacheDao.upsert(
            CatalogCacheEntity(
                cacheKey = cacheKey,
                etag = response.etag,
                payloadJson = response.bodyJson,
                fetchedAt = nowMs
            )
        )
        return CatalogLoadResult.Fresh(data = parsed, etag = response.etag, fetchedAt = nowMs)
    }

    private suspend fun <T> handleNotModified(
        cacheKey: String,
        cachedEntry: CatalogCacheEntity?,
        response: CatalogFetchResponse.NotModified,
        nowMs: Long,
        parser: (String) -> T?
    ): CatalogLoadResult<T> {
        val entry = cachedEntry
            ?: return CatalogLoadResult.Failure(CatalogApiService.ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE)
        val parsed = parser(entry.payloadJson)
            ?: return CatalogLoadResult.Failure(CatalogApiService.ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE)
        catalogCacheDao.updateFetchedAt(cacheKey, nowMs)
        return CatalogLoadResult.Cached(
            data = parsed,
            etag = response.etag ?: entry.etag,
            fetchedAt = nowMs
        )
    }

    private fun <T> handleErrorResponse(
        cachedEntry: CatalogCacheEntity?,
        error: CatalogFetchResponse.Error,
        parser: (String) -> T?
    ): CatalogLoadResult<T> {
        if (error.errorCode == CatalogApiService.ERROR_PACK_NOT_FOUND) {
            return CatalogLoadResult.Failure(error.errorCode, error.userMessage)
        }
        val cachedData = cachedEntry?.let { parser(it.payloadJson) }
        return if (cachedEntry != null && cachedData != null) {
            CatalogLoadResult.OfflineCached(
                data = cachedData,
                fetchedAt = cachedEntry.fetchedAt,
                errorCode = error.errorCode,
                userMessage = error.userMessage
            )
        } else {
            CatalogLoadResult.Failure(error.errorCode, error.userMessage)
        }
    }

    private fun parseCatalogJson(rawJson: String): CatalogDto? {
        return try {
            val dto = json.decodeFromString<CatalogDto>(rawJson)
            dto.takeIf { it.schemaVersion == SUPPORTED_SCHEMA_VERSION }
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun parsePackManifestJson(rawJson: String): PackManifestDto? {
        return try {
            val dto = json.decodeFromString<PackManifestDto>(rawJson)
            dto.takeIf { it.schemaVersion == SUPPORTED_SCHEMA_VERSION }
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    companion object {
        const val CACHE_KEY_CATALOG_MAIN = "catalog_main"
        const val CACHE_KEY_PACK_MANIFEST_PREFIX = "pack_manifest:"
        const val SUPPORTED_SCHEMA_VERSION = 1
        private const val MSG_CATALOG_PARSE = "Không đọc được danh mục kho sticker."
    }
}
