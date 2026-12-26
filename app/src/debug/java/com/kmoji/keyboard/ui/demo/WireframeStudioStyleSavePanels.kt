package com.kmoji.keyboard.ui.demo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.theme.KmojiStickerBorderColors
import com.kmoji.keyboard.ui.theme.KmojiStudioFontOption
import com.kmoji.keyboard.ui.theme.KmojiStudioFonts
import com.kmoji.keyboard.ui.theme.KmojiTheme
import kotlin.math.roundToInt

@Composable
internal fun StudioOutlineControlsCard(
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_kmoji_border), null, Modifier.size(20.dp), colors.imeAccent)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Bo viền Sticker: ${state.outlineWidthPx}px (${state.activeBorderColor.name})",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.appTextPrimary,
                    modifier = Modifier.testTag("studio_outline_readout")
                )
            }
            Slider(
                value = state.outlineWidthPx.toFloat(),
                onValueChange = { raw ->
                    actions.onOutlineWidthChange(
                        raw.roundToInt().coerceIn(MIN_OUTLINE_WIDTH_PX, MAX_OUTLINE_WIDTH_PX)
                    )
                },
                valueRange = MIN_OUTLINE_WIDTH_PX.toFloat()..MAX_OUTLINE_WIDTH_PX.toFloat(),
                steps = MAX_OUTLINE_WIDTH_PX - 1,
                modifier = Modifier.testTag("studio_outline_slider")
            )
            StudioBorderColorSwatchRow(state.borderColorIndex, actions.onSelectBorderColor)
        }
    }
}

@Composable
private fun StudioBorderColorSwatchRow(
    selectedIndex: Int,
    onSelectColor: (Int) -> Unit
) {
    val colors = KmojiTheme.colors
    LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("studio_border_swatches"),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        itemsIndexed(KmojiStickerBorderColors) { index, option ->
            val isSelected = index == selectedIndex
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onSelectColor(index) }
                    .semantics { contentDescription = "Màu viền ${option.name}" }
                    .testTag("studio_border_color_$index"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) colors.imeAccent else colors.appOutline,
                            shape = CircleShape
                        )
                        .padding(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(option.color)
                            .border(1.dp, colors.appOutline, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
internal fun StudioTextOverlayCard(
    state: StudioPreviewState,
    actions: StudioControlActions
) {
    val colors = KmojiTheme.colors
    val activeLayer = state.activeTextLayer
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Chèn chữ Tiếng Việt (${state.textLayers.size}/$MAX_TEXT_LAYERS)",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.appTextPrimary
                )
                OutlinedButton(
                    onClick = actions.onAddTextLayer,
                    enabled = state.textLayers.size < MAX_TEXT_LAYERS,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("studio_add_text_layer"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(text = "Thêm lớp")
                }
            }
            StudioTextLayerChipsRow(state, actions)
            if (activeLayer != null) {
                OutlinedTextField(
                    value = activeLayer.text,
                    onValueChange = actions.onUpdateTextContent,
                    modifier = Modifier.fillMaxWidth().testTag("studio_text_input"),
                    label = { Text(text = "Nội dung chữ") },
                    singleLine = true
                )
                StudioFontSelectorRow(activeLayer.fontOption, actions.onSelectFont)
                StudioTextColorRow(
                    selectedColorIndex = activeLayer.colorIndex,
                    strokeEnabled = activeLayer.strokeEnabled,
                    onSelectColor = actions.onSelectTextColor,
                    onToggleStroke = actions.onToggleTextStroke
                )
            }
        }
    }
}

@Composable
private fun StudioTextLayerChipsRow(
    state: StudioPreviewState,
    actions: StudioControlActions
) {
    if (state.textLayers.isEmpty()) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(state.textLayers, key = { _, item -> item.id }) { index, layer ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = layer.id == state.activeTextLayer?.id,
                    onClick = { actions.onSelectTextLayer(layer.id) },
                    label = { Text(text = "Lớp ${index + 1}") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("studio_text_layer_chip_$index")
                )
                OutlinedButton(
                    onClick = { actions.onRemoveTextLayer(layer.id) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("studio_remove_text_layer_$index"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(text = "Xóa")
                }
            }
        }
    }
}

