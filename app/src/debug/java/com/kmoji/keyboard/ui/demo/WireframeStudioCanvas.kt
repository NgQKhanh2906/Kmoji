package com.kmoji.keyboard.ui.demo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kmoji.keyboard.ui.components.StickerAsyncImage
import com.kmoji.keyboard.ui.theme.KmojiStickerBorderColors
import com.kmoji.keyboard.ui.theme.KmojiTheme

private const val CHECKER_TILE_DP = 14f
private const val CANVAS_DECODE_PX = 320

@Composable
internal fun StudioInteractiveCanvas(
    state: StudioPreviewState,
    step: StudioStep,
    onApplyStroke: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    val isBrushStep = step == StudioStep.BRUSH_MASK
    val boxModifier = modifier
        .fillMaxWidth()
        .height(228.dp)
        .clip(RoundedCornerShape(18.dp))
        .border(1.dp, colors.appOutline, RoundedCornerShape(18.dp))
        .testTag("studio_canvas")
    val surfaceModifier = Modifier
        .fillMaxSize()
        .then(if (isBrushStep) Modifier.clickable(onClick = onApplyStroke) else Modifier)

    Box(modifier = boxModifier) {
        Box(modifier = surfaceModifier) {
            CheckerboardBackground(colors.appSurface, colors.appSurfaceVariant, Modifier.fillMaxSize())
            StudioStickerLayer(state, step, Modifier.align(Alignment.Center))
            if (step == StudioStep.SEGMENT && state.manualCutEnabled) {
                StudioManualCropFrame(colors.imeAccent, Modifier.fillMaxSize())
            }
            if (isBrushStep) {
                StudioBrushStrokesOverlay(state.undoStack, Modifier.fillMaxSize())
            }
        }
        if (isBrushStep && state.magnifierEnabled) {
            StudioMagnifierBadge(state, Modifier.align(Alignment.TopEnd).padding(10.dp))
        }
        if (step == StudioStep.OUTLINE_AND_TEXT || step == StudioStep.SAVE_SHEET) {
            StudioTextOverlayPreview(
                layers = state.textLayers,
                activeLayerId = state.activeTextLayerId,
                modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp)
            )
        }
        StudioCanvasStatusPill(state, step, Modifier.align(Alignment.TopStart).padding(10.dp))
    }
}

@Composable
private fun CheckerboardBackground(
    lightCell: Color,
    darkCell: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val tilePx = CHECKER_TILE_DP.dp.toPx().coerceAtLeast(8f)
        val cols = (size.width / tilePx).toInt() + 1
        val rows = (size.height / tilePx).toInt() + 1
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val color = if ((row + col) % 2 == 0) lightCell else darkCell
                drawRect(color, Offset(col * tilePx, row * tilePx), Size(tilePx, tilePx))
            }
        }
    }
}

@Composable
private fun StudioStickerLayer(
    state: StudioPreviewState,
    step: StudioStep,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    val showOutline = step == StudioStep.OUTLINE_AND_TEXT || step == StudioStep.SAVE_SHEET
    val showBackdrop = step == StudioStep.SEGMENT && !state.aiSegmented
    val borderColor = state.activeBorderColor.color
    val outlineDp = if (showOutline) (state.outlineWidthPx * 0.5f).dp else 0.dp

    Box(
        modifier = modifier
            .size(160.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (showBackdrop) colors.imeAccentContainer else Color.Transparent),
        contentAlignment = Alignment.Center
    ) {
        if (showOutline && state.outlineWidthPx > 0) {
            Canvas(modifier = Modifier.fillMaxSize().testTag("studio_outline_ring")) {
                val strokePx = outlineDp.toPx()
                val inset = strokePx / 2f + 6.dp.toPx()
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                    cornerRadius = CornerRadius(26.dp.toPx(), 26.dp.toPx()),
                    style = Stroke(width = strokePx)
                )
            }
        }
        StickerAsyncImage(
            model = state.selectedSticker.assetUri,
            contentDescription = state.selectedSticker.label,
            decodeSizePx = CANVAS_DECODE_PX,
            modifier = Modifier.size(128.dp).padding(6.dp)
        )
    }
}

