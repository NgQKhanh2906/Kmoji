package com.kmoji.keyboard.ime.delivery

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.kmoji.keyboard.data.local.GifCacheStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

/**
 * Pure-Kotlin static-frame GIF89a transcoder backed by [GifCacheStore].
 * Scales input proportionally within [maxDimensionPx], quantizes up to 255 opaque colors plus
 * 1 transparent index (255), and wraps work in [withTimeoutOrNull] with [timeoutMs].
 */
class GifTranscoder(
    private val gifCacheStore: GifCacheStore,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    private val maxDimensionPx: Int = MAX_DIMENSION_PX
) {

    init {
        require(maxDimensionPx in 1..MAX_DIMENSION_PX) {
            "maxDimensionPx must be within 1..$MAX_DIMENSION_PX"
        }
    }

    suspend fun transcode(sourceFile: File, sha256: String): TranscodeResult {
        val result = withTimeoutOrNull(timeoutMs) {
            withContext(dispatcher) {
                transcodeInternal(sourceFile, sha256)
            }
        }
        return result ?: TranscodeResult.Failure(ERROR_GIF_TRANSCODE, MSG_GIF_TRANSCODE)
    }

    private suspend fun transcodeInternal(sourceFile: File, sha256: String): TranscodeResult {
        return try {
            val cached = gifCacheStore.get(sha256)
            if (cached != null) {
                return TranscodeResult.Success(file = cached, cacheHit = true)
            }
            val bitmap = decodeAndScale(sourceFile)
                ?: return TranscodeResult.Failure(ERROR_GIF_TRANSCODE, MSG_GIF_TRANSCODE)
            val gifBytes = try {
                encodeGif89a(bitmap)
            } finally {
                bitmap.recycle()
            }
            val savedFile = gifCacheStore.put(sha256, gifBytes)
            TranscodeResult.Success(file = savedFile, cacheHit = false)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            TranscodeResult.Failure(ERROR_GIF_TRANSCODE, MSG_GIF_TRANSCODE)
        } catch (_: SecurityException) {
            TranscodeResult.Failure(ERROR_GIF_TRANSCODE, MSG_GIF_TRANSCODE)
        } catch (_: IllegalArgumentException) {
            TranscodeResult.Failure(ERROR_GIF_TRANSCODE, MSG_GIF_TRANSCODE)
        } catch (_: IllegalStateException) {
            TranscodeResult.Failure(ERROR_GIF_TRANSCODE, MSG_GIF_TRANSCODE)
        } catch (_: OutOfMemoryError) {
            TranscodeResult.Failure(ERROR_GIF_TRANSCODE, MSG_GIF_TRANSCODE)
        }
    }

    private fun decodeAndScale(sourceFile: File): Bitmap? {
        if (!sourceFile.isFile) {
            return null
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
        val outW = bounds.outWidth
        val outH = bounds.outHeight
        val invalidBounds = outW <= 0 || outH <= 0
        val exceedsLimit = outW > MAX_INPUT_DIMENSION_PX || outH > MAX_INPUT_DIMENSION_PX
        if (invalidBounds || exceedsLimit) {
            return null
        }
        var sample = 1
        while (outW / (sample * 2) >= maxDimensionPx && outH / (sample * 2) >= maxDimensionPx) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts) ?: return null
        val largestSide = maxOf(decoded.width, decoded.height)
        return if (largestSide <= maxDimensionPx) {
            decoded
        } else {
            val scale = maxDimensionPx.toFloat() / largestSide.toFloat()
            val targetW = (decoded.width * scale).roundToInt().coerceIn(1, maxDimensionPx)
            val targetH = (decoded.height * scale).roundToInt().coerceIn(1, maxDimensionPx)
            val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            if (scaled !== decoded) decoded.recycle()
            scaled
        }
    }

    private suspend fun encodeGif89a(bitmap: Bitmap): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        coroutineContext.ensureActive()

        val quantized = buildPaletteAndIndices(pixels)
        coroutineContext.ensureActive()

        val lzwBytes = encodeLzw(quantized.indices)
        val out = ByteArrayOutputStream(lzwBytes.size + HEADER_OVERHEAD_BYTES)
        writeHeaderAndFrame(out, width, height, quantized.palette)
        out.write(LZW_MIN_CODE_SIZE)
        var offset = 0
        while (offset < lzwBytes.size) {
            val chunkSize = minOf(MAX_SUB_BLOCK_SIZE, lzwBytes.size - offset)
            out.write(chunkSize)
            out.write(lzwBytes, offset, chunkSize)
            offset += chunkSize
        }
        out.write(BLOCK_TERMINATOR)
        out.write(GIF_TRAILER)
        return out.toByteArray()
    }

    private data class QuantizedFrame(val palette: ByteArray, val indices: ByteArray)

    private data class ColorBox(val entries: List<Int>) {
        var rMin = 31
        var rMax = 0
        var gMin = 31
        var gMax = 0
        var bMin = 31
        var bMax = 0

        init {
            for (bucket in entries) {
                val r = (bucket ushr 10) and 0x1F
                val g = (bucket ushr 5) and 0x1F
                val b = bucket and 0x1F
                rMin = minOf(rMin, r)
                rMax = maxOf(rMax, r)
                gMin = minOf(gMin, g)
                gMax = maxOf(gMax, g)
                bMin = minOf(bMin, b)
                bMax = maxOf(bMax, b)
            }
        }

        val maxRange: Int get() = maxOf(rMax - rMin, gMax - gMin, bMax - bMin)
    }

    private suspend fun buildPaletteAndIndices(pixels: IntArray): QuantizedFrame {
        val histogram = IntArray(BUCKET_COUNT)
        val exactColors = LinkedHashMap<Int, Int>()
        var exactOverflow = false
        for (i in pixels.indices) {
            val argb = pixels[i]
            if (((argb ushr 24) and 0xFF) < ALPHA_THRESHOLD) continue
            val rgb = argb and 0x00FFFFFF
            val bucket = (((rgb ushr 19) and 0x1F) shl 10) or
                (((rgb ushr 11) and 0x1F) shl 5) or
                ((rgb ushr 3) and 0x1F)
            histogram[bucket]++
            if (!exactOverflow && !exactColors.containsKey(rgb)) {
                if (exactColors.size < MAX_OPAQUE_COLORS) {
                    exactColors[rgb] = exactColors.size
                } else {
                    exactOverflow = true
                }
            }
        }
        if (exactOverflow) {
            return quantizeMedianCut(pixels, histogram)
        }
        val palette = ByteArray(PALETTE_SIZE * 3)
        for ((rgb, idx) in exactColors) {
            palette[idx * 3] = ((rgb ushr 16) and 0xFF).toByte()
            palette[idx * 3 + 1] = ((rgb ushr 8) and 0xFF).toByte()
            palette[idx * 3 + 2] = (rgb and 0xFF).toByte()
        }
        val indices = ByteArray(pixels.size) { i ->
            val argb = pixels[i]
            if (((argb ushr 24) and 0xFF) < ALPHA_THRESHOLD) {
                TRANSPARENT_INDEX.toByte()
            } else {
                (exactColors[argb and 0x00FFFFFF] ?: 0).toByte()
            }
        }
        return QuantizedFrame(palette, indices)
    }

    private suspend fun quantizeMedianCut(pixels: IntArray, histogram: IntArray): QuantizedFrame {
        val activeBuckets = (0 until BUCKET_COUNT).filter { histogram[it] > 0 }
        val boxes = splitMedianCutBoxes(activeBuckets, histogram)
        val palette = ByteArray(PALETTE_SIZE * 3)
        for (idx in boxes.indices) {
            var sumR = 0L
            var sumG = 0L
            var sumB = 0L
            var total = 0L
            for (bucket in boxes[idx].entries) {
                val count = histogram[bucket].toLong()
                sumR += (((bucket ushr 10) and 0x1F) shl 3) * count
                sumG += (((bucket ushr 5) and 0x1F) shl 3) * count
                sumB += ((bucket and 0x1F) shl 3) * count
                total += count
            }
            if (total > 0L) {
                palette[idx * 3] = (sumR / total).coerceIn(0L, 255L).toByte()
                palette[idx * 3 + 1] = (sumG / total).coerceIn(0L, 255L).toByte()
                palette[idx * 3 + 2] = (sumB / total).coerceIn(0L, 255L).toByte()
            }
        }
        coroutineContext.ensureActive()
        val bucketLut = IntArray(BUCKET_COUNT) { -1 }
        val colorCount = boxes.size
        val indices = ByteArray(pixels.size) { i ->
            if (i and 0x3FFF == 0) coroutineContext.ensureActive()
            val argb = pixels[i]
            if (((argb ushr 24) and 0xFF) < ALPHA_THRESHOLD) {
                return@ByteArray TRANSPARENT_INDEX.toByte()
            }
            val rgb = argb and 0x00FFFFFF
            val bucket = (((rgb ushr 19) and 0x1F) shl 10) or
                (((rgb ushr 11) and 0x1F) shl 5) or
                ((rgb ushr 3) and 0x1F)
            var mapped = bucketLut[bucket]
            if (mapped < 0) {
                mapped = findNearestColor(rgb, palette, colorCount)
                bucketLut[bucket] = mapped
            }
            mapped.toByte()
        }
        return QuantizedFrame(palette, indices)
    }

    private fun findNearestColor(rgb: Int, palette: ByteArray, colorCount: Int): Int {
        val pr = (rgb ushr 16) and 0xFF
        val pg = (rgb ushr 8) and 0xFF
        val pb = rgb and 0xFF
        var bestIdx = 0
        var bestDist = Int.MAX_VALUE
        for (c in 0 until colorCount) {
            val dr = pr - (palette[c * 3].toInt() and 0xFF)
            val dg = pg - (palette[c * 3 + 1].toInt() and 0xFF)
            val db = pb - (palette[c * 3 + 2].toInt() and 0xFF)
            val dist = dr * dr + dg * dg + db * db
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = c
            }
        }
        return bestIdx
    }

    private fun splitMedianCutBoxes(activeBuckets: List<Int>, histogram: IntArray): List<ColorBox> {
        val boxes = mutableListOf(ColorBox(activeBuckets))
        while (boxes.size < MAX_OPAQUE_COLORS) {
            val targetIdx = boxes.indices
                .filter { boxes[it].entries.size > 1 && boxes[it].maxRange > 0 }
                .maxByOrNull { boxes[it].maxRange }
                ?: break
            val target = boxes.removeAt(targetIdx)
            val rRange = target.rMax - target.rMin
            val gRange = target.gMax - target.gMin
            val bRange = target.bMax - target.bMin
            val shift = when {
                rRange >= gRange && rRange >= bRange -> 10
                gRange >= bRange -> 5
                else -> 0
            }
            val sorted = target.entries.sortedBy { (it ushr shift) and 0x1F }
            val halfWeight = sorted.sumOf { histogram[it].toLong() } / 2L
            var cumulative = 0L
            var splitPos = 1
            for (i in 0 until sorted.lastIndex) {
                cumulative += histogram[sorted[i]].toLong()
                splitPos = i + 1
                if (cumulative >= halfWeight) break
            }
            boxes.add(ColorBox(sorted.subList(0, splitPos)))
            boxes.add(ColorBox(sorted.subList(splitPos, sorted.size)))
        }
        return boxes
    }

    private fun writeHeaderAndFrame(
        out: ByteArrayOutputStream,
        width: Int,
        height: Int,
        palette: ByteArray
    ) {
        // Header: GIF89a
        out.write(GIF89A_HEADER)
        // Logical Screen Descriptor
        out.write(width and 0xFF)
        out.write((width ushr 8) and 0xFF)
        out.write(height and 0xFF)
        out.write((height ushr 8) and 0xFF)
        out.write(LSD_PACKED_GCT_256)
        out.write(TRANSPARENT_INDEX)
        out.write(0x00)
        // Global Color Table (256 * 3 bytes)
        out.write(palette)
        // Graphic Control Extension: disposal=0, transparent flag=1, index=255
        out.write(GCE_INTRODUCER)
        out.write(GCE_LABEL)
        out.write(GCE_BLOCK_SIZE)
        out.write(GCE_PACKED_TRANSPARENT)
        out.write(0x00)
        out.write(0x00)
        out.write(TRANSPARENT_INDEX)
        out.write(BLOCK_TERMINATOR)
        // Image Descriptor
        out.write(IMAGE_SEPARATOR)
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)
        out.write(width and 0xFF)
        out.write((width ushr 8) and 0xFF)
        out.write(height and 0xFF)
        out.write((height ushr 8) and 0xFF)
        out.write(0x00)
    }

    private suspend fun encodeLzw(indices: ByteArray): ByteArray {
        val clearCode = 1 shl LZW_MIN_CODE_SIZE
        val firstFreeCode = clearCode + 2
        var codeSize = LZW_MIN_CODE_SIZE + 1
        var nextCode = firstFreeCode
        val out = ByteArrayOutputStream(indices.size / 2 + 64)
        var bitBuffer = clearCode
        var bitCount = codeSize
        val table = HashMap<Int, Int>(MAX_TABLE_SIZE)
        var prefix = indices[0].toInt() and 0xFF
        val pending = IntArray(2)
        for (i in 1 until indices.size) {
            if (i and 0x0FFF == 0) coroutineContext.ensureActive()
            val symbol = indices[i].toInt() and 0xFF
            val key = (prefix shl 8) or symbol
            val existing = table[key]
            if (existing != null) {
                prefix = existing
                continue
            }
            val emitSize = codeSize
            var pendingCount = 1
            pending[0] = prefix
            if (nextCode < MAX_TABLE_SIZE) {
                table[key] = nextCode
                if (nextCode >= (1 shl codeSize) && codeSize < MAX_CODE_SIZE) codeSize++
                nextCode++
            } else {
                pending[1] = clearCode
                pendingCount = 2
                table.clear()
                nextCode = firstFreeCode
                codeSize = LZW_MIN_CODE_SIZE + 1
            }
            for (p in 0 until pendingCount) {
                bitBuffer = bitBuffer or (pending[p] shl bitCount)
                bitCount += emitSize
                while (bitCount >= 8) {
                    out.write(bitBuffer and 0xFF)
                    bitBuffer = bitBuffer ushr 8
                    bitCount -= 8
                }
            }
            prefix = symbol
        }
        pending[0] = prefix
        pending[1] = clearCode + 1
        for (p in 0..1) {
            bitBuffer = bitBuffer or (pending[p] shl bitCount)
            bitCount += codeSize
            while (bitCount >= 8) {
                out.write(bitBuffer and 0xFF)
                bitBuffer = bitBuffer ushr 8
                bitCount -= 8
            }
        }
        if (bitCount > 0) out.write(bitBuffer and 0xFF)
        return out.toByteArray()
    }

    companion object {
        const val ERROR_GIF_TRANSCODE = "KMOJI_ERR_GIF_TRANSCODE"
        const val DEFAULT_TIMEOUT_MS = 3000L
        const val MAX_DIMENSION_PX = 512

        private const val MAX_INPUT_DIMENSION_PX = 4096
        private const val PALETTE_SIZE = 256
        private const val MAX_OPAQUE_COLORS = 255
        private const val TRANSPARENT_INDEX = 255
        private const val ALPHA_THRESHOLD = 128
        private const val BUCKET_COUNT = 32_768
        private const val LZW_MIN_CODE_SIZE = 8
        private const val MAX_CODE_SIZE = 12
        private const val MAX_TABLE_SIZE = 4096
        private const val MAX_SUB_BLOCK_SIZE = 255
        private const val HEADER_OVERHEAD_BYTES = 800

        private val GIF89A_HEADER = byteArrayOf(
            'G'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(),
            '8'.code.toByte(), '9'.code.toByte(), 'a'.code.toByte()
        )
        private const val LSD_PACKED_GCT_256 = 0xF7
        private const val GCE_INTRODUCER = 0x21
        private const val GCE_LABEL = 0xF9
        private const val GCE_BLOCK_SIZE = 0x04
        private const val GCE_PACKED_TRANSPARENT = 0x01
        private const val IMAGE_SEPARATOR = 0x2C
        private const val BLOCK_TERMINATOR = 0x00
        private const val GIF_TRAILER = 0x3B

        private const val MSG_GIF_TRANSCODE = "Không chuyển đổi nhanh được định dạng — Đã sao chép để bạn dán."
    }
}
