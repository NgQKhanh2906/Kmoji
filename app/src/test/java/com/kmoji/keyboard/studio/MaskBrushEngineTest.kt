package com.kmoji.keyboard.studio

import android.graphics.Bitmap
import android.graphics.Color
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.features.studio.BrushMode
import com.kmoji.keyboard.features.studio.BrushPoint
import com.kmoji.keyboard.features.studio.MaskBrushEngine
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MaskBrushEngineTest {

    private lateinit var sourceBitmap: Bitmap
    private lateinit var engine: MaskBrushEngine

    @Before
    fun setUp() {
        sourceBitmap = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        sourceBitmap.eraseColor(Color.argb(255, 200, 80, 40))
        engine = MaskBrushEngine(originalBitmap = sourceBitmap)
    }

    @After
    fun tearDown() {
        engine.dispose()
        if (!sourceBitmap.isRecycled) {
            sourceBitmap.recycle()
        }
    }

    @Test
    fun eraseClearsAlphaAndRestoreBringsBackOriginalPixels() {
        engine.applyStroke(
            points = listOf(BrushPoint(64f, 64f), BrushPoint(80f, 64f)),
            mode = BrushMode.ERASE,
            brushSizePx = 24f
        )

        val afterErase = engine.currentBitmap().getPixel(64, 64)
        assertThat(Color.alpha(afterErase)).isEqualTo(0)
        assertThat(Color.alpha(engine.currentBitmap().getPixel(10, 10))).isEqualTo(255)

        engine.applyStroke(
            points = listOf(BrushPoint(64f, 64f)),
            mode = BrushMode.RESTORE,
            brushSizePx = 24f
        )

        val afterRestore = engine.currentBitmap().getPixel(64, 64)
        assertThat(Color.alpha(afterRestore)).isEqualTo(255)
        assertThat(Color.red(afterRestore)).isEqualTo(200)
        assertThat(Color.green(afterRestore)).isEqualTo(80)
        assertThat(Color.blue(afterRestore)).isEqualTo(40)
    }

    @Test
    fun clampsBrushSizeStrictlyBetween12And80() {
        assertThat(MaskBrushEngine.clampBrushSize(4f)).isEqualTo(12f)
        assertThat(MaskBrushEngine.clampBrushSize(200f)).isEqualTo(80f)
        assertThat(MaskBrushEngine.clampBrushSize(36f)).isEqualTo(36f)

        val lowApplied = engine.applyStroke(
            points = listOf(BrushPoint(32f, 32f)),
            mode = BrushMode.ERASE,
            brushSizePx = 4f
        )
        assertThat(lowApplied).isEqualTo(12f)
        assertThat(engine.lastClampedBrushSizePx).isEqualTo(12f)

        val highApplied = engine.applyStroke(
            points = listOf(BrushPoint(96f, 96f)),
            mode = BrushMode.ERASE,
            brushSizePx = 200f
        )
        assertThat(highApplied).isEqualTo(80f)
        assertThat(engine.lastClampedBrushSizePx).isEqualTo(80f)
    }

    @Test
    fun capsUndoStackAt15StepsAndClearsRedoOnNewStroke() {
        for (step in 1..18) {
            val x = (step * 6).toFloat()
            engine.applyStroke(
                points = listOf(BrushPoint(x, 64f)),
                mode = BrushMode.ERASE,
                brushSizePx = 12f
            )
        }

        assertThat(engine.undoCount).isEqualTo(MaskBrushEngine.MAX_UNDO_STEPS)
        assertThat(engine.canUndo).isTrue()
        assertThat(engine.canRedo).isFalse()

        var actualUndos = 0
        while (engine.undo()) {
            actualUndos++
        }
        assertThat(actualUndos).isEqualTo(15)
        assertThat(engine.canUndo).isFalse()
        assertThat(engine.redoCount).isEqualTo(15)

        // Snapshots for strokes 1..3 were evicted when strokes 16..18 were pushed.
        assertThat(Color.alpha(engine.currentBitmap().getPixel(18, 64))).isEqualTo(0)
        assertThat(Color.alpha(engine.currentBitmap().getPixel(108, 64))).isEqualTo(255)

        assertThat(engine.redo()).isTrue()
        assertThat(engine.canRedo).isTrue()

        engine.applyStroke(
            points = listOf(BrushPoint(20f, 20f)),
            mode = BrushMode.ERASE,
            brushSizePx = 16f
        )
        assertThat(engine.canRedo).isFalse()
        assertThat(engine.redoCount).isEqualTo(0)
    }

    @Test
    fun emptyStrokeDoesNotPushUndoSnapshot() {
        val clamped = engine.applyStroke(emptyList(), BrushMode.ERASE, 4f)
        assertThat(clamped).isEqualTo(12f)
        assertThat(engine.canUndo).isFalse()
        assertThat(engine.undoCount).isEqualTo(0)
    }
}
