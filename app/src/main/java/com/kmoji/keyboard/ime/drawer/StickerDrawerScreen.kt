@file:Suppress("MatchingDeclarationName", "TooManyFunctions")

package com.kmoji.keyboard.ime.drawer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import com.kmoji.keyboard.ime.delivery.FallbackBannerView
import com.kmoji.keyboard.ui.components.StickerAsyncImage
import com.kmoji.keyboard.ui.theme.KmojiImeTextStyles
import com.kmoji.keyboard.ui.theme.KmojiTheme

private const val STICKER_GRID_COLUMNS = 4
private const val SOURCE_TYPE_CUSTOM = "CUSTOM"
private const val IME_TAB_ANIM_MS = 150
private const val IME_BANNER_ANIM_MS = 160
private const val IME_SLIDE_DIVISOR = 8

@Immutable
data class StickerDrawerCallbacks(
    val onBackToGboard: () -> Unit,
    val onOpenStudio: () -> Unit,
    val onSelectTab: (DrawerModeTab) -> Unit,
    val onSearchQueryChange: (String) -> Unit,
    val onSelectPack: (StickerPackSelection) -> Unit,
    val onStickerClick: (StickerEntity) -> Unit,
    val onQuickShare: () -> Unit,
    val onDismissFallbackBanner: () -> Unit,
    val onDismissError: () -> Unit = {}
)

/**
 * Full IME drawer hosting the top bar (Quay lại Gboard + FTS4 search + Studio trigger),
 * fallback banner slot, 4-tab switcher, 4-column sticker grid with bottom pack bar,
 * and clean utility panel slots for TASK-32.
 */
@Suppress("LongParameterList")
@Composable
fun StickerDrawerScreen(
    uiState: StickerDrawerUiState,
    callbacks: StickerDrawerCallbacks,
    modifier: Modifier = Modifier,
    stickerModelResolver: (String) -> Any? = { null },
    kaomojiContent: @Composable () -> Unit = { DrawerUtilityPlaceholder("Kaomoji") },
    clipboardContent: @Composable () -> Unit = { DrawerUtilityPlaceholder("Clipboard") },
    quickPhraseContent: @Composable () -> Unit = { DrawerUtilityPlaceholder("Mẫu câu nhanh") }
) {
    val colors = KmojiTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.imeBackground)
            .testTag("ime_sticker_drawer")
    ) {
        DrawerTopBar(
            searchQuery = uiState.searchQuery,
            onBackToGboard = callbacks.onBackToGboard,
            onSearchQueryChange = callbacks.onSearchQueryChange,
            onOpenStudio = callbacks.onOpenStudio
        )
        HorizontalDivider(thickness = 1.dp, color = colors.imeToolbarDivider)
        DrawerBannersSection(
            uiState = uiState,
            callbacks = callbacks
        )
        DrawerTabSelector(
            activeTab = uiState.activeTab,
            onSelectTab = callbacks.onSelectTab
        )
        HorizontalDivider(thickness = 1.dp, color = colors.imeToolbarDivider)
        DrawerTabContentHost(
            uiState = uiState,
            callbacks = callbacks,
            stickerModelResolver = stickerModelResolver,
            kaomojiContent = kaomojiContent,
            clipboardContent = clipboardContent,
            quickPhraseContent = quickPhraseContent,
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
    }
}

