package com.kmoji.keyboard.ui.demo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.components.CatalogPackCard
import com.kmoji.keyboard.ui.components.KmojiEmptyState
import com.kmoji.keyboard.ui.components.KmojiErrorState
import com.kmoji.keyboard.ui.components.KmojiLoadingState
import com.kmoji.keyboard.ui.components.KmojiOfflineBanner
import com.kmoji.keyboard.ui.components.KmojiOfflineState
import com.kmoji.keyboard.ui.components.PackDownloadUiState
import com.kmoji.keyboard.ui.components.StickerAsyncImage
import com.kmoji.keyboard.ui.theme.KmojiTheme

private const val DETAIL_GRID_COLUMNS = 4

@Composable
internal fun DemoStateBar(
    selectedState: DemoScreenState,
    onSelectState: (DemoScreenState) -> Unit,
    modifier: Modifier = Modifier
) {
    val stateOptions = listOf(
        DemoScreenState.CONTENT to "Nội dung",
        DemoScreenState.LOADING to "Đang tải",
        DemoScreenState.EMPTY to "Trống",
        DemoScreenState.ERROR to "Lỗi",
        DemoScreenState.OFFLINE to "Ngoại tuyến"
    )
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("demo_state_bar"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(stateOptions, key = { it.first.name }) { (state, label) ->
            FilterChip(
                selected = selectedState == state,
                onClick = { onSelectState(state) },
                label = { Text(text = label, style = MaterialTheme.typography.labelMedium) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("demo_state_${state.name.lowercase()}")
            )
        }
    }
}

@Composable
internal fun WireframeCatalogScreen(
    state: CatalogScreenState,
    callbacks: CatalogScreenCallbacks,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KmojiTheme.colors.appBackground)
    ) {
        DemoStateBar(
            selectedState = state.screenState,
            onSelectState = callbacks.onSelectScreenState
        )
        if (state.screenState != DemoScreenState.CONTENT) {
            CatalogSimulatedStateView(
                screenState = state.screenState,
                onRetry = { callbacks.onSelectScreenState(DemoScreenState.CONTENT) }
            )
            return
        }
        CatalogContentList(state = state, callbacks = callbacks)
    }
}

@Composable
private fun CatalogSimulatedStateView(
    screenState: DemoScreenState,
    onRetry: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("catalog_state_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            when (screenState) {
                DemoScreenState.LOADING -> KmojiLoadingState(cardCount = 4)
                DemoScreenState.EMPTY -> KmojiEmptyState(
                    title = "Không có bộ sticker phù hợp",
                    message = "Thử đổi từ khóa hoặc chọn lại danh mục Tất cả.",
                    actionLabel = "Xóa bộ lọc",
                    onAction = onRetry
                )
                DemoScreenState.ERROR -> KmojiErrorState(
                    title = "Không tải được kho sticker",
                    message = "Kết nối đến máy chủ danh mục bị gián đoạn.",
                    retryLabel = "Thử lại",
                    onRetry = onRetry
                )
                DemoScreenState.OFFLINE -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    KmojiOfflineBanner(onRetry = onRetry)
                    KmojiOfflineState(
                        message = "Các bộ sticker đã tải vẫn dùng bình thường trên bàn phím.",
                        retryLabel = "Thử lại",
                        onRetry = onRetry
                    )
                }
                DemoScreenState.CONTENT -> Unit
            }
        }
    }
}

@Composable
private fun CatalogContentList(
    state: CatalogScreenState,
    callbacks: CatalogScreenCallbacks
) {
    val query = state.searchQuery.trim().lowercase()
    val filteredPacks = state.packs.filter { detail ->
        val matchesCategory = state.selectedCategory == "Tất cả" ||
            detail.pack.category == state.selectedCategory
        val matchesQuery = query.isEmpty() ||
            detail.pack.title.lowercase().contains(query) ||
            detail.stickers.any { item -> item.tags.any { tag -> tag.lowercase().contains(query) } }
        matchesCategory && matchesQuery
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("catalog_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CatalogFilterHeader(
                categories = state.categories,
                selectedCategory = state.selectedCategory,
                searchQuery = state.searchQuery,
                callbacks = callbacks
            )
        }
        if (filteredPacks.isEmpty()) {
            item {
                KmojiEmptyState(
                    title = "Không tìm thấy bộ sticker",
                    message = "Không có bộ nào khớp với từ khóa hoặc danh mục hiện tại.",
                    actionLabel = "Xóa bộ lọc",
                    onAction = callbacks.onResetFilters
                )
            }
        } else {
            items(filteredPacks, key = { it.pack.packId }) { detail ->
                CatalogPackCard(
                    pack = detail.pack,
                    onCardClick = { callbacks.onOpenPackDetail(detail.pack.packId) },
                    onActionClick = { callbacks.onToggleDownload(detail.pack.packId) }
                )
            }
        }
    }
}

