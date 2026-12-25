package com.kmoji.keyboard.features.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest

data class ExportRequest(
    val source: Bitmap,
    val outputFile: File,
    val outlineWidthPx: Int = StickerOutlineRenderer.DEFAULT_OUTLINE_PX,
    val outlineColorArgb: Int = OutlineColorPreset.WHITE.colorArgb,
    val textOverlay: TextOverlayState = TextOverlayState(),
    val typefaceProvider: (StudioFont) -> Typeface = { Typeface.DEFAULT_BOLD }
)

data class ExportedSticker(
    val file: File,
    val sha256: String,
    val width: Int = WebpStickerExporter.OUTPUT_SIZE_PX,
    val height: Int = WebpStickerExporter.OUTPUT_SIZE_PX,
    val sizeBytes: Long,
    val quality: Int
)

/**
 * Renders outline + text overlays onto a 512x512 transparent ARGB_8888 canvas and encodes
 * Static WebP using iterative quality reduction: primary steps 90..30, followed by fallback
 * steps 20 and 10 before returning a failure if the output still exceeds [maxOutputBytes].
 */
class WebpStickerExporter(
    private val maxOutputBytes: Int = MAX_OUTPUT_BYTES,
    private val qualitySteps: List<Int> = DEFAULT_QUALITY_STEPS
) {
    companion object {
        const val OUTPUT_SIZE_PX = 512
        const val MAX_OUTPUT_BYTES = 150 * 1024
        val DEFAULT_QUALITY_STEPS: List<Int> = listOf(90, 80, 70, 60, 50, 40, 30, 20, 10)
        private const val HEX_DIGITS = "0123456789abcdef"
    }

    init {
        require(maxOutputBytes > 0) { "maxOutputBytes must be positive" }
        require(qualitySteps.isNotEmpty() && qualitySteps.all { it in 0..100 }) {
            "qualitySteps must be non-empty and within 0..100"
        }
    }

    private data class EncodedWebp(val bytes: ByteArray, val quality: Int)

    fun export(request: ExportRequest): Result<ExportedSticker> {
        if (request.source.isRecycled || request.source.width <= 0 || request.source.height <= 0) {
            return Result.failure(IllegalArgumentException("Source bitmap must be valid and not recycled"))
        }

        val composed = composeStickerBitmap(request)
        val encoded = try {
            encodeWithinLimit(composed)
        } finally {
            composed.recycle()
        } ?: return Result.failure(
            IllegalStateException("Encoded WebP exceeds limit of $maxOutputBytes bytes at lowest quality")
        )

        return writeOutputFile(request.outputFile, encoded.bytes).map {
            ExportedSticker(
                file = request.outputFile,
                sha256 = sha256Hex(encoded.bytes),
                width = OUTPUT_SIZE_PX,
                height = OUTPUT_SIZE_PX,
                sizeBytes = encoded.bytes.size.toLong(),
                quality = encoded.quality
            )
        }
    }

    private fun composeStickerBitmap(request: ExportRequest): Bitmap {
        val outlined = StickerOutlineRenderer.renderOutline(
            source = request.source,
            outlineWidthPx = request.outlineWidthPx,
            outlineColorArgb = request.outlineColorArgb
        )
        val output = Bitmap.createBitmap(OUTPUT_SIZE_PX, OUTPUT_SIZE_PX, Bitmap.Config.ARGB_8888)
        output.eraseColor(Color.TRANSPARENT)

        try {
            val canvas = Canvas(output)
            val scale = minOf(
                OUTPUT_SIZE_PX.toFloat() / outlined.width.toFloat(),
                OUTPUT_SIZE_PX.toFloat() / outlined.height.toFloat()
            )
            val drawWidth = outlined.width * scale
            val drawHeight = outlined.height * scale
            val left = (OUTPUT_SIZE_PX - drawWidth) / 2f
            val top = (OUTPUT_SIZE_PX - drawHeight) / 2f
            val destRect = RectF(left, top, left + drawWidth, top + drawHeight)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(outlined, null, destRect, paint)
            request.textOverlay.drawOnCanvas(canvas, request.typefaceProvider)
        } finally {
            outlined.recycle()
        }
        return output
    }

    private fun encodeWithinLimit(bitmap: Bitmap): EncodedWebp? {
        val format = selectWebpFormat()
        val stream = ByteArrayOutputStream()
        for (quality in qualitySteps) {
            stream.reset()
            val compressed = bitmap.compress(format, quality, stream)
            if (!compressed) continue
            val bytes = stream.toByteArray()
            if (bytes.size <= maxOutputBytes) {
                return EncodedWebp(bytes = bytes, quality = quality)
            }
        }
        return null
    }

    private fun selectWebpFormat(): Bitmap.CompressFormat {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            legacyWebpFormat()
        }
    }

    @Suppress("DEPRECATION")
    private fun legacyWebpFormat(): Bitmap.CompressFormat = Bitmap.CompressFormat.WEBP

    private fun writeOutputFile(outputFile: File, bytes: ByteArray): Result<Unit> {
        return try {
            val parent = outputFile.parentFile
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                return Result.failure(IOException("Failed to create parent directory: ${parent.path}"))
            }
            outputFile.writeBytes(bytes)
            Result.success(Unit)
        } catch (ioError: IOException) {
            Result.failure(ioError)
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val chars = CharArray(digest.size * 2)
        for (i in digest.indices) {
            val value = digest[i].toInt() and 0xFF
            chars[i * 2] = HEX_DIGITS[value ushr 4]
            chars[i * 2 + 1] = HEX_DIGITS[value and 0x0F]
        }
        return String(chars)
    }
}
