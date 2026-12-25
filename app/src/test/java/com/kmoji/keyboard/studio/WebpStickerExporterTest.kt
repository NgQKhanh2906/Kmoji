package com.kmoji.keyboard.studio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.features.studio.ExportRequest
import com.kmoji.keyboard.features.studio.OutlineColorPreset
import com.kmoji.keyboard.features.studio.StudioFont
import com.kmoji.keyboard.features.studio.TextOverlayLayer
import com.kmoji.keyboard.features.studio.TextOverlayState
import com.kmoji.keyboard.features.studio.WebpStickerExporter
import com.kmoji.keyboard.security.ImageFormat
import com.kmoji.keyboard.security.ImageMagicBytesValidator
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import kotlin.random.Random
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WebpStickerExporterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun textOverlayStateEnforcesMaxThreeLayersAndSupportsTransforms() {
        assertThat(StudioFont.entries.map { it.fontResourceName }).containsExactly(
            "be_vietnam_pro_bold",
            "baloo2_extrabold",
            "bangers_regular",
            "jetbrains_mono_bold"
        ).inOrder()

        var state = TextOverlayState()
        state = state.addLayer(TextOverlayLayer(id = "l1", text = "Xin chào")).getOrThrow()
        state = state.addLayer(TextOverlayLayer(id = "l2", text = "Việt Nam")).getOrThrow()
        state = state.addLayer(TextOverlayLayer(id = "l3", text = "Kmoji")).getOrThrow()

        val fourthResult = state.addLayer(TextOverlayLayer(id = "l4", text = "Vượt giới hạn"))
        assertThat(fourthResult.isFailure).isTrue()
        assertThat(fourthResult.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)

        val transformed = state.updateTransform(
            layerId = "l1",
            offsetX = 12f,
            offsetY = -20f,
            scale = 10f,
            rotationDegrees = 15f
        )
        val firstLayer = transformed.layers.first { it.id == "l1" }
        assertThat(firstLayer.offsetX).isEqualTo(12f)
        assertThat(firstLayer.offsetY).isEqualTo(-20f)
        assertThat(firstLayer.scale).isEqualTo(TextOverlayState.MAX_SCALE)
        assertThat(firstLayer.rotationDegrees).isEqualTo(15f)

        val removed = transformed.removeLayer("l2")
        assertThat(removed.layers).hasSize(2)
        assertThat(removed.addLayer(TextOverlayLayer(id = "l4", text = "OK")).isSuccess).isTrue()
    }

    @Test
    fun exportRendersVietnameseMultilineTextAndProducesValid512TransparentWebp() {
        val source = Bitmap.createBitmap(200, 160, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.CYAN)
        val outputFile = File(tempFolder.root, "nested/sticker_out.webp")

        val overlay = TextOverlayState()
            .addLayer(
                TextOverlayLayer(
                    id = "main",
                    text = "Xin chào\nKmoji Việt Nam",
                    font = StudioFont.BALOO_2_EXTRABOLD,
                    colorArgb = 0xFFFFD600.toInt(),
                    strokeEnabled = true,
                    strokeColorArgb = 0xFF111111.toInt(),
                    strokeWidthPx = 6f,
                    offsetX = 0f,
                    offsetY = 16f,
                    scale = 1.0f,
                    rotationDegrees = -6f
                )
            )
            .getOrThrow()

        try {
            val result = WebpStickerExporter().export(
                ExportRequest(
                    source = source,
                    outputFile = outputFile,
                    outlineWidthPx = 16,
                    outlineColorArgb = OutlineColorPreset.WHITE.colorArgb,
                    textOverlay = overlay
                )
            )
            assertThat(result.isSuccess).isTrue()
            val exported = result.getOrThrow()
            val writtenBytes = outputFile.readBytes()

            assertThat(ImageMagicBytesValidator.detectFormat(writtenBytes)).isEqualTo(ImageFormat.WEBP)
            assertThat(exported.width).isEqualTo(512)
            assertThat(exported.height).isEqualTo(512)
            assertThat(exported.sizeBytes).isEqualTo(writtenBytes.size.toLong())
            assertThat(exported.sizeBytes).isAtMost(WebpStickerExporter.MAX_OUTPUT_BYTES.toLong())
            assertThat(exported.sha256).isEqualTo(computeSha256(writtenBytes))
            assertThat(exported.sha256).hasLength(64)

            val decoded = BitmapFactory.decodeByteArray(writtenBytes, 0, writtenBytes.size)
            assertThat(decoded).isNotNull()
            val bitmap = requireNotNull(decoded)
            try {
                assertThat(bitmap.width).isEqualTo(512)
                assertThat(bitmap.height).isEqualTo(512)
                assertThat(Color.alpha(bitmap.getPixel(0, 0))).isEqualTo(0)
                assertThat(Color.alpha(bitmap.getPixel(511, 511))).isEqualTo(0)
            } finally {
                bitmap.recycle()
            }
        } finally {
            source.recycle()
        }
    }

    @Test
    fun exportCompressesDenseColorfulBitmapWithin150Kb() {
        val source = createDenseColorfulBitmap(440, 440)
        val outputFile = File(tempFolder.root, "dense.webp")
        try {
            val result = WebpStickerExporter().export(
                ExportRequest(
                    source = source,
                    outputFile = outputFile,
                    outlineWidthPx = 12,
                    outlineColorArgb = OutlineColorPreset.PINK.colorArgb
                )
            )
            assertThat(result.isSuccess).isTrue()
            val exported = result.getOrThrow()
            val bytes = outputFile.readBytes()

            assertThat(ImageMagicBytesValidator.detectFormat(bytes)).isEqualTo(ImageFormat.WEBP)
            assertThat(exported.sizeBytes).isAtMost(WebpStickerExporter.MAX_OUTPUT_BYTES.toLong())
            assertThat(exported.quality).isIn(WebpStickerExporter.DEFAULT_QUALITY_STEPS)
            assertThat(exported.sha256).isEqualTo(computeSha256(bytes))
        } finally {
            source.recycle()
        }
    }

    @Test
    fun exportFailsCleanlyWhenSizeLimitCannotBeMet() {
        val source = createDenseColorfulBitmap(300, 300)
        val outputFile = File(tempFolder.root, "impossible.webp")
        try {
            val exporter = WebpStickerExporter(maxOutputBytes = 10)
            val result = exporter.export(ExportRequest(source = source, outputFile = outputFile))
            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
            assertThat(outputFile.exists()).isFalse()
        } finally {
            source.recycle()
        }
    }

    @Test
    fun exportRejectsRecycledSourceBitmap() {
        val source = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        source.recycle()
        val outputFile = File(tempFolder.root, "recycled.webp")

        val result = WebpStickerExporter().export(ExportRequest(source = source, outputFile = outputFile))
        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun createDenseColorfulBitmap(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val random = Random(42)
        val cellSize = 4
        for (y in 0 until height step cellSize) {
            for (x in 0 until width step cellSize) {
                paint.color = Color.rgb(
                    random.nextInt(256),
                    random.nextInt(256),
                    random.nextInt(256)
                )
                canvas.drawRect(
                    x.toFloat(),
                    y.toFloat(),
                    (x + cellSize).toFloat(),
                    (y + cellSize).toFloat(),
                    paint
                )
            }
        }
        return bitmap
    }

    private fun computeSha256(bytes: ByteArray): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { byte -> String.format(Locale.ROOT, "%02x", byte) }
    }
}
