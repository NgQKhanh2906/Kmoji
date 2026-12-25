package com.kmoji.keyboard.delivery

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.ime.delivery.GifTranscoder
import com.kmoji.keyboard.ime.delivery.PngTranscoder
import com.kmoji.keyboard.ime.delivery.TranscodeResult
import com.kmoji.keyboard.security.ImageFormat
import com.kmoji.keyboard.security.ImageMagicBytesValidator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TranscoderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun pngTranscoderProducesValidPngAndHitsCacheOnSecondCall() = runBlocking {
        val source = writeWebpFixture("sticker_png.webp", createStickerBitmap(220, 180))
        val cacheStore = PngCacheStore(tempFolder.newFolder("png_cache"))
        val transcoder = PngTranscoder(cacheStore, Dispatchers.Unconfined)
        val sha256 = "aaaa1111bbbb2222cccc3333dddd4444"

        val first = transcoder.transcode(source, sha256)
        assertThat(first).isInstanceOf(TranscodeResult.Success::class.java)
        val firstSuccess = first as? TranscodeResult.Success ?: error("Expected Success")
        assertThat(firstSuccess.cacheHit).isFalse()

        val bytes = firstSuccess.file.readBytes()
        assertThat(ImageMagicBytesValidator.detectFormat(bytes)).isEqualTo(ImageFormat.PNG)

        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertThat(decoded).isNotNull()
        val bitmap = requireNotNull(decoded)
        try {
            assertThat(bitmap.width).isEqualTo(220)
            assertThat(bitmap.height).isEqualTo(180)
            assertThat(Color.alpha(bitmap.getPixel(0, 0))).isEqualTo(0)
        } finally {
            bitmap.recycle()
        }

        val second = transcoder.transcode(source, sha256)
        assertThat(second).isInstanceOf(TranscodeResult.Success::class.java)
        val secondSuccess = second as? TranscodeResult.Success ?: error("Expected Success")
        assertThat(secondSuccess.cacheHit).isTrue()
        assertThat(secondSuccess.file.absolutePath).isEqualTo(firstSuccess.file.absolutePath)
    }

    @Test
    fun pngTranscoderReturnsDecodeAndDiskErrorsCleanly() = runBlocking {
        val cacheStore = PngCacheStore(tempFolder.newFolder("png_err_cache"))
        val transcoder = PngTranscoder(cacheStore, Dispatchers.Unconfined)

        val missingResult = transcoder.transcode(File(tempFolder.root, "missing.webp"), "deadbeef01")
        assertThat(missingResult).isInstanceOf(TranscodeResult.Failure::class.java)
        val missingFailure = missingResult as? TranscodeResult.Failure ?: error("Expected Failure")
        assertThat(missingFailure.errorCode).isEqualTo(PngTranscoder.ERROR_IMAGE_DECODE)

        val corruptFile = tempFolder.newFile("corrupt.webp").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val corruptResult = transcoder.transcode(corruptFile, "deadbeef02")
        assertThat(corruptResult).isInstanceOf(TranscodeResult.Failure::class.java)
        val corruptFailure = corruptResult as? TranscodeResult.Failure ?: error("Expected Failure")
        assertThat(corruptFailure.errorCode).isEqualTo(PngTranscoder.ERROR_IMAGE_DECODE)

        val source = writeWebpFixture("valid_for_bad_key.webp", createStickerBitmap(32, 32))
        val badKeyResult = transcoder.transcode(source, "../evil")
        assertThat(badKeyResult).isInstanceOf(TranscodeResult.Failure::class.java)
        val badKeyFailure = badKeyResult as? TranscodeResult.Failure ?: error("Expected Failure")
        assertThat(badKeyFailure.errorCode).isEqualTo(PngTranscoder.ERROR_DISK_IO)
    }

    @Test
    fun gifTranscoderProducesValidGif89aWithTransparencyAndHitsCache() = runBlocking {
        val source = writeWebpFixture("sticker_gif.webp", createStickerBitmap(240, 180))
        val cacheStore = GifCacheStore(tempFolder.newFolder("gif_cache"))
        val transcoder = GifTranscoder(cacheStore, Dispatchers.Unconfined)
        val sha256 = "1111aaaa2222bbbb3333cccc4444dddd"

        val first = transcoder.transcode(source, sha256)
        assertThat(first).isInstanceOf(TranscodeResult.Success::class.java)
        val firstSuccess = first as? TranscodeResult.Success ?: error("Expected Success")
        assertThat(firstSuccess.cacheHit).isFalse()

        val bytes = firstSuccess.file.readBytes()
        assertValidGif89aBytes(bytes, expectedWidth = 240, expectedHeight = 180)

        val decoded = BitmapFactory.decodeFile(firstSuccess.file.absolutePath)
        assertThat(decoded).isNotNull()
        val bitmap = requireNotNull(decoded)
        try {
            assertThat(bitmap.width).isEqualTo(240)
            assertThat(bitmap.height).isEqualTo(180)
            assertThat(Color.alpha(bitmap.getPixel(0, 0))).isEqualTo(0)
        } finally {
            bitmap.recycle()
        }

        val second = transcoder.transcode(source, sha256)
        assertThat(second).isInstanceOf(TranscodeResult.Success::class.java)
        val secondSuccess = second as? TranscodeResult.Success ?: error("Expected Success")
        assertThat(secondSuccess.cacheHit).isTrue()
        assertThat(secondSuccess.file.absolutePath).isEqualTo(firstSuccess.file.absolutePath)
    }

    @Test
    fun gifTranscoderScalesOversizedImageAndQuantizesHighColorBitmap() = runBlocking {
        val oversized = writeWebpFixture("oversized.webp", createStickerBitmap(800, 600, colorful = true))
        val cacheStore = GifCacheStore(tempFolder.newFolder("gif_scale_cache"))
        val transcoder = GifTranscoder(cacheStore, Dispatchers.Unconfined)

        val result = transcoder.transcode(oversized, "5555eeee6666ffff")
        assertThat(result).isInstanceOf(TranscodeResult.Success::class.java)
        val success = result as? TranscodeResult.Success ?: error("Expected Success")

        val bytes = success.file.readBytes()
        assertValidGif89aBytes(bytes, expectedWidth = 512, expectedHeight = 384)

        val decoded = BitmapFactory.decodeFile(success.file.absolutePath)
        assertThat(decoded).isNotNull()
        val bitmap = requireNotNull(decoded)
        try {
            assertThat(bitmap.width).isAtMost(GifTranscoder.MAX_DIMENSION_PX)
            assertThat(bitmap.height).isAtMost(GifTranscoder.MAX_DIMENSION_PX)
            assertThat(bitmap.width).isEqualTo(512)
            assertThat(bitmap.height).isEqualTo(384)
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun gifTranscoderReturnsFailureOnTimeoutAndCorruptSource() = runBlocking {
        val source = writeWebpFixture("timeout.webp", createStickerBitmap(128, 128))
        val cacheStore = GifCacheStore(tempFolder.newFolder("gif_timeout_cache"))
        val scheduler = Executors.newSingleThreadScheduledExecutor()
        val delayedDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                scheduler.schedule(block, 150L, TimeUnit.MILLISECONDS)
            }
        }
        try {
            val slowTranscoder = GifTranscoder(
                gifCacheStore = cacheStore,
                dispatcher = delayedDispatcher,
                timeoutMs = 20L
            )
            val timeoutResult = slowTranscoder.transcode(source, "9999000011112222")
            assertThat(timeoutResult).isInstanceOf(TranscodeResult.Failure::class.java)
            val timeoutFailure = timeoutResult as? TranscodeResult.Failure ?: error("Expected Failure")
            assertThat(timeoutFailure.errorCode).isEqualTo(GifTranscoder.ERROR_GIF_TRANSCODE)
        } finally {
            scheduler.shutdownNow()
        }

        val normalTranscoder = GifTranscoder(cacheStore, Dispatchers.Unconfined)
        val corruptFile = tempFolder.newFile("bad_gif_src.webp").apply { writeBytes(byteArrayOf(9, 8, 7)) }
        val corruptResult = normalTranscoder.transcode(corruptFile, "8888777766665555")
        assertThat(corruptResult).isInstanceOf(TranscodeResult.Failure::class.java)
        val corruptFailure = corruptResult as? TranscodeResult.Failure ?: error("Expected Failure")
        assertThat(corruptFailure.errorCode).isEqualTo(GifTranscoder.ERROR_GIF_TRANSCODE)
    }

    private fun assertValidGif89aBytes(bytes: ByteArray, expectedWidth: Int, expectedHeight: Int) {
        assertThat(bytes.size).isGreaterThan(790)
        val header = String(bytes.copyOfRange(0, 6), Charsets.US_ASCII)
        assertThat(header).isEqualTo("GIF89a")
        val width = (bytes[6].toInt() and 0xFF) or ((bytes[7].toInt() and 0xFF) shl 8)
        val height = (bytes[8].toInt() and 0xFF) or ((bytes[9].toInt() and 0xFF) shl 8)
        assertThat(width).isEqualTo(expectedWidth)
        assertThat(height).isEqualTo(expectedHeight)
        assertThat(width).isAtMost(GifTranscoder.MAX_DIMENSION_PX)
        assertThat(height).isAtMost(GifTranscoder.MAX_DIMENSION_PX)
        assertThat(bytes.last()).isEqualTo(0x3B.toByte())

        // Graphic Control Extension immediately follows 6-byte header + 7-byte LSD + 768-byte GCT
        val gceOffset = 6 + 7 + 256 * 3
        assertThat(bytes[gceOffset]).isEqualTo(0x21.toByte())
        assertThat(bytes[gceOffset + 1]).isEqualTo(0xF9.toByte())
        assertThat(bytes[gceOffset + 2]).isEqualTo(0x04.toByte())
        assertThat(bytes[gceOffset + 3]).isEqualTo(0x01.toByte())
    }

    @Suppress("DEPRECATION")
    private fun writeWebpFixture(name: String, bitmap: Bitmap): File {
        val file = tempFolder.newFile(name)
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
        try {
            FileOutputStream(file).use { stream ->
                assertThat(bitmap.compress(format, 90, stream)).isTrue()
            }
        } finally {
            bitmap.recycle()
        }
        return file
    }

    private fun createStickerBitmap(width: Int, height: Int, colorful: Boolean = false): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (!colorful) {
            paint.color = Color.rgb(255, 87, 34)
            canvas.drawCircle(width / 2f, height / 2f, minOf(width, height) * 0.35f, paint)
            paint.color = Color.rgb(33, 150, 243)
            canvas.drawRect(width * 0.35f, height * 0.35f, width * 0.65f, height * 0.65f, paint)
            return bitmap
        }
        val random = Random(1234)
        val step = 16
        for (y in step until height - step step step) {
            for (x in step until width - step step step) {
                paint.color = Color.rgb(random.nextInt(256), random.nextInt(256), random.nextInt(256))
                canvas.drawRect(x.toFloat(), y.toFloat(), (x + step).toFloat(), (y + step).toFloat(), paint)
            }
        }
        return bitmap
    }
}
