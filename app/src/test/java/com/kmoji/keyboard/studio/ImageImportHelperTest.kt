package com.kmoji.keyboard.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.features.studio.ImageImportHelper
import com.kmoji.keyboard.features.studio.ImageImportResult
import com.kmoji.keyboard.security.ImageFormat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.CRC32

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageImportHelperTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    private val helper = ImageImportHelper()

    @Test
    fun rejectsSpoofedExecutableBytes() {
        val spoofedExe = "MZ\u0090\u0000fakewebpheader".toByteArray(Charsets.US_ASCII)

        val result = helper.importFromBytes(spoofedExe)

        assertThat(result).isInstanceOf(ImageImportResult.Error::class.java)
        check(result is ImageImportResult.Error)
        assertThat(result.errorCode).isEqualTo(ImageImportHelper.ERROR_CODE_IMAGE_DECODE)
    }

    @Test
    fun rejectsPlainTextRenamedAsWebp() {
        val fakeWebp = "This is plain text disguised as a sticker.webp".toByteArray(Charsets.UTF_8)

        val result = helper.importFromBytes(fakeWebp)

        assertThat(result).isInstanceOf(ImageImportResult.Error::class.java)
        check(result is ImageImportResult.Error)
        assertThat(result.errorCode).isEqualTo(ImageImportHelper.ERROR_CODE_IMAGE_DECODE)
    }

    @Test
    fun rejectsImageBombDimensionsAbove4096Px() {
        val bombPngHeader = buildPngHeaderWithDimensions(width = 5000, height = 5000)

        val result = helper.importFromBytes(bombPngHeader)

        assertThat(result).isInstanceOf(ImageImportResult.Error::class.java)
        check(result is ImageImportResult.Error)
        assertThat(result.errorCode).isEqualTo(ImageImportHelper.ERROR_CODE_IMAGE_DECODE)
    }

    @Test
    fun rejectsPayloadExceeding15MbLimit() {
        val pngPrefix = buildPngHeaderWithDimensions(width = 64, height = 64)
        val oversized = ByteArray((ImageImportHelper.MAX_INPUT_BYTES + 1L).toInt())
        pngPrefix.copyInto(oversized)

        val result = helper.importFromBytes(oversized)

        assertThat(result).isInstanceOf(ImageImportResult.Error::class.java)
        check(result is ImageImportResult.Error)
        assertThat(result.errorCode).isEqualTo(ImageImportHelper.ERROR_CODE_IMAGE_DECODE)
    }

    @Test
    fun downscalesPortrait3000x4000To768x1024() {
        val source = Bitmap.createBitmap(3000, 4000, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.BLUE)
        val jpegBytes = ByteArrayOutputStream().use { out ->
            source.compress(Bitmap.CompressFormat.JPEG, 50, out)
            out.toByteArray()
        }
        source.recycle()

        val result = helper.importFromBytes(jpegBytes, maxLongEdge = 1024)

        assertThat(result).isInstanceOf(ImageImportResult.Success::class.java)
        check(result is ImageImportResult.Success)
        assertThat(result.format).isEqualTo(ImageFormat.JPEG)
        assertThat(result.originalWidth).isEqualTo(3000)
        assertThat(result.originalHeight).isEqualTo(4000)
        assertThat(result.bitmap.width).isEqualTo(768)
        assertThat(result.bitmap.height).isEqualTo(1024)
        result.bitmap.recycle()
    }

    @Test
    fun appliesExifOrientationRotate90Degrees() {
        val source = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(source)
        val leftPaint = Paint().apply { color = Color.RED }
        val rightPaint = Paint().apply { color = Color.BLUE }
        canvas.drawRect(0f, 0f, 60f, 80f, leftPaint)
        canvas.drawRect(60f, 0f, 120f, 80f, rightPaint)

        val rawJpeg = ByteArrayOutputStream().use { out ->
            source.compress(Bitmap.CompressFormat.JPEG, 95, out)
            out.toByteArray()
        }
        source.recycle()

        val jpegWithExif = injectExifOrientation(rawJpeg, orientation = 6)

        val result = helper.importFromBytes(jpegWithExif)

        assertThat(result).isInstanceOf(ImageImportResult.Success::class.java)
        check(result is ImageImportResult.Success)
        assertThat(result.bitmap.width).isEqualTo(80)
        assertThat(result.bitmap.height).isEqualTo(120)

        val topPixel = result.bitmap.getPixel(40, 20)
        val bottomPixel = result.bitmap.getPixel(40, 100)
        assertThat(Color.red(topPixel)).isGreaterThan(180)
        assertThat(Color.blue(bottomPixel)).isGreaterThan(180)
        result.bitmap.recycle()
    }

    @Test
    fun importsValidImageFromUriAndRejectsInvalidUriContent() {
        val context: Context = RuntimeEnvironment.getApplication()
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.GREEN)
        val validFile = tempFolder.newFile("sample.png")
        validFile.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()

        val validResult = helper.importFromUri(context, Uri.fromFile(validFile))
        assertThat(validResult).isInstanceOf(ImageImportResult.Success::class.java)
        check(validResult is ImageImportResult.Success)
        assertThat(validResult.format).isEqualTo(ImageFormat.PNG)
        assertThat(validResult.bitmap.width).isEqualTo(64)
        assertThat(validResult.bitmap.height).isEqualTo(64)
        validResult.bitmap.recycle()

        val spoofedFile = tempFolder.newFile("spoofed.webp")
        spoofedFile.writeText("not a webp")
        val invalidResult = helper.importFromUri(context, Uri.fromFile(spoofedFile))
        assertThat(invalidResult).isInstanceOf(ImageImportResult.Error::class.java)
    }

    private fun buildPngHeaderWithDimensions(width: Int, height: Int): ByteArray {
        val signature = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47,
            0x0D, 0x0A, 0x1A, 0x0A
        )
        val chunkTypeAndData = ByteBuffer.allocate(17).apply {
            put("IHDR".toByteArray(Charsets.US_ASCII))
            putInt(width)
            putInt(height)
            put(8)
            put(6)
            put(0)
            put(0)
            put(0)
        }.array()
        val crc = CRC32().apply { update(chunkTypeAndData) }.value.toInt()
        val iendChunk = byteArrayOf(
            0x00, 0x00, 0x00, 0x00,
            0x49, 0x45, 0x4E, 0x44,
            0xAE.toByte(), 0x42, 0x60, 0x82.toByte()
        )
        return ByteBuffer.allocate(signature.size + 4 + chunkTypeAndData.size + 4 + iendChunk.size).apply {
            put(signature)
            putInt(13)
            put(chunkTypeAndData)
            putInt(crc)
            put(iendChunk)
        }.array()
    }

    private fun injectExifOrientation(jpegBytes: ByteArray, orientation: Int): ByteArray {
        val app1Segment = byteArrayOf(
            0xFF.toByte(), 0xE1.toByte(),
            0x00, 0x22,
            0x45, 0x78, 0x69, 0x66, 0x00, 0x00,
            0x49, 0x49,
            0x2A, 0x00,
            0x08, 0x00, 0x00, 0x00,
            0x01, 0x00,
            0x12, 0x01,
            0x03, 0x00,
            0x01, 0x00, 0x00, 0x00,
            orientation.toByte(), 0x00, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00
        )
        val out = ByteArrayOutputStream(jpegBytes.size + app1Segment.size)
        out.write(jpegBytes, 0, 2)
        out.write(app1Segment)
        out.write(jpegBytes, 2, jpegBytes.size - 2)
        return out.toByteArray()
    }
}
