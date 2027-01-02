package com.kmoji.keyboard.ui.demo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.ui.components.StickerAsyncImage
import com.kmoji.keyboard.ui.theme.KmojiTheme
import kotlin.math.roundToInt

@Composable
internal fun ImeMockChatCard(
    messages: List<DemoChatMessage>,
    statusNote: String?,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ime_mock_chat_card"),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Khung chat mô phỏng (Telegram / Messenger / Zalo)",
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary
            )
            messages.takeLast(3).forEach { msg ->
                ImeMockChatBubble(message = msg)
            }
            if (statusNote != null) {
                Text(
                    text = statusNote,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.imeAccent,
                    modifier = Modifier.testTag("ime_status_note")
                )
            }
        }
    }
}

@Composable
private fun ImeMockChatBubble(message: DemoChatMessage) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.appSurfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (message.stickerUri != null) {
                StickerAsyncImage(
                    model = message.stickerUri,
                    contentDescription = message.text,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.appSurface)
                        .padding(3.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodySmall,
                color = colors.appTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ImeGeometrySlidersCard(
    state: ImePreviewState,
    callbacks: ImePreviewCallbacks,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ime_ergonomics_bar"),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Công thái học Redmi / HyperOS",
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary
            )
            ImeGeometrySliders(state = state, callbacks = callbacks)
        }
    }
}

@Composable
internal fun ImeFallbackAndInsetCard(
    state: ImePreviewState,
    callbacks: ImePreviewCallbacks,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ImeFallbackBannerToggleRow(
                enabled = state.showFallbackBanner,
                onToggle = callbacks.onToggleFallbackBanner
            )
            ImeNavInsetSelector(
                selectedMode = state.navInsetMode,
                onSelectMode = callbacks.onSelectNavInset
            )
        }
    }
}

@Composable
private fun ImeGeometrySliders(
    state: ImePreviewState,
    callbacks: ImePreviewCallbacks
) {
    val colors = KmojiTheme.colors
    Text(
        text = "Chiều cao ngăn IME: ${state.drawerHeightDp}dp " +
            "($MIN_IME_DRAWER_HEIGHT_DP-${MAX_IME_DRAWER_HEIGHT_DP}dp)",
        style = MaterialTheme.typography.labelMedium,
        color = colors.appTextPrimary,
        modifier = Modifier.testTag("ime_height_readout")
    )
    Slider(
        value = state.drawerHeightDp.toFloat(),
        onValueChange = { raw ->
            callbacks.onHeightChange(
                raw.roundToInt().coerceIn(MIN_IME_DRAWER_HEIGHT_DP, MAX_IME_DRAWER_HEIGHT_DP)
            )
        },
        valueRange = MIN_IME_DRAWER_HEIGHT_DP.toFloat()..MAX_IME_DRAWER_HEIGHT_DP.toFloat(),
        steps = 7,
        modifier = Modifier.testTag("ime_height_slider")
    )
    Text(
        text = "Lề ngang HyperOS: ${state.horizontalMarginDp}dp " +
            "($MIN_HYPEROS_MARGIN_DP-${MAX_HYPEROS_MARGIN_DP}dp)",
        style = MaterialTheme.typography.labelMedium,
        color = colors.appTextPrimary,
        modifier = Modifier.testTag("ime_margin_readout")
    )
    Slider(
        value = state.horizontalMarginDp.toFloat(),
        onValueChange = { raw ->
            callbacks.onMarginChange(
                raw.roundToInt().coerceIn(MIN_HYPEROS_MARGIN_DP, MAX_HYPEROS_MARGIN_DP)
            )
        },
        valueRange = MIN_HYPEROS_MARGIN_DP.toFloat()..MAX_HYPEROS_MARGIN_DP.toFloat(),
        steps = 11,
        modifier = Modifier.testTag("ime_margin_slider")
    )
}

@Composable
private fun ImeFallbackBannerToggleRow(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val colors = KmojiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Xem trước FallbackBanner (Zalo / WhatsApp)",
            style = MaterialTheme.typography.bodySmall,
            color = colors.appTextPrimary,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            modifier = Modifier.testTag("ime_fallback_toggle")
        )
    }
}

@Composable
private fun ImeNavInsetSelector(
    selectedMode: HyperOsNavInsetMode,
    onSelectMode: (HyperOsNavInsetMode) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(HyperOsNavInsetMode.entries, key = { it.name }) { mode ->
            FilterChip(
                selected = mode == selectedMode,
                onClick = { onSelectMode(mode) },
                label = { Text(text = mode.label) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ime_inset_${mode.name.lowercase()}")
            )
        }
    }
}
