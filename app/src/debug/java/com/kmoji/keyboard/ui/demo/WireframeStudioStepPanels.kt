package com.kmoji.keyboard.ui.demo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.components.StickerAsyncImage
import com.kmoji.keyboard.ui.theme.KmojiTheme
import kotlin.math.roundToInt

private const val SAMPLE_GRID_COLUMNS = 4
private const val DISABLED_HISTORY_ALPHA = 0.38f

@Composable
internal fun StudioImportActionsCard(
    importNotice: String?,
    onPickFromGallery: () -> Unit,
    onCaptureCamera: () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Nguồn ảnh đầu vào",
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary
            )
            Text(
                text = "Ảnh được thu nhỏ tối đa 1024px và tự xoay EXIF trước khi tách nền.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.appTextSecondary
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPickFromGallery,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("studio_pick_gallery"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(text = "Chọn từ thư viện")
                }
                OutlinedButton(
                    onClick = onCaptureCamera,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("studio_capture_camera"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(text = "Chụp ảnh")
                }
            }
            if (importNotice != null) {
                Text(
                    text = importNotice,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.statusSuccess,
                    modifier = Modifier.testTag("studio_import_notice")
                )
            }
        }
    }
}

@Composable
internal fun StudioSampleStickerGridCard(
    stickers: List<DemoStickerItem>,
    selectedId: String,
    onSelect: (DemoStickerItem) -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Hoặc chọn ảnh mẫu có sẵn (${stickers.size})",
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary
            )
            stickers.chunked(SAMPLE_GRID_COLUMNS).forEach { rowItems ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (col in 0 until SAMPLE_GRID_COLUMNS) {
                        val item = rowItems.getOrNull(col)
                        if (item != null) {
                            StudioSampleStickerTile(
                                sticker = item,
                                isSelected = item.id == selectedId,
                                onClick = { onSelect(item) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSampleStickerTile(
    sticker: DemoStickerItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("studio_sample_${sticker.id}"),
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) colors.imeAccentContainer else colors.appSurfaceVariant,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.imeAccent else colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            StickerAsyncImage(
                model = sticker.assetUri,
                contentDescription = sticker.label,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = sticker.label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.appTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun StudioSegmentPanel(
    state: StudioPreviewState,
    actions: StudioControlActions
) {
    val colors = KmojiTheme.colors
    val subtitle = if (state.aiSegmented) {
        "Đang xem kết quả sau tách nền trong suốt"
    } else {
        "Đang xem ảnh gốc trước tách nền"
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Tách nền AI ngoại tuyến",
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Tách nền AI (ML Kit)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.appTextPrimary
                    )
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.appTextSecondary)
                }
                Switch(
                    checked = state.aiSegmented,
                    onCheckedChange = actions.onToggleAiSegment,
                    modifier = Modifier.testTag("studio_ai_segment_switch")
                )
            }
            OutlinedButton(
                onClick = actions.onToggleManualCut,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("studio_manual_cut_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (state.manualCutEnabled) colors.imeAccent else colors.appOutline)
            ) {
                Icon(painterResource(R.drawable.ic_kmoji_crop), null, Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (state.manualCutEnabled) "Đang bật Cắt thủ công" else "Cắt thủ công")
            }
        }
    }
}

@Composable
internal fun StudioBrushMaskPanel(
    state: StudioPreviewState,
    actions: StudioControlActions
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioBrushModeRow(state.brushMode, actions.onSelectBrushMode)
            StudioUndoRedoRow(state, actions)
            StudioBrushSizeSlider(state.brushSizePx, actions.onBrushSizeChange)
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Kính lúp xem trước (Magnifier)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.appTextPrimary
                )
                Switch(
                    checked = state.magnifierEnabled,
                    onCheckedChange = actions.onToggleMagnifier,
                    modifier = Modifier.testTag("studio_magnifier_toggle")
                )
            }
        }
    }
}

@Composable
private fun StudioBrushModeRow(
    mode: StudioBrushMode,
    onModeChange: (StudioBrushMode) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = mode == StudioBrushMode.ERASE,
            onClick = { onModeChange(StudioBrushMode.ERASE) },
            label = { Text(text = "Tẩy") },
            leadingIcon = { Icon(painterResource(R.drawable.ic_kmoji_brush_erase), null, Modifier.size(18.dp)) },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("studio_brush_erase")
        )
        FilterChip(
            selected = mode == StudioBrushMode.RESTORE,
            onClick = { onModeChange(StudioBrushMode.RESTORE) },
            label = { Text(text = "Khôi phục") },
            leadingIcon = { Icon(painterResource(R.drawable.ic_kmoji_brush_restore), null, Modifier.size(18.dp)) },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("studio_brush_restore")
        )
    }
}

@Composable
private fun StudioUndoRedoRow(
    state: StudioPreviewState,
    actions: StudioControlActions
) {
    val colors = KmojiTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = actions.onApplyStroke,
            modifier = Modifier.weight(1.2f).heightIn(min = 48.dp).testTag("studio_apply_stroke_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(colors.imeAccent, colors.imeKeyActionOn)
        ) {
            Text(text = "Vẽ nét cọ")
        }
        OutlinedButton(
            onClick = actions.onUndo,
            enabled = state.canUndo,
            modifier = Modifier
                .weight(0.9f)
                .heightIn(min = 48.dp)
                .alpha(if (state.canUndo) 1f else DISABLED_HISTORY_ALPHA)
                .testTag("studio_undo_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(painterResource(R.drawable.ic_kmoji_undo), "Undo", Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = "Undo")
        }
        OutlinedButton(
            onClick = actions.onRedo,
            enabled = state.canRedo,
            modifier = Modifier
                .weight(0.9f)
                .heightIn(min = 48.dp)
                .alpha(if (state.canRedo) 1f else DISABLED_HISTORY_ALPHA)
                .testTag("studio_redo_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(painterResource(R.drawable.ic_kmoji_redo), "Redo", Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = "Redo")
        }
    }
}

@Composable
private fun StudioBrushSizeSlider(
    brushSizePx: Int,
    onBrushSizeChange: (Int) -> Unit
) {
    Column {
        Text(
            text = "Cỡ cọ: ${brushSizePx}px ($MIN_BRUSH_SIZE_PX-${MAX_BRUSH_SIZE_PX}px)",
            style = MaterialTheme.typography.bodyMedium,
            color = KmojiTheme.colors.appTextPrimary
        )
        Slider(
            value = brushSizePx.toFloat(),
            onValueChange = { raw ->
                onBrushSizeChange(raw.roundToInt().coerceIn(MIN_BRUSH_SIZE_PX, MAX_BRUSH_SIZE_PX))
            },
            valueRange = MIN_BRUSH_SIZE_PX.toFloat()..MAX_BRUSH_SIZE_PX.toFloat(),
            modifier = Modifier.testTag("studio_brush_size_slider")
        )
    }
}