@Composable
private fun CatalogFilterHeader(
    categories: List<String>,
    selectedCategory: String,
    searchQuery: String,
    callbacks: CatalogScreenCallbacks
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = callbacks.onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("catalog_search_field"),
            singleLine = true,
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_kmoji_search),
                    contentDescription = "Tìm kiếm"
                )
            },
            placeholder = { Text(text = "Tìm bộ sticker hoặc từ khóa...") },
            shape = RoundedCornerShape(14.dp)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories, key = { it }) { category ->
                FilterChip(
                    selected = category == selectedCategory,
                    onClick = { callbacks.onSelectCategory(category) },
                    label = { Text(text = category) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
    }
}

@Composable
internal fun WireframePackDetailScreen(
    packDetail: DemoPackDetail,
    onToggleDownload: (String) -> Unit,
    onDeletePack: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val stickerRows = packDetail.stickers.chunked(DETAIL_GRID_COLUMNS)
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(KmojiTheme.colors.appBackground)
            .testTag("pack_detail_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PackDetailHeaderCard(
                packDetail = packDetail,
                onToggleDownload = onToggleDownload,
                onDeletePack = onDeletePack
            )
        }
        item {
            Text(
                text = "Xem trước sticker (${packDetail.stickers.size})",
                style = MaterialTheme.typography.titleMedium,
                color = KmojiTheme.colors.appTextPrimary
            )
        }
        items(stickerRows.size) { rowIndex ->
            PackStickerGridRow(items = stickerRows[rowIndex])
        }
    }
}

@Composable
private fun PackDetailHeaderCard(
    packDetail: DemoPackDetail,
    onToggleDownload: (String) -> Unit,
    onDeletePack: (String) -> Unit
) {
    val colors = KmojiTheme.colors
    val pack = packDetail.pack
    val isDownloaded = pack.downloadState is PackDownloadUiState.Downloaded
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = pack.title, style = MaterialTheme.typography.titleLarge, color = colors.appTextPrimary)
            Text(
                text = "${pack.author} - Giấy phép ${pack.license}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.appTextSecondary
            )
            Text(
                text = "${pack.stickerCount} sticker - ${pack.sizeText} - ${pack.category}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.appTextSecondary
            )
            Text(
                text = packDetail.description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.appTextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            PackDetailActionRow(
                packId = pack.packId,
                isDownloaded = isDownloaded,
                onToggleDownload = onToggleDownload,
                onDeletePack = onDeletePack
            )
        }
    }
}

@Composable
private fun PackDetailActionRow(
    packId: String,
    isDownloaded: Boolean,
    onToggleDownload: (String) -> Unit,
    onDeletePack: (String) -> Unit
) {
    val colors = KmojiTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { onToggleDownload(packId) },
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isDownloaded) colors.statusSuccessBg else colors.imeAccent,
                contentColor = if (isDownloaded) colors.statusSuccess else colors.imeKeyActionOn
            )
        ) {
            Icon(
                painter = painterResource(
                    id = if (isDownloaded) R.drawable.ic_kmoji_check_circle else R.drawable.ic_kmoji_download
                ),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = if (isDownloaded) "Đã tải về máy" else "Tải bộ này")
        }
        if (isDownloaded) {
            OutlinedButton(
                onClick = { onDeletePack(packId) },
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.statusError)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_kmoji_delete),
                    contentDescription = "Xóa bộ",
                    tint = colors.statusError,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Xóa", color = colors.statusError)
            }
        }
    }
}

@Composable
private fun PackStickerGridRow(items: List<DemoStickerItem>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (columnIndex in 0 until DETAIL_GRID_COLUMNS) {
            val sticker = items.getOrNull(columnIndex)
            if (sticker != null) {
                PackStickerTile(item = sticker, modifier = Modifier.weight(1f))
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PackStickerTile(
    item: DemoStickerItem,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.appSurfaceVariant)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StickerAsyncImage(
            model = item.assetUri,
            contentDescription = item.label,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.appTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
