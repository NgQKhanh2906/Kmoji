package com.kmoji.keyboard.ui.demo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.components.StickerAsyncImage
import com.kmoji.keyboard.ui.theme.KmojiImeTextStyles
import com.kmoji.keyboard.ui.theme.KmojiTheme

private const val IME_STICKER_GRID_COLUMNS = 4

@Composable
internal fun ImeDrawerContainer(
    state: ImePreviewState,
    callbacks: ImePreviewCallbacks,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.imeBackground)
            .padding(horizontal = state.horizontalMarginDp.dp)
            .testTag("ime_drawer_container")
    ) {
        HorizontalDivider(thickness = 1.dp, color = colors.imeToolbarDivider)
        Column(modifier = Modifier.fillMaxWidth().height(state.drawerHeightDp.dp)) {
            if (state.showFallbackBanner) {
                ImeFallbackBannerBar(onQuickSend = callbacks.onQuickSendFallback)
            } else {
                ImeTopToolbar(state.searchQuery, callbacks.onSearchQueryChange, callbacks.onBackToGboard)
            }
            HorizontalDivider(thickness = 1.dp, color = colors.imeToolbarDivider)
            ImeTabSwitcherBar(state.activeTab, callbacks.onSelectTab)
            HorizontalDivider(thickness = 1.dp, color = colors.imeToolbarDivider)
            ImeDrawerTabBody(state = state, callbacks = callbacks, modifier = Modifier.weight(1f))
        }
        ImeNavInsetPreviewBar(mode = state.navInsetMode)
    }
}

@Composable
private fun ImeDrawerTabBody(
    state: ImePreviewState,
    callbacks: ImePreviewCallbacks,
    modifier: Modifier = Modifier
) {
    when (state.activeTab) {
        ImeDrawerTab.STICKER -> ImeStickerTabContent(state, callbacks, modifier)
        ImeDrawerTab.KAOMOJI -> ImeKaomojiPanel(
            selectedGroupIndex = state.selectedKaomojiGroupIndex,
            onSelectGroup = callbacks.onSelectKaomojiGroup,
            onInsertKaomoji = callbacks.onInsertKaomoji,
            modifier = modifier
        )
        ImeDrawerTab.CLIPBOARD -> ImeClipboardPanel(state.clipboardEntries, callbacks, modifier)
        ImeDrawerTab.QUICK_PHRASES -> ImeQuickPhrasesPanel(callbacks.onInsertQuickPhrase, modifier)
    }
}

@Composable
private fun ImeTopToolbar(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onBackToGboard: () -> Unit
) {
    val colors = KmojiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(colors.imeToolbarSurface)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("ime_top_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onBackToGboard)
                .testTag("ime_back_to_gboard_button"),
            shape = RoundedCornerShape(10.dp),
            color = colors.imeKeyFunctional
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_kmoji_abc),
                    contentDescription = "Quay lại Gboard",
                    tint = colors.imeTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Quay lại Gboard", style = KmojiImeTextStyles.ToolbarSuggestion, color = colors.imeTextPrimary)
            }
        }
        ImeCompactSearchField(searchQuery, onSearchChange, Modifier.weight(1f))
    }
}

@Composable
private fun ImeCompactSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = modifier.heightIn(min = 40.dp),
        shape = RoundedCornerShape(10.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.imeToolbarDivider)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_kmoji_search),
                contentDescription = "Tìm sticker",
                tint = colors.imeTextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Tìm sticker...",
                        style = KmojiImeTextStyles.ToolbarSuggestion,
                        color = colors.imeTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = KmojiImeTextStyles.ToolbarSuggestion.copy(color = colors.imeTextPrimary),
                    cursorBrush = SolidColor(colors.imeAccent),
                    modifier = Modifier.fillMaxWidth().testTag("ime_search_field")
                )
            }
            if (query.isNotEmpty()) {
                ImeSearchClearButton(onClick = { onQueryChange("") })
            }
        }
    }
}

@Composable
private fun ImeSearchClearButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag("ime_search_clear"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_kmoji_close),
            contentDescription = "Xóa tìm kiếm",
            tint = KmojiTheme.colors.imeTextSecondary,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun ImeFallbackBannerBar(onQuickSend: () -> Unit) {
    val colors = KmojiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(colors.statusWarningBg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag("ime_fallback_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "App này chưa nhận chèn trực tiếp — Đã sao chép để dán",
            style = KmojiImeTextStyles.ToolbarSuggestion,
            color = colors.statusWarning,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Surface(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onQuickSend)
                .testTag("ime_quick_send_button"),
            shape = RoundedCornerShape(20.dp),
            color = colors.imeAccent
        ) {
            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                Text("Gửi nhanh", style = MaterialTheme.typography.labelMedium, color = colors.imeKeyActionOn)
            }
        }
    }
}

@Composable
private fun ImeTabSwitcherBar(
    activeTab: ImeDrawerTab,
    onSelectTab: (ImeDrawerTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(KmojiTheme.colors.imeToolbarSurface)
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag("ime_tab_bar"),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ImeDrawerTab.entries.forEach { tab ->
            ImeDrawerTabChip(
                tab = tab,
                selected = tab == activeTab,
                onClick = { onSelectTab(tab) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ImeDrawerTabChip(
    tab: ImeDrawerTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    val iconRes = when (tab) {
        ImeDrawerTab.STICKER -> R.drawable.ic_kmoji_sticker
        ImeDrawerTab.KAOMOJI -> R.drawable.ic_kmoji_kaomoji
        ImeDrawerTab.CLIPBOARD -> R.drawable.ic_kmoji_clipboard
        ImeDrawerTab.QUICK_PHRASES -> R.drawable.ic_kmoji_quick_phrase
    }
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("ime_tab_${tab.name.lowercase()}"),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colors.imeAccentContainer else colors.imeToolbarSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = if (selected) colors.imeAccent else colors.imeTextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = imeDrawerTabLabel(tab),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.imeAccent else colors.imeTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ImeStickerTabContent(
    state: ImePreviewState,
    callbacks: ImePreviewCallbacks,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    val stickers = resolveVisibleImeStickers(state)
    Column(modifier = modifier.fillMaxWidth()) {
        if (stickers.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                val emptyText = if (state.searchQuery.isNotBlank()) {
                    "Không tìm thấy sticker cho \"${state.searchQuery}\""
                } else {
                    "Chưa có sticker trong mục này"
                }
                Text(text = emptyText, style = MaterialTheme.typography.bodySmall, color = colors.imeTextSecondary)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(IME_STICKER_GRID_COLUMNS),
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("ime_sticker_grid"),
                contentPadding = PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(stickers, key = { it.id }) { sticker ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.appSurfaceVariant)
                            .clickable { callbacks.onSendSticker(sticker) }
                            .padding(6.dp)
                            .testTag("ime_sticker_tile_${sticker.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        StickerAsyncImage(sticker.assetUri, sticker.label, Modifier.fillMaxSize())
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.imeToolbarDivider)
        ImeBottomPackBar(state.selectedPackId, callbacks.onSelectPack, callbacks.onOpenStudio)
    }
}