@Composable
private fun DrawerBannersSection(
    uiState: StickerDrawerUiState,
    callbacks: StickerDrawerCallbacks
) {
    val colors = KmojiTheme.colors
    val banner = uiState.fallbackBanner
    AnimatedVisibility(
        visible = banner != null,
        enter = expandVertically(tween(IME_BANNER_ANIM_MS)) + fadeIn(tween(IME_BANNER_ANIM_MS)),
        exit = shrinkVertically(tween(IME_BANNER_ANIM_MS)) + fadeOut(tween(IME_BANNER_ANIM_MS))
    ) {
        if (banner != null) {
            Column {
                FallbackBannerView(
                    state = banner,
                    onQuickShare = callbacks.onQuickShare,
                    onDismiss = callbacks.onDismissFallbackBanner
                )
                HorizontalDivider(thickness = 1.dp, color = colors.imeToolbarDivider)
            }
        }
    }
    val errorMessage = uiState.errorMessage
    AnimatedVisibility(
        visible = !errorMessage.isNullOrBlank(),
        enter = expandVertically(tween(IME_BANNER_ANIM_MS)) + fadeIn(tween(IME_BANNER_ANIM_MS)),
        exit = shrinkVertically(tween(IME_BANNER_ANIM_MS)) + fadeOut(tween(IME_BANNER_ANIM_MS))
    ) {
        if (!errorMessage.isNullOrBlank()) {
            Column {
                DrawerErrorBanner(message = errorMessage, onDismiss = callbacks.onDismissError)
                HorizontalDivider(thickness = 1.dp, color = colors.imeToolbarDivider)
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun DrawerTabContentHost(
    uiState: StickerDrawerUiState,
    callbacks: StickerDrawerCallbacks,
    stickerModelResolver: (String) -> Any?,
    kaomojiContent: @Composable () -> Unit,
    clipboardContent: @Composable () -> Unit,
    quickPhraseContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = uiState.activeTab,
        modifier = modifier,
        transitionSpec = {
            val forward = targetState.ordinal >= initialState.ordinal
            val enter = slideInHorizontally(tween(IME_TAB_ANIM_MS)) { w ->
                if (forward) w / IME_SLIDE_DIVISOR else -w / IME_SLIDE_DIVISOR
            } + fadeIn(tween(IME_TAB_ANIM_MS))
            val exit = slideOutHorizontally(tween(IME_TAB_ANIM_MS)) { w ->
                if (forward) -w / IME_SLIDE_DIVISOR else w / IME_SLIDE_DIVISOR
            } + fadeOut(tween(IME_TAB_ANIM_MS))
            enter.togetherWith(exit)
        },
        label = "ime_drawer_active_tab"
    ) { tab ->
        when (tab) {
            DrawerModeTab.STICKER -> StickerTabBody(
                uiState = uiState,
                callbacks = callbacks,
                stickerModelResolver = stickerModelResolver
            )
            DrawerModeTab.KAOMOJI -> kaomojiContent()
            DrawerModeTab.CLIPBOARD -> clipboardContent()
            DrawerModeTab.QUICK_PHRASE -> quickPhraseContent()
        }
    }
}

@Composable
private fun DrawerTopBar(
    searchQuery: String,
    onBackToGboard: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenStudio: () -> Unit
) {
    val colors = KmojiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(colors.imeToolbarSurface)
            .padding(start = 6.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
            .testTag("ime_top_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BackToGboardButton(onClick = onBackToGboard)
        DrawerSearchField(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onOpenStudio,
            modifier = Modifier
                .size(48.dp)
                .testTag("ime_open_studio_button")
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_kmoji_add),
                contentDescription = "Mở Sticker Studio",
                tint = colors.imeAccent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun BackToGboardButton(onClick: () -> Unit) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag("ime_back_to_gboard_button"),
        shape = RoundedCornerShape(999.dp),
        color = colors.imeKeyFunctional
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_kmoji_abc),
                contentDescription = "Quay lại Gboard",
                tint = colors.imeTextPrimary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Quay lại Gboard",
                style = KmojiImeTextStyles.ToolbarSuggestion,
                color = colors.imeTextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DrawerSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = modifier.heightIn(min = 40.dp),
        shape = RoundedCornerShape(999.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.imeToolbarDivider)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_kmoji_search),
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
                SearchClearButton(onClick = { onQueryChange("") })
            }
        }
    }
}