@Composable
private fun StudioFontSelectorRow(
    selectedFont: KmojiStudioFontOption,
    onSelectFont: (KmojiStudioFontOption) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("studio_font_selector"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(KmojiStudioFonts.options, key = { it.id }) { fontOption ->
            FilterChip(
                selected = fontOption == selectedFont,
                onClick = { onSelectFont(fontOption) },
                label = { Text(text = studioFontDisplayName(fontOption), fontFamily = fontOption.fontFamily) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("studio_font_${fontOption.id}")
            )
        }
    }
}

@Composable
private fun StudioTextColorRow(
    selectedColorIndex: Int,
    strokeEnabled: Boolean,
    onSelectColor: (Int) -> Unit,
    onToggleStroke: (Boolean) -> Unit
) {
    val colors = KmojiTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            KmojiStickerBorderColors.take(5).forEachIndexed { index, option ->
                val isSelected = index == selectedColorIndex
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onSelectColor(index) }
                        .semantics { contentDescription = "Màu chữ ${option.name}" }
                        .testTag("studio_text_color_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(option.color)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) colors.imeAccent else colors.appOutline,
                                shape = CircleShape
                            )
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Viền chữ tương phản (Stroke)",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.appTextPrimary
            )
            Switch(
                checked = strokeEnabled,
                onCheckedChange = onToggleStroke,
                modifier = Modifier.testTag("studio_text_stroke_switch")
            )
        }
    }
}

@Composable
internal fun StudioPackSelectorCard(
    state: StudioPreviewState,
    actions: StudioControlActions
) {
    val colors = KmojiTheme.colors
    var newPackName by remember { mutableStateOf("") }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Bộ sticker cá nhân đích",
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.customPacks, key = { it }) { packName ->
                    FilterChip(
                        selected = packName == state.selectedPackName,
                        onClick = { actions.onSelectPack(packName) },
                        label = { Text(text = packName) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            StudioQuickCreatePackRow(
                value = newPackName,
                onValueChange = { newPackName = it },
                onCreate = {
                    val cleaned = newPackName.trim()
                    if (cleaned.isNotEmpty()) {
                        actions.onCreatePack(cleaned)
                        newPackName = ""
                    }
                }
            )
        }
    }
}

@Composable
private fun StudioQuickCreatePackRow(
    value: String,
    onValueChange: (String) -> Unit,
    onCreate: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).testTag("studio_new_pack_input"),
            label = { Text(text = "Tạo bộ nhanh") },
            singleLine = true
        )
        OutlinedButton(
            onClick = onCreate,
            modifier = Modifier.heightIn(min = 48.dp).testTag("studio_quick_create_pack"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(text = "Tạo bộ")
        }
    }
}

@Composable
internal fun StudioSaveActionCard(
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
            OutlinedTextField(
                value = state.tagsText,
                onValueChange = actions.onTagsChange,
                modifier = Modifier.fillMaxWidth().testTag("studio_tags_input"),
                label = { Text(text = "Từ khóa gợi ý (tags)") },
                singleLine = true
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = colors.appSurfaceVariant
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Thông số xuất chuẩn",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.appTextPrimary
                    )
                    Text(
                        text = "Static WebP 512x512, <= 150 KB",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.appTextPrimary
                    )
                    Text(
                        text = "Đồng bộ Room WAL + FTS4 lên bàn phím trong dưới 1 giây.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.appTextSecondary
                    )
                }
            }
            Button(
                onClick = actions.onSaveSticker,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("studio_save_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(colors.imeAccent, colors.imeKeyActionOn)
            ) {
                Text(text = "Lưu Sticker")
            }
        }
    }
}

@Composable
internal fun StudioSavedConfirmationBanner(packName: String) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("studio_saved_banner"),
        shape = RoundedCornerShape(12.dp),
        color = colors.statusSuccessBg,
        border = BorderStroke(1.dp, colors.statusSuccess)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_kmoji_check_circle), null, Modifier.size(20.dp), colors.statusSuccess)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Đã lưu Sticker vào bộ \"$packName\" - Sẵn sàng trên bàn phím.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.statusSuccess
            )
        }
    }
}
