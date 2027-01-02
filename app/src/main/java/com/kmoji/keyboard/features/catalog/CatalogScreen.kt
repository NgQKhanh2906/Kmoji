@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.features.catalog

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.components.CatalogPackCard
import com.kmoji.keyboard.ui.components.CatalogPackUiModel
import com.kmoji.keyboard.ui.components.KmojiEmptyState
import com.kmoji.keyboard.ui.components.KmojiErrorState
import com.kmoji.keyboard.ui.components.KmojiLoadingState
import com.kmoji.keyboard.ui.components.KmojiOfflineBanner
import com.kmoji.keyboard.ui.components.PackDownloadUiState
import com.kmoji.keyboard.ui.theme.KmojiTheme

private enum class CatalogBodyPhase { LOADING, ERROR, LOADED }

private const val CATALOG_STATE_FADE_MS = 180

@Composable
fun CatalogScreen(
    viewModel: CatalogViewModel,
    onOpenPackDetail: (String) -> Unit,
    onOpenDemoHub: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onOpenOnboarding: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    CatalogScreenContent(
        uiState = uiState,
        onOpenPackDetail = onOpenPackDetail,
        onDownloadPack = viewModel::downloadPack,
        onSelectCategory = viewModel::selectCategory,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onResetFilters = viewModel::resetFilters,
        onRetry = viewModel::retry,
        onDismissDownloadError = viewModel::dismissDownloadError,
        onOpenDemoHub = onOpenDemoHub,
        modifier = modifier,
        onOpenOnboarding = onOpenOnboarding
    )
}

