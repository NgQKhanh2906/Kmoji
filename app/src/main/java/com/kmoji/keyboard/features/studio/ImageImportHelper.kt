package com.kmoji.keyboard.features.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.kmoji.keyboard.security.ImageFormat
import com.kmoji.keyboard.security.ImageMagicBytesValidator
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlin.math.roundToInt

sealed interface ImageImportResult {
    data class Success(
        val bitmap: Bitmap,
        val format: ImageFormat,
        val originalWidth: Int,
        val originalHeight: Int
    ) : ImageImportResult

    data class Error(
        val errorCode: String,
        val userMessage: String
    ) : ImageImportResult
}

class ImageImportHelper {

    fun importFromBytes(
        bytes: ByteArray,
        maxLongEdge: Int = DEFAULT_MAX_LONG_EDGE
    ): ImageImportResult {
        val format = ImageMagicBytesValidator.detectFormat(bytes)
        if (bytes.isEmpty() || bytes.size.toLong() > MAX_INPUT_BYTES || format == ImageFormat.UNKNOWN) {
            return DECODE_ERROR
        }

        val bounds = decodeAndValidateBounds(bytes) ?: return DECODE_ERROR
        val safeMaxEdge = maxLongEdge.coerceAtLeast(1)
        val decoded = decodeSampledBitmap(bytes, bounds.first, bounds.second, safeMaxEdge)
            ?: return DECODE_ERROR
        val scaled = scaleDownIfNeeded(decoded, safeMaxEdge)
        val oriented = applyExifOrientation(scaled, readExifOrientation(bytes))

        return ImageImportResult.Success(
            bitmap = oriented,
            format = format,
            originalWidth = bounds.first,
            originalHeight = bounds.second
        )
    }

    fun importFromUri(
        context: Context,
        uri: Uri,
        maxLongEdge: Int = DEFAULT_MAX_LONG_EDGE
    ): ImageImportResult {
        val bytes = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                readBytesWithLimit(stream, MAX_INPUT_BYTES)
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

        return if (bytes != null) importFromBytes(bytes, maxLongEdge) else DECODE_ERROR
    }

    private fun readBytesWithLimit(inputStream: InputStream, maxBytes: Long): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(STREAM_BUFFER_SIZE_BYTES)
        var totalRead = 0L
        var read = inputStream.read(buffer)
        while (read != -1) {
            totalRead += read
            if (totalRead > maxBytes) {
                return null
            }
            output.write(buffer, 0, read)
            read = inputStream.read(buffer)
        }
        return output.toByteArray()
    }

    private fun decodeAndValidateBounds(bytes: ByteArray): Pair<Int, Int>? {
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOptions)
        val rawWidth = boundsOptions.outWidth
        val rawHeight = boundsOptions.outHeight
        val validation = ImageMagicBytesValidator.validateImageBounds(
            width = rawWidth,
            height = rawHeight,
            maxDim = MAX_IMAGE_DIMENSION,
            maxBytes = MAX_INPUT_BYTES,
            actualBytes = bytes.size.toLong()
        )
        return if (validation.isSuccess) rawWidth to rawHeight else null
    }

    private fun decodeSampledBitmap(
        bytes: ByteArray,
        rawWidth: Int,
        rawHeight: Int,
        maxLongEdge: Int
    ): Bitmap? {
        val longEdge = maxOf(rawWidth, rawHeight)
        var sampleSize = 1
        while (longEdge / (sampleSize * 2) >= maxLongEdge) {
            sampleSize *= 2
        }
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxLongEdge: Int): Bitmap {
        val longEdge = maxOf(bitmap.width, bitmap.height)
        if (longEdge <= maxLongEdge) {
            return bitmap
        }
        val scale = maxLongEdge.toFloat() / longEdge.toFloat()
        val targetWidth = (bitmap.width * scale).roundToInt().coerceIn(1, maxLongEdge)
        val targetHeight = (bitmap.height * scale).roundToInt().coerceIn(1, maxLongEdge)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        if (scaled !== bitmap && !bitmap.isRecycled) {
            bitmap.recycle()
        }
        return scaled
    }

    private fun readExifOrientation(bytes: ByteArray): Int {
        return try {
            ByteArrayInputStream(bytes).use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        } catch (_: IOException) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true
        )
        if (transformed !== bitmap && !bitmap.isRecycled) {
            bitmap.recycle()
        }
        return transformed
    }

    companion object {
        const val DEFAULT_MAX_LONG_EDGE = 1024
        const val MAX_IMAGE_DIMENSION = 4096
        const val MAX_INPUT_BYTES = 15L * 1024 * 1024
        const val ERROR_CODE_IMAGE_DECODE = "KMOJI_ERR_IMAGE_DECODE"
        const val ERROR_MESSAGE_IMAGE_DECODE =
            "Không đọc được ảnh này. Vui lòng chọn ảnh JPG, PNG hoặc WebP khác."

        private const val STREAM_BUFFER_SIZE_BYTES = 8 * 1024

        private val DECODE_ERROR = ImageImportResult.Error(
            errorCode = ERROR_CODE_IMAGE_DECODE,
            userMessage = ERROR_MESSAGE_IMAGE_DECODE
        )
    }
}
