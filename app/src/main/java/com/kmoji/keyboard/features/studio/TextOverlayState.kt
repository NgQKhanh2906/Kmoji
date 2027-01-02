package com.kmoji.keyboard.features.studio

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface

enum class StudioFont(val displayName: String, val fontResourceName: String) {
    BE_VIETNAM_PRO_BOLD("Be Vietnam Pro Bold", "be_vietnam_pro_bold"),
    BALOO_2_EXTRABOLD("Baloo 2 ExtraBold", "baloo2_extrabold"),
    BANGERS_REGULAR("Bangers", "bangers_regular"),
    JETBRAINS_MONO_BOLD("JetBrains Mono Bold", "jetbrains_mono_bold")
}

data class TextOverlayLayer(
    val id: String,
    val text: String,
    val font: StudioFont = StudioFont.BE_VIETNAM_PRO_BOLD,
    val colorArgb: Int = TextOverlayState.DEFAULT_TEXT_COLOR_ARGB,
    val strokeEnabled: Boolean = true,
    val strokeColorArgb: Int = TextOverlayState.DEFAULT_STROKE_COLOR_ARGB,
    val strokeWidthPx: Float = TextOverlayState.DEFAULT_STROKE_WIDTH_PX,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val textSizePx: Float = TextOverlayState.DEFAULT_TEXT_SIZE_PX
)

data class TextOverlayState(
    val layers: List<TextOverlayLayer> = emptyList()
) {
    companion object {
        const val MAX_LAYERS = 3
        const val MIN_SCALE = 0.25f
        const val MAX_SCALE = 4.0f
        const val MIN_STROKE_WIDTH_PX = 0f
        const val MAX_STROKE_WIDTH_PX = 24f
        const val DEFAULT_TEXT_SIZE_PX = 56f
        const val DEFAULT_STROKE_WIDTH_PX = 6f
        val DEFAULT_TEXT_COLOR_ARGB: Int = 0xFFFFFFFF.toInt()
        val DEFAULT_STROKE_COLOR_ARGB: Int = 0xFF111111.toInt()
    }

    fun addLayer(layer: TextOverlayLayer): Result<TextOverlayState> {
        if (layers.size >= MAX_LAYERS) {
            return Result.failure(
                IllegalStateException("Cannot add more than $MAX_LAYERS text overlay layers")
            )
        }
        return Result.success(copy(layers = layers + normalizeLayer(layer)))
    }

    fun removeLayer(layerId: String): TextOverlayState {
        return copy(layers = layers.filterNot { it.id == layerId })
    }

    fun updateLayer(layerId: String, transform: (TextOverlayLayer) -> TextOverlayLayer): TextOverlayState {
        val updated = layers.map { layer ->
            if (layer.id == layerId) normalizeLayer(transform(layer)) else layer
        }
        return copy(layers = updated)
    }

    fun updateTransform(
        layerId: String,
        offsetX: Float,
        offsetY: Float,
        scale: Float,
        rotationDegrees: Float
    ): TextOverlayState {
        return updateLayer(layerId) { layer ->
            layer.copy(
                offsetX = offsetX,
                offsetY = offsetY,
                scale = scale,
                rotationDegrees = rotationDegrees
            )
        }
    }

    fun drawOnCanvas(
        canvas: Canvas,
        typefaceProvider: (StudioFont) -> Typeface = { Typeface.DEFAULT_BOLD }
    ) {
        layers.forEach { layer ->
            if (layer.text.isNotBlank()) {
                drawLayerOnCanvas(canvas, layer, typefaceProvider(layer.font))
            }
        }
    }

    private fun drawLayerOnCanvas(canvas: Canvas, layer: TextOverlayLayer, typeface: Typeface) {
        val lines = layer.text.split("\n")
        val fillPaint = buildFillPaint(layer, typeface)
        val fontMetrics = fillPaint.fontMetrics
        val lineHeight = fontMetrics.descent - fontMetrics.ascent
        val totalHeight = lineHeight * lines.size
        val firstBaseline = -totalHeight / 2f - fontMetrics.ascent

        val saveCount = canvas.save()
        try {
            canvas.translate(canvas.width / 2f + layer.offsetX, canvas.height / 2f + layer.offsetY)
            canvas.rotate(layer.rotationDegrees)
            canvas.scale(layer.scale, layer.scale)

            val strokePaint = if (layer.strokeEnabled && layer.strokeWidthPx > 0f) {
                buildStrokePaint(fillPaint, layer)
            } else {
                null
            }

            lines.forEachIndexed { index, line ->
                val y = firstBaseline + index * lineHeight
                if (strokePaint != null) {
                    canvas.drawText(line, 0f, y, strokePaint)
                }
                canvas.drawText(line, 0f, y, fillPaint)
            }
        } finally {
            canvas.restoreToCount(saveCount)
        }
    }

    private fun buildFillPaint(layer: TextOverlayLayer, typeface: Typeface): Paint {
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
            textSize = layer.textSizePx
            color = layer.colorArgb
            style = Paint.Style.FILL
        }
    }

    private fun buildStrokePaint(fillPaint: Paint, layer: TextOverlayLayer): Paint {
        return Paint(fillPaint).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            strokeWidth = layer.strokeWidthPx
            color = layer.strokeColorArgb
        }
    }

    private fun normalizeLayer(layer: TextOverlayLayer): TextOverlayLayer {
        return layer.copy(
            scale = layer.scale.coerceIn(MIN_SCALE, MAX_SCALE),
            strokeWidthPx = layer.strokeWidthPx.coerceIn(MIN_STROKE_WIDTH_PX, MAX_STROKE_WIDTH_PX)
        )
    }
}