@Composable
private fun SearchClearButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag("ime_search_clear"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_kmoji_close),
            contentDescription = "Xóa tìm kiếm",
            tint = KmojiTheme.colors.imeTextSecondary,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun DrawerErrorBanner(
    message: String,
    onDismiss: () -> Unit
) {
    val colors = KmojiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(colors.statusErrorBg)
            .padding(start = 10.dp, end = 4.dp)
            .testTag("ime_error_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = message,
            style = KmojiImeTextStyles.ToolbarSuggestion,
            color = colors.statusError,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp).testTag("ime_error_dismiss")
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_kmoji_close),
                contentDescription = "Đóng lỗi",
                tint = colors.statusError,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DrawerTabSelector(
    activeTab: DrawerModeTab,
    onSelectTab: (DrawerModeTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(KmojiTheme.colors.imeToolbarSurface)
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag("ime_tab_bar"),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DrawerModeTab.entries.forEach { tab ->
            DrawerTabChip(
                tab = tab,
                selected = tab == activeTab,
                onClick = { onSelectTab(tab) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DrawerTabChip(
    tab: DrawerModeTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    val iconRes = when (tab) {
        DrawerModeTab.STICKER -> R.drawable.ic_kmoji_sticker
        DrawerModeTab.KAOMOJI -> R.drawable.ic_kmoji_kaomoji
        DrawerModeTab.CLIPBOARD -> R.drawable.ic_kmoji_clipboard
        DrawerModeTab.QUICK_PHRASE -> R.drawable.ic_kmoji_quick_phrase
    }
    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.imeAccentContainer else colors.imeToolbarSurface,
        animationSpec = tween(IME_TAB_ANIM_MS),
        label = "ime_tab_bg_${tab.name}"
    )
    Surface(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("ime_tab_${tab.name.lowercase()}"),
        shape = RoundedCornerShape(10.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = if (selected) colors.imeAccent else colors.imeTextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = drawerTabLabel(tab),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.imeAccent else colors.imeTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StickerTabBody(
    uiState: StickerDrawerUiState,
    callbacks: StickerDrawerCallbacks,
    stickerModelResolver: (String) -> Any?
) {
    val colors = KmojiTheme.colors
    Column(modifier = Modifier.fillMaxSize()) {
        if (uiState.displayedStickers.isEmpty()) {
            StickerGridEmptyState(
                uiState = uiState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(STICKER_GRID_COLUMNS),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("ime_sticker_grid"),
                contentPadding = PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.displayedStickers, key = { it.stickerId }) { sticker ->
                    StickerGridTile(
                        sticker = sticker,
                        imageModel = stickerModelResolver(sticker.filePath),
                        onClick = { callbacks.onStickerClick(sticker) }
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.imeToolbarDivider)
        BottomPackSwitcherBar(
            selectedPack = uiState.selectedPack,
            visiblePacks = uiState.visiblePacks,
            stickerModelResolver = stickerModelResolver,
            onSelectPack = callbacks.onSelectPack,
            onOpenStudio = callbacks.onOpenStudio
        )
    }
}

@Composable
private fun StickerGridTile(
    sticker: StickerEntity,
    imageModel: Any?,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(KmojiTheme.colors.appSurfaceVariant)
            .clickable(onClick = onClick)
            .padding(6.dp)
            .testTag("ime_sticker_tile_${sticker.stickerId}"),
        contentAlignment = Alignment.Center
    ) {
        StickerAsyncImage(
            model = imageModel,
            contentDescription = sticker.tagsRaw.ifBlank { sticker.stickerId },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun StickerGridEmptyState(
    uiState: StickerDrawerUiState,
    modifier: Modifier = Modifier
) {
    val message = when {
        uiState.isSearching -> "Đang tìm sticker..."
        uiState.searchQuery.isNotBlank() -> "Không tìm thấy sticker cho \"${uiState.searchQuery.trim()}\""
        uiState.selectedPack == StickerPackSelection.Recent -> "Chưa có sticker gần đây"
        uiState.selectedPack == StickerPackSelection.Favorites -> "Chưa có sticker yêu thích"
        else -> "Chưa có sticker trong bộ này"
    }
    Box(
        modifier = modifier.padding(16.dp).testTag("ime_sticker_empty"),
        contentAlignment = Alignment.Center
    ) {
        if (uiState.isSearching) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp).testTag("ime_sticker_searching_indicator"),
                    strokeWidth = 2.dp,
                    color = KmojiTheme.colors.imeAccent
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = KmojiTheme.colors.imeTextSecondary
                )
            }
        } else {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = KmojiTheme.colors.imeTextSecondary
            )
        }
    }
}

@Composable
private fun BottomPackSwitcherBar(
    selectedPack: StickerPackSelection,
    visiblePacks: List<StickerPackEntity>,
    stickerModelResolver: (String) -> Any?,
    onSelectPack: (StickerPackSelection) -> Unit,
    onOpenStudio: () -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(KmojiTheme.colors.imeToolbarSurface)
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag("ime_bottom_pack_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "pack_recent") {
            PackIconChip(
                iconRes = R.drawable.ic_kmoji_recent,
                label = "Gần đây",
                selected = selectedPack == StickerPackSelection.Recent,
                tag = "ime_pack_recent",
                onClick = { onSelectPack(StickerPackSelection.Recent) }
            )
        }
        item(key = "pack_favorites") {
            PackIconChip(
                iconRes = R.drawable.ic_kmoji_favorite_filled,
                label = "Yêu thích",
                selected = selectedPack == StickerPackSelection.Favorites,
                tag = "ime_pack_favorites",
                onClick = { onSelectPack(StickerPackSelection.Favorites) }
            )
        }
        items(visiblePacks, key = { it.packId }) { pack ->
            PackEntityChip(
                pack = pack,
                coverModel = stickerModelResolver(pack.coverPath),
                selected = selectedPack == StickerPackSelection.Pack(pack.packId),
                onClick = { onSelectPack(StickerPackSelection.Pack(pack.packId)) }
            )
        }
        item(key = "pack_add_studio") {
            PackIconChip(
                iconRes = R.drawable.ic_kmoji_add,
                label = "Tạo mới",
                selected = false,
                tag = "ime_pack_add_studio",
                onClick = onOpenStudio
            )
        }
    }
}

@Composable
private fun PackEntityChip(
    pack: StickerPackEntity,
    coverModel: Any?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = KmojiTheme.colors
    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.imeAccentContainer else colors.imeToolbarSurface,
        animationSpec = tween(IME_TAB_ANIM_MS),
        label = "ime_pack_bg_${pack.packId}"
    )
    Surface(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("ime_pack_${pack.packId}"),
        shape = RoundedCornerShape(10.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (coverModel == null || (pack.sourceType == SOURCE_TYPE_CUSTOM && pack.coverPath.isBlank())) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_kmoji_my_pack),
                    contentDescription = pack.name,
                    tint = if (selected) colors.imeAccent else colors.imeTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                StickerAsyncImage(
                    model = coverModel,
                    contentDescription = pack.name,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = pack.name,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.imeAccent else colors.imeTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PackIconChip(
    iconRes: Int,
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val colors = KmojiTheme.colors
    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.imeAccentContainer else colors.imeToolbarSurface,
        animationSpec = tween(IME_TAB_ANIM_MS),
        label = "ime_pack_icon_bg_$tag"
    )
    Surface(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(10.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                tint = if (selected) colors.imeAccent else colors.imeTextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.imeAccent else colors.imeTextPrimary
            )
        }
    }
}

@Composable
internal fun DrawerUtilityPlaceholder(label: String) {
    Box(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = KmojiTheme.colors.imeTextSecondary
        )
    }
}

private fun drawerTabLabel(tab: DrawerModeTab): String = when (tab) {
    DrawerModeTab.STICKER -> "Sticker"
    DrawerModeTab.KAOMOJI -> "Kaomoji"
    DrawerModeTab.CLIPBOARD -> "Clipboard"
    DrawerModeTab.QUICK_PHRASE -> "Mẫu câu"
}