@Suppress("LongParameterList")
@Composable
fun CatalogScreenContent(
    uiState: CatalogUiState,
    onOpenPackDetail: (String) -> Unit,
    onDownloadPack: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onResetFilters: () -> Unit,
    onRetry: () -> Unit,
    onDismissDownloadError: () -> Unit,
    onOpenDemoHub: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onOpenOnboarding: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KmojiTheme.colors.appBackground)
    ) {
        CatalogTopBar(onOpenDemoHub = onOpenDemoHub)
        val bodyPhase = when (uiState.contentState) {
            CatalogContentState.Loading -> CatalogBodyPhase.LOADING
            is CatalogContentState.Error -> CatalogBodyPhase.ERROR
            is CatalogContentState.Loaded -> CatalogBodyPhase.LOADED
        }
        Crossfade(
            targetState = bodyPhase,
            animationSpec = tween(durationMillis = CATALOG_STATE_FADE_MS),
            label = "catalog_body_phase"
        ) { phase ->
            when (phase) {
                CatalogBodyPhase.LOADING -> CatalogLoadingBody()
                CatalogBodyPhase.ERROR -> {
                    val errorState = uiState.contentState as? CatalogContentState.Error
                    CatalogErrorBody(
                        message = errorState?.message ?: "Không thể tải danh mục sticker.",
                        onRetry = onRetry
                    )
                }
                CatalogBodyPhase.LOADED -> {
                    val loadedState = uiState.contentState as? CatalogContentState.Loaded
                    if (loadedState != null) {
                        CatalogLoadedBody(
                            uiState = uiState,
                            contentState = loadedState,
                            onOpenPackDetail = onOpenPackDetail,
                            onDownloadPack = onDownloadPack,
                            onSelectCategory = onSelectCategory,
                            onSearchQueryChange = onSearchQueryChange,
                            onResetFilters = onResetFilters,
                            onRetry = onRetry,
                            onDismissDownloadError = onDismissDownloadError,
                            onOpenOnboarding = onOpenOnboarding
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogTopBar(
    onOpenDemoHub: (() -> Unit)?
) {
    val colors = KmojiTheme.colors
    TopAppBar(
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.cardApricot),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "K",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.appTextPrimary
                    )
                }
                Text(
                    text = "Kho Sticker",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.testTag("catalog_top_bar_title")
                )
            }
        },
        actions = {
            if (onOpenDemoHub != null) {
                TextButton(
                    onClick = onOpenDemoHub,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("open_demo_hub_button")
                ) {
                    Text(
                        text = "Demo Hub",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.appBackground,
            titleContentColor = colors.appTextPrimary
        )
    )
}

@Composable
private fun CatalogLoadingBody() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("catalog_loading_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { KmojiLoadingState(cardCount = 4) }
    }
}

@Composable
private fun CatalogErrorBody(
    message: String,
    onRetry: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("catalog_error_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            KmojiErrorState(
                title = "Không tải được kho sticker",
                message = message,
                retryLabel = "Thử lại",
                onRetry = onRetry
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun CatalogLoadedBody(
    uiState: CatalogUiState,
    contentState: CatalogContentState.Loaded,
    onOpenPackDetail: (String) -> Unit,
    onDownloadPack: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onResetFilters: () -> Unit,
    onRetry: () -> Unit,
    onDismissDownloadError: () -> Unit,
    onOpenOnboarding: (() -> Unit)? = null
) {
    val hasActiveFilters = uiState.searchQuery.isNotBlank() ||
        !uiState.selectedCategoryId.equals(CatalogViewModel.CATEGORY_ALL, ignoreCase = true)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("catalog_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (onOpenOnboarding != null) {
            item(key = "ime_status_banner") {
                CatalogImeStatusBanner(onClick = onOpenOnboarding)
            }
        }
        catalogBannerItems(
            contentState = contentState,
            downloadError = uiState.downloadErrorMessage,
            onRetry = onRetry,
            onDismissDownloadError = onDismissDownloadError
        )
        item(key = "filter_header") {
            CatalogFilterHeader(
                categories = uiState.categories,
                selectedCategoryId = uiState.selectedCategoryId,
                searchQuery = uiState.searchQuery,
                onSelectCategory = onSelectCategory,
                onSearchQueryChange = onSearchQueryChange
            )
        }
        catalogPackItems(
            packs = uiState.filteredPacks,
            hasActiveFilters = hasActiveFilters,
            onOpenPackDetail = onOpenPackDetail,
            onDownloadPack = onDownloadPack,
            onResetFilters = onResetFilters,
            onRetry = onRetry
        )
    }
}

private fun LazyListScope.catalogBannerItems(
    contentState: CatalogContentState.Loaded,
    downloadError: String?,
    onRetry: () -> Unit,
    onDismissDownloadError: () -> Unit
) {
    if (contentState.isOfflineCached) {
        item(key = "offline_banner") {
            KmojiOfflineBanner(
                message = contentState.offlineMessage ?: "Đang xem ngoại tuyến",
                onRetry = onRetry,
                modifier = Modifier.testTag("catalog_offline_banner")
            )
        }
    }
    if (downloadError != null) {
        item(key = "download_error") {
            CatalogDownloadErrorBanner(
                message = downloadError,
                onDismiss = onDismissDownloadError
            )
        }
    }
}

@Composable
private fun CatalogImeStatusBanner(onClick: () -> Unit) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = colors.heroTaupe
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(colors.cardApricot),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_kmoji_sticker),
                    contentDescription = null,
                    tint = colors.appTextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Kmoji IME sẵn sàng!",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.appBackground
                )
                Text(
                    text = "Chạm để mở checklist thiết lập Redmi / HyperOS",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.appBackground.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Suppress("LongParameterList")
private fun LazyListScope.catalogPackItems(
    packs: List<CatalogPackUiModel>,
    hasActiveFilters: Boolean,
    onOpenPackDetail: (String) -> Unit,
    onDownloadPack: (String) -> Unit,
    onResetFilters: () -> Unit,
    onRetry: () -> Unit
) {
    if (packs.isEmpty()) {
        item(key = "empty_state") {
            CatalogEmptyContent(
                hasActiveFilters = hasActiveFilters,
                onResetFilters = onResetFilters,
                onRetry = onRetry
            )
        }
    } else {
        itemsIndexed(packs, key = { _, pack -> pack.packId }) { index, pack ->
            CatalogPackCard(
                pack = pack,
                onCardClick = { onOpenPackDetail(pack.packId) },
                onActionClick = {
                    handlePackAction(pack, onDownloadPack, onOpenPackDetail)
                },
                modifier = Modifier.testTag("catalog_pack_${pack.packId}"),
                cardIndex = index
            )
        }
    }
}

@Composable
private fun CatalogFilterHeader(
    categories: List<CatalogCategoryUiModel>,
    selectedCategoryId: String,
    searchQuery: String,
    onSelectCategory: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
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
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("catalog_search_clear")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_kmoji_close),
                            contentDescription = "Xóa tìm kiếm"
                        )
                    }
                }
            },
            placeholder = { Text(text = "Tìm bộ sticker hoặc từ khóa...") },
            shape = RoundedCornerShape(999.dp)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories, key = { it.id }) { category ->
                FilterChip(
                    selected = category.id.equals(selectedCategoryId, ignoreCase = true),
                    onClick = { onSelectCategory(category.id) },
                    label = { Text(text = category.label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("catalog_category_${category.id}")
                )
            }
        }
    }
}

@Composable
private fun CatalogEmptyContent(
    hasActiveFilters: Boolean,
    onResetFilters: () -> Unit,
    onRetry: () -> Unit
) {
    if (hasActiveFilters) {
        KmojiEmptyState(
            title = "Không tìm thấy bộ sticker",
            message = "Không có bộ nào khớp với từ khóa hoặc danh mục hiện tại.",
            actionLabel = "Xóa bộ lọc",
            onAction = onResetFilters
        )
    } else {
        KmojiEmptyState(
            title = "Kho sticker đang trống",
            message = "Hiện chưa có bộ sticker nào trong danh mục.",
            actionLabel = "Thử lại",
            onAction = onRetry
        )
    }
}

@Composable
internal fun CatalogDownloadErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("catalog_download_error_banner"),
        shape = RoundedCornerShape(12.dp),
        color = colors.statusErrorBg,
        border = BorderStroke(1.dp, colors.statusError)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                color = colors.statusError,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = "Đóng",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.statusError
                )
            }
        }
    }
}

private fun handlePackAction(
    pack: CatalogPackUiModel,
    onDownloadPack: (String) -> Unit,
    onOpenPackDetail: (String) -> Unit
) {
    when (pack.downloadState) {
        is PackDownloadUiState.NotDownloaded,
        is PackDownloadUiState.UpdateAvailable -> onDownloadPack(pack.packId)
        is PackDownloadUiState.Downloaded -> onOpenPackDetail(pack.packId)
        is PackDownloadUiState.Downloading -> Unit
    }
}
