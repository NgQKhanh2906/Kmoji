package com.kmoji.keyboard.studio

import android.graphics.Bitmap
import android.graphics.Color
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.features.studio.OutlineColorPreset
import com.kmoji.keyboard.features.studio.StickerOutlineRenderer
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StickerOutlineRendererTest {

    @Test
    fun outline24PxExpandsDimensionsBy48WithoutClippingAndKeepsCornersTransparent() {
        val source = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.RED)

        val result = StickerOutlineRenderer.renderOutline(
            source = source,
            outlineWidthPx = 24,
            outlineColorArgb = OutlineColorPreset.WHITE.colorArgb
        )
        try {
            assertThat(result.width).isEqualTo(112)
            assertThat(result.height).isEqualTo(112)

            assertThat(result.getPixel(0, 56)).isEqualTo(OutlineColorPreset.WHITE.colorArgb)
            assertThat(result.getPixel(111, 56)).isEqualTo(OutlineColorPreset.WHITE.colorArgb)
            assertThat(result.getPixel(56, 0)).isEqualTo(OutlineColorPreset.WHITE.colorArgb)
            assertThat(result.getPixel(56, 111)).isEqualTo(OutlineColorPreset.WHITE.colorArgb)

            assertThat(Color.alpha(result.getPixel(0, 0))).isEqualTo(0)
            assertThat(Color.alpha(result.getPixel(111, 0))).isEqualTo(0)
            assertThat(Color.alpha(result.getPixel(0, 111))).isEqualTo(0)
            assertThat(Color.alpha(result.getPixel(111, 111))).isEqualTo(0)

            assertThat(result.getPixel(56, 56)).isEqualTo(Color.RED)
        } finally {
            result.recycle()
            source.recycle()
        }
    }

    @Test
    fun negativeAndOversizedWidthsAreClampedToZeroAnd24() {
        val source = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.GREEN)

        val zeroResult = StickerOutlineRenderer.renderOutline(source, outlineWidthPx = -5)
        val maxResult = StickerOutlineRenderer.renderOutline(source, outlineWidthPx = 50)
        try {
            assertThat(StickerOutlineRenderer.clampWidth(-5)).isEqualTo(0)
            assertThat(StickerOutlineRenderer.clampWidth(50)).isEqualTo(24)

            assertThat(zeroResult.width).isEqualTo(40)
            assertThat(zeroResult.height).isEqualTo(30)
            assertThat(zeroResult.getPixel(0, 0)).isEqualTo(Color.GREEN)

            assertThat(maxResult.width).isEqualTo(88)
            assertThat(maxResult.height).isEqualTo(78)
            assertThat(maxResult.getPixel(0, 39)).isEqualTo(OutlineColorPreset.WHITE.colorArgb)
            assertThat(Color.alpha(maxResult.getPixel(0, 0))).isEqualTo(0)
        } finally {
            maxResult.recycle()
            zeroResult.recycle()
            source.recycle()
        }
    }

    @Test
    fun allEightPresetColorsExistAndRenderExpectedTint() {
        val expectedColors = listOf(
            0xFFFFFFFF.toInt(),
            0xFF111111.toInt(),
            0xFFFFD600.toInt(),
            0xFFFF4D8D.toInt(),
            0xFF2979FF.toInt(),
            0xFF00C853.toInt(),
            0xFFFF6D00.toInt(),
            0xFF9C27B0.toInt()
        )
        assertThat(OutlineColorPreset.entries.map { it.colorArgb }).containsExactlyElementsIn(expectedColors).inOrder()

        val source = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.CYAN)
        try {
            for (preset in OutlineColorPreset.entries) {
                val result = StickerOutlineRenderer.renderOutline(source, 6, preset.colorArgb)
                try {
                    assertThat(result.getPixel(0, 16)).isEqualTo(preset.colorArgb)
                } finally {
                    result.recycle()
                }
            }
        } finally {
            source.recycle()
        }
    }

    @Test
    fun singlePixelSourceRendersSolidCircularOutline() {
        val source = Bitmap.createBitmap(41, 41, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.TRANSPARENT)
        source.setPixel(20, 20, Color.BLUE)

        val result = StickerOutlineRenderer.renderOutline(
            source = source,
            outlineWidthPx = 10,
            outlineColorArgb = OutlineColorPreset.YELLOW.colorArgb
        )
        try {
            val center = 30
            assertThat(result.getPixel(center, center)).isEqualTo(Color.BLUE)
            assertThat(result.getPixel(center - 10, center)).isEqualTo(OutlineColorPreset.YELLOW.colorArgb)
            assertThat(result.getPixel(center, center - 10)).isEqualTo(OutlineColorPreset.YELLOW.colorArgb)
            assertThat(result.getPixel(center - 7, center - 7)).isEqualTo(OutlineColorPreset.YELLOW.colorArgb)
            assertThat(Color.alpha(result.getPixel(center - 8, center - 8))).isEqualTo(0)
        } finally {
            result.recycle()
            source.recycle()
        }
    }
}
