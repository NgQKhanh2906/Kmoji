package com.kmoji.keyboard.features.studio

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader

enum class BrushMode {
    ERASE,
    RESTORE
}

data class BrushPoint(
    val x: Float,
    val y: Float
)

class MaskBrushEngine(
    originalBitmap: Bitmap,
    initialMaskedBitmap: Bitmap = originalBitmap
) {
    private val original: Bitmap
    private val restoreShader: BitmapShader
    private var workingBitmap: Bitmap
    private val undoStack = ArrayDeque<Bitmap>()
    private val redoStack = ArrayDeque<Bitmap>()
    private var isDisposed = false

    var lastClampedBrushSizePx: Float = DEFAULT_BRUSH_SIZE_PX
        private set

    val canUndo: Boolean
        get() = !isDisposed && undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = !isDisposed && redoStack.isNotEmpty()

    val undoCount: Int
        get() = undoStack.size

    val redoCount: Int
        get() = redoStack.size

    init {
        require(
            originalBitmap.width == initialMaskedBitmap.width &&
                originalBitmap.height == initialMaskedBitmap.height
        ) {
            "Original and initial masked bitmaps must have identical dimensions."
        }
        original = copyArgbBitmap(originalBitmap, isMutable = false)
        workingBitmap = copyArgbBitmap(initialMaskedBitmap, isMutable = true)
        workingBitmap.setHasAlpha(true)
        restoreShader = BitmapShader(original, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }

    fun applyStroke(
        points: List<BrushPoint>,
        mode: BrushMode,
        brushSizePx: Float
    ): Float {
        check(!isDisposed) { "MaskBrushEngine has been disposed." }
        val clampedSize = clampBrushSize(brushSizePx)
        lastClampedBrushSizePx = clampedSize
        if (points.isEmpty()) {
            return clampedSize
        }

        val snapshot = copyArgbBitmap(workingBitmap, isMutable = true)
        snapshot.setHasAlpha(true)
        pushSnapshot(undoStack, snapshot)
        while (redoStack.isNotEmpty()) {
            val removed = redoStack.removeLast()
            if (!removed.isRecycled) removed.recycle()
        }

        drawStroke(points, mode, clampedSize)
        return clampedSize
    }

    fun undo(): Boolean {
        check(!isDisposed) { "MaskBrushEngine has been disposed." }
        if (undoStack.isEmpty()) {
            return false
        }
        pushSnapshot(redoStack, workingBitmap)
        workingBitmap = undoStack.removeLast()
        return true
    }

    fun redo(): Boolean {
        check(!isDisposed) { "MaskBrushEngine has been disposed." }
        if (redoStack.isEmpty()) {
            return false
        }
        pushSnapshot(undoStack, workingBitmap)
        workingBitmap = redoStack.removeLast()
        return true
    }

    fun currentBitmap(): Bitmap {
        check(!isDisposed) { "MaskBrushEngine has been disposed." }
        return workingBitmap
    }

    fun dispose() {
        if (isDisposed) {
            return
        }
        isDisposed = true
        while (undoStack.isNotEmpty()) {
            val removed = undoStack.removeLast()
            if (!removed.isRecycled) removed.recycle()
        }
        while (redoStack.isNotEmpty()) {
            val removed = redoStack.removeLast()
            if (!removed.isRecycled) removed.recycle()
        }
        if (!workingBitmap.isRecycled) workingBitmap.recycle()
        if (!original.isRecycled) original.recycle()
    }

    private fun drawStroke(points: List<BrushPoint>, mode: BrushMode, clampedSize: Float) {
        val canvas = Canvas(workingBitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            isDither = false
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = clampedSize
            when (mode) {
                BrushMode.ERASE -> {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                }
                BrushMode.RESTORE -> {
                    shader = restoreShader
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
                }
            }
        }
        if (points.size == 1) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(points[0].x, points[0].y, clampedSize / 2f, paint)
        } else {
            paint.style = Paint.Style.STROKE
            val path = Path().apply {
                moveTo(points[0].x, points[0].y)
                for (index in 1 until points.size) {
                    lineTo(points[index].x, points[index].y)
                }
            }
            canvas.drawPath(path, paint)
        }
    }

    private fun pushSnapshot(stack: ArrayDeque<Bitmap>, bitmap: Bitmap) {
        stack.addLast(bitmap)
        while (stack.size > MAX_UNDO_STEPS) {
            val evicted = stack.removeFirst()
            if (!evicted.isRecycled) evicted.recycle()
        }
    }

    private fun copyArgbBitmap(source: Bitmap, isMutable: Boolean): Bitmap {
        val copied = source.copy(Bitmap.Config.ARGB_8888, isMutable)
        if (copied != null) {
            return copied
        }
        val fallback = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        Canvas(fallback).drawBitmap(source, 0f, 0f, null)
        return fallback
    }

    companion object {
        const val MIN_BRUSH_SIZE_PX = 12f
        const val MAX_BRUSH_SIZE_PX = 80f
        const val DEFAULT_BRUSH_SIZE_PX = 24f
        const val MAX_UNDO_STEPS = 15

        fun clampBrushSize(rawSizePx: Float): Float {
            return rawSizePx.coerceIn(MIN_BRUSH_SIZE_PX, MAX_BRUSH_SIZE_PX)
        }
    }
}
