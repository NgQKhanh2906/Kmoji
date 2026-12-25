package com.kmoji.keyboard.ime.delivery

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.kmoji.keyboard.data.local.PngCacheStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/**
 * Converts a source sticker image (e.g. static WebP) to a lossless PNG cached in [PngCacheStore].
 */
class PngTranscoder(
    private val pngCacheStore: PngCacheStore,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default
) {

    suspend fun transcode(sourceFile: File, sha256: String): TranscodeResult = withContext(dispatcher) {
        val cached = lookupCache(sha256)
        if (cached is CacheLookup.Hit) {
            return@withContext TranscodeResult.Success(file = cached.file, cacheHit = true)
        }
        if (cached is CacheLookup.InvalidKey) {
            return@withContext TranscodeResult.Failure(ERROR_DISK_IO, MSG_DISK_IO)
        }

        val pngBytes = encodeSourceToPngBytes(sourceFile)
            ?: return@withContext TranscodeResult.Failure(ERROR_IMAGE_DECODE, MSG_IMAGE_DECODE)

        storePngBytes(sha256, pngBytes)
    }

    private sealed interface CacheLookup {
        data class Hit(val file: File) : CacheLookup
        data object Miss : CacheLookup
        data object InvalidKey : CacheLookup
    }

    private fun lookupCache(sha256: String): CacheLookup {
        return try {
            val file = pngCacheStore.get(sha256)
            if (file != null) CacheLookup.Hit(file) else CacheLookup.Miss
        } catch (_: IllegalArgumentException) {
            CacheLookup.InvalidKey
        } catch (_: SecurityException) {
            CacheLookup.InvalidKey
        }
    }

    private fun encodeSourceToPngBytes(sourceFile: File): ByteArray? {
        if (!sourceFile.isFile) {
            return null
        }
        val bitmap = decodeStickerBitmap(sourceFile) ?: return null
        return try {
            val stream = ByteArrayOutputStream()
            if (bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, stream)) {
                stream.toByteArray()
            } else {
                null
            }
        } catch (_: OutOfMemoryError) {
            null
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeStickerBitmap(sourceFile: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
        val invalidBounds = bounds.outWidth <= 0 || bounds.outHeight <= 0
        val exceedsLimit = bounds.outWidth > MAX_INPUT_DIMENSION_PX || bounds.outHeight > MAX_INPUT_DIMENSION_PX
        if (invalidBounds || exceedsLimit) {
            return null
        }
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        return try {
            BitmapFactory.decodeFile(sourceFile.absolutePath, options)
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun storePngBytes(sha256: String, bytes: ByteArray): TranscodeResult {
        return try {
            val savedFile = pngCacheStore.put(sha256, bytes)
            TranscodeResult.Success(file = savedFile, cacheHit = false)
        } catch (_: IOException) {
            TranscodeResult.Failure(ERROR_DISK_IO, MSG_DISK_IO)
        } catch (_: SecurityException) {
            TranscodeResult.Failure(ERROR_DISK_IO, MSG_DISK_IO)
        } catch (_: IllegalArgumentException) {
            TranscodeResult.Failure(ERROR_DISK_IO, MSG_DISK_IO)
        }
    }

    companion object {
        const val ERROR_DISK_IO = "KMOJI_ERR_DISK_IO"
        const val ERROR_IMAGE_DECODE = "KMOJI_ERR_IMAGE_DECODE"
        private const val PNG_QUALITY = 100
        private const val MAX_INPUT_DIMENSION_PX = 4096
        private const val MSG_DISK_IO = "Không thể ghi dữ liệu sticker vào bộ nhớ máy."
        private const val MSG_IMAGE_DECODE = "Không đọc được ảnh này. Vui lòng chọn ảnh JPG, PNG hoặc WebP khác."
    }
}