@Composable
private fun StudioBrushStrokesOverlay(
    strokes: List<StudioBrushStroke>,
    modifier: Modifier = Modifier
) {
    val accent = KmojiTheme.colors.imeAccent
    val eraseColor = KmojiTheme.colors.statusError
    Canvas(modifier = modifier) {
        strokes.takeLast(6).forEachIndexed { index, stroke ->
            val center = Offset(
                x = size.width * (0.25f + (index % 3) * 0.22f),
                y = size.height * (0.34f + (index / 3) * 0.28f)
            )
            val radius = (stroke.sizePx * 0.32f).dp.toPx()
            val ringColor = if (stroke.mode == StudioBrushMode.ERASE) eraseColor else accent
            drawCircle(color = ringColor.copy(alpha = 0.22f), radius = radius, center = center)
            drawCircle(color = ringColor, radius = radius, center = center, style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
private fun StudioMagnifierBadge(
    state: StudioPreviewState,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Column(
        modifier = modifier.testTag("studio_magnifier_overlay"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(colors.appSurface)
                .border(2.5.dp, colors.imeAccent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            StickerAsyncImage(
                model = state.selectedSticker.assetUri,
                contentDescription = "Kính lúp phóng đại",
                decodeSizePx = CANVAS_DECODE_PX,
                modifier = Modifier.size(56.dp)
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = (state.brushSizePx * 0.22f).dp.toPx().coerceIn(5f, 22f)
                drawCircle(color = colors.imeAccent, radius = radius, style = Stroke(1.5.dp.toPx()))
            }
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = colors.appSurface,
            border = BorderStroke(1.dp, colors.appOutline)
        ) {
            Text(
                text = "Kính lúp ${state.brushSizePx}px",
                style = MaterialTheme.typography.labelSmall,
                color = colors.appTextPrimary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun StudioTextOverlayPreview(
    layers: List<StudioTextLayer>,
    activeLayerId: Int,
    modifier: Modifier = Modifier
) {
    if (layers.isEmpty()) return
    val colors = KmojiTheme.colors
    Column(
        modifier = modifier.testTag("studio_text_overlay_preview"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        layers.forEach { layer ->
            val textColor = KmojiStickerBorderColors
                .getOrElse(layer.colorIndex) { KmojiStickerBorderColors.first() }.color
            val strokeColor = if (textColor == Color(0xFF111317)) Color.White else Color(0xFF111317)
            val shadow = if (layer.strokeEnabled) Shadow(strokeColor, Offset(2f, 2f), 3f) else null
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (layer.strokeEnabled) strokeColor.copy(alpha = 0.78f) else Color.Transparent,
                border = if (layer.id == activeLayerId) BorderStroke(1.dp, colors.imeAccent) else null
            ) {
                Text(
                    text = layer.text.ifBlank { "Nhập chữ..." },
                    style = TextStyle(
                        fontFamily = layer.fontOption.fontFamily,
                        fontSize = 18.sp,
                        lineHeight = 22.sp,
                        color = textColor,
                        shadow = shadow
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun StudioManualCropFrame(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.testTag("studio_manual_crop_frame")) {
        val inset = 22.dp.toPx()
        drawRoundRect(
            color = accentColor,
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2f, size.height - inset * 2f),
            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
            style = Stroke(
                width = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )
        )
    }
}

@Composable
private fun StudioCanvasStatusPill(
    state: StudioPreviewState,
    step: StudioStep,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    val label = when (step) {
        StudioStep.SEGMENT -> if (state.aiSegmented) "Tách nền AI: Đã bật" else "Ảnh gốc: Chưa tách"
        StudioStep.BRUSH_MASK -> "Nét cọ: ${state.undoStack.size}/$MAX_UNDO_HISTORY"
        StudioStep.OUTLINE_AND_TEXT -> "Viền ${state.outlineWidthPx}px - ${state.activeBorderColor.name}"
        else -> state.selectedSticker.label
    }
    Surface(
        modifier = modifier.testTag("studio_canvas_status_pill"),
        shape = RoundedCornerShape(10.dp),
        color = colors.appSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.appTextPrimary)
        }
    }
}
