package com.kmoji.keyboard.data.remote

import com.kmoji.keyboard.security.InputSanitizer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed interface CatalogFetchResponse {
    data class Success(val bodyJson: String, val etag: String?) : CatalogFetchResponse
    data class NotModified(val etag: String?) : CatalogFetchResponse
    data class Error(
        val errorCode: String,
        val userMessage: String,
        val httpCode: Int? = null
    ) : CatalogFetchResponse
}

/**
 * HTTPS-only static catalog HTTP client backed by OkHttp with ETag support, `/v1/`-preserving
 * URL resolution, and hard response-size caps to defend against oversized payload DoS.
 */
class CatalogApiService(
    private val baseUrl: String,
    private val okHttpClient: OkHttpClient = createDefaultClient(),
    private val maxResponseBytes: Long = MAX_CATALOG_PAYLOAD_BYTES,
    private val allowCleartextForTests: Boolean = false,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    init {
        require(maxResponseBytes > 0L) { "maxResponseBytes must be positive" }
    }

    fun resolveCatalogUrl(relativePath: String): String {
        return resolveCatalogUrl(
            baseUrl = baseUrl,
            relativePath = relativePath,
            requireHttps = !allowCleartextForTests
        )
    }

    suspend fun fetchCatalogJson(etag: String? = null): CatalogFetchResponse {
        return executeJsonGet(relativePath = CATALOG_INDEX_PATH, etag = etag)
    }

    suspend fun fetchPackManifestJson(
        packId: String,
        manifestPath: String? = null,
        etag: String? = null
    ): CatalogFetchResponse {
        if (!InputSanitizer.validatePackId(packId)) {
            return CatalogFetchResponse.Error(ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE)
        }
        val targetPath = manifestPath?.trim()?.takeIf { it.isNotEmpty() }
            ?: "packs/$packId/pack.json"
        return executeJsonGet(relativePath = targetPath, etag = etag)
    }

    private suspend fun executeJsonGet(
        relativePath: String,
        etag: String?
    ): CatalogFetchResponse = withContext(ioDispatcher) {
        val targetUrl = try {
            resolveCatalogUrl(relativePath)
        } catch (_: IllegalArgumentException) {
            return@withContext CatalogFetchResponse.Error(ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE)
        }

        val requestBuilder = Request.Builder()
            .url(targetUrl)
            .get()
            .header("Accept", "application/json")
        val cleanEtag = etag?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanEtag != null) {
            requestBuilder.header("If-None-Match", cleanEtag)
        }

        try {
            okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                mapHttpResponse(response, cleanEtag)
            }
        } catch (_: SocketTimeoutException) {
            CatalogFetchResponse.Error(ERROR_NET_TIMEOUT, MSG_NET_TIMEOUT)
        } catch (_: IOException) {
            CatalogFetchResponse.Error(ERROR_NET_OFFLINE, MSG_NET_OFFLINE)
        }
    }

    private fun mapHttpResponse(
        response: Response,
        requestEtag: String?
    ): CatalogFetchResponse {
        return when (response.code) {
            HttpURLConnection.HTTP_OK -> readCappedSuccess(response)
            HttpURLConnection.HTTP_NOT_MODIFIED ->
                CatalogFetchResponse.NotModified(response.header("ETag") ?: requestEtag)
            HttpURLConnection.HTTP_NOT_FOUND ->
                CatalogFetchResponse.Error(ERROR_PACK_NOT_FOUND, MSG_PACK_NOT_FOUND, response.code)
            HttpURLConnection.HTTP_CLIENT_TIMEOUT,
            HttpURLConnection.HTTP_UNAVAILABLE,
            HttpURLConnection.HTTP_GATEWAY_TIMEOUT ->
                CatalogFetchResponse.Error(ERROR_NET_TIMEOUT, MSG_NET_TIMEOUT, response.code)
            else ->
                CatalogFetchResponse.Error(ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE, response.code)
        }
    }

    private fun readCappedSuccess(response: Response): CatalogFetchResponse {
        val body = response.body
            ?: return CatalogFetchResponse.Error(ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE, response.code)
        val jsonText = readUtf8BodyWithLimit(body, maxResponseBytes)
            ?: return CatalogFetchResponse.Error(ERROR_CATALOG_PARSE, MSG_CATALOG_PARSE, response.code)
        return CatalogFetchResponse.Success(
            bodyJson = jsonText,
            etag = response.header("ETag")
        )
    }

    private fun readUtf8BodyWithLimit(body: ResponseBody, limitBytes: Long): String? {
        val declaredLength = body.contentLength()
        if (declaredLength > limitBytes) {
            return null
        }
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var totalRead = 0L
        body.byteStream().use { input ->
            var read = input.read(buffer)
            while (read != -1) {
                totalRead += read
                if (totalRead > limitBytes) {
                    return null
                }
                output.write(buffer, 0, read)
                read = input.read(buffer)
            }
        }
        return output.toString(Charsets.UTF_8.name())
    }

    companion object {
        const val CATALOG_INDEX_PATH = "catalog.json"
        const val MAX_CATALOG_PAYLOAD_BYTES: Long = 1L * 1024L * 1024L
        const val ERROR_NET_OFFLINE = "KMOJI_ERR_NET_OFFLINE"
        const val ERROR_NET_TIMEOUT = "KMOJI_ERR_NET_TIMEOUT"
        const val ERROR_CATALOG_PARSE = "KMOJI_ERR_CATALOG_PARSE"
        const val ERROR_PACK_NOT_FOUND = "KMOJI_ERR_PACK_NOT_FOUND"

        private const val CONNECT_TIMEOUT_SECONDS = 10L
        private const val READ_TIMEOUT_SECONDS = 20L
        private const val WRITE_TIMEOUT_SECONDS = 15L
        private const val STREAM_BUFFER_SIZE = 8192

        private const val MSG_NET_OFFLINE =
            "Không có kết nối mạng. Bạn vẫn dùng được các bộ sticker đã tải."
        private const val MSG_NET_TIMEOUT = "Kết nối quá chậm hoặc máy chủ tạm bận."
        private const val MSG_CATALOG_PARSE = "Không đọc được danh mục kho sticker."
        private const val MSG_PACK_NOT_FOUND = "Bộ sticker này hiện không còn khả dụng."

        fun createDefaultClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .followSslRedirects(false)
                .build()
        }

        fun resolveCatalogUrl(
            baseUrl: String,
            relativePath: String,
            requireHttps: Boolean = true
        ): String {
            val trimmedBase = baseUrl.trim()
            val trimmedPath = relativePath.trim()
            require(trimmedBase.isNotEmpty() && trimmedPath.isNotEmpty()) {
                "Catalog baseUrl and relativePath must not be blank"
            }
            require(!trimmedPath.contains('\u0000') && !trimmedPath.contains('\\')) {
                "Invalid characters in catalog path"
            }

            val resolved = if (trimmedPath.startsWith("https://", ignoreCase = true) ||
                trimmedPath.startsWith("http://", ignoreCase = true)
            ) {
                trimmedPath
            } else {
                val normalizedRelative = trimmedPath.trimStart('/')
                val hasTraversal = normalizedRelative.split('/').any { it == ".." || it == "." }
                require(!hasTraversal && normalizedRelative.isNotEmpty()) {
                    "Path traversal is not allowed in catalog path"
                }
                val normalizedBase = if (trimmedBase.endsWith('/')) trimmedBase else "$trimmedBase/"
                "$normalizedBase$normalizedRelative"
            }

            validateUrlScheme(resolved, requireHttps)
            return resolved
        }

        private fun validateUrlScheme(url: String, requireHttps: Boolean) {
            if (requireHttps) {
                require(InputSanitizer.validateHttpsUrl(url)) {
                    "Catalog URL must be a valid HTTPS URL"
                }
                return
            }
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            val validScheme = scheme == "https" || scheme == "http"
            require(validScheme && !uri.host.isNullOrBlank() && uri.userInfo == null) {
                "Invalid catalog URL"
            }
        }
    }
}
