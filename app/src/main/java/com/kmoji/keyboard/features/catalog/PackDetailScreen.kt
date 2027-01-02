@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.features.catalog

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.components.CatalogPackUiModel
import com.kmoji.keyboard.ui.components.KmojiEmptyState
import com.kmoji.keyboard.ui.components.KmojiErrorState
import com.kmoji.keyboard.ui.components.KmojiLoadingState
import com.kmoji.keyboard.ui.components.KmojiOfflineBanner
import com.kmoji.keyboard.ui.components.PackDownloadUiState
import com.kmoji.keyboard.ui.components.StickerAsyncImage
import com.kmoji.keyboard.ui.theme.KmojiExtendedColors
import com.kmoji.keyboard.ui.theme.KmojiTheme

private const val DETAIL_GRID_COLUMNS = 4
private const val MAX_PERCENT = 100

@Composable
fun PackDetailScreen(
    packId: String,
    viewModel: CatalogViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(packId) {
        viewModel.loadPackDetail(packId = packId, forceRefresh = false)
    }

    PackDetailScreenContent(
        detailState = uiState.detailState,
        downloadErrorMessage = uiState.downloadErrorMessage,
        onBack = onBack,
        onDownloadPack = viewModel::downloadPack,
        onDeletePack = viewModel::deletePack,
        onRetry = { viewModel.loadPackDetail(packId = packId, forceRefresh = true) },
        onDismissDownloadError = viewModel::dismissDownloadError,
        modifier = modifier
    )
}

@Suppress("LongParameterList")
@Composable
fun PackDetailScreenContent(
    detailState: PackDetailUiState,
    downloadErrorMessage: String?,
    onBack: () -> Unit,
    onDownloadPack: (String) -> Unit,
    onDeletePack: (String) -> Unit,
    onRetry: () -> Unit,
    onDismissDownloadError: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KmojiTheme.colors.appBackground)
            .navigationBarsPadding()
    ) {
        PackDetailTopBar(
            title = detailState.pack?.title ?: "Chi tiết bộ sticker",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("pack_detail_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            detailBannerItems(
                detailState = detailState,
                downloadErrorMessage = downloadErrorMessage,
                onRetry = onRetry,
                onDismissDownloadError = onDismissDownloadError
            )
            detailBodyItems(
                detailState = detailState,
                onDownloadPack = onDownloadPack,
                onDeletePack = onDeletePack,
                onRetry = onRetry
            )
        }
    }
}

private fun LazyListScope.detailBannerItems(
    detailState: PackDetailUiState,
    downloadErrorMessage: String?,
    onRetry: () -> Unit,
    onDismissDownloadError: () -> Unit
) {
    if (detailState.isOfflineCached) {
        item(key = "detail_offline") {
            KmojiOfflineBanner(
                message = detailState.offlineMessage ?: "Đang xem ngoại tuyến",
                onRetry = onRetry,
                modifier = Modifier.testTag("pack_detail_offline_banner")
            )
        }
    }
    if (downloadErrorMessage != null) {
        item(key = "detail_download_error") {
            CatalogDownloadErrorBanner(
                message = downloadErrorMessage,
                onDismiss = onDismissDownloadError
            )
        }
    }
}

private fun LazyListScope.detailBodyItems(
    detailState: PackDetailUiState,
    onDownloadPack: (String) -> Unit,
    onDeletePack: (String) -> Unit,
    onRetry: () -> Unit
) {
    val pack = detailState.pack
    if (pack == null) {
        detailMissingPackItem(detailState = detailState, onRetry = onRetry)
        return
    }
    item(key = "detail_header") {
        PackDetailHeaderCard(
            pack = pack,
            attributionUrl = detailState.attributionUrl,
            sampleTags = detailState.sampleTags,
            onDownloadPack = onDownloadPack,
            onDeletePack = onDeletePack
        )
    }
    detailStickerGridItems(detailState = detailState, onRetry = onRetry)
}

private fun LazyListScope.detailMissingPackItem(
    detailState: PackDetailUiState,
    onRetry: () -> Unit
) {
    if (detailState.isLoading) {
        item(key = "detail_loading_pack") { KmojiLoadingState(cardCount = 2) }
    } else {
        item(key = "detail_missing_pack") {
            KmojiErrorState(
                title = "Không tải được chi tiết bộ",
                message = detailState.errorMessage ?: "Bộ sticker này hiện không còn khả dụng.",
                onRetry = onRetry
            )
        }
    }
}

private fun LazyListScope.detailStickerGridItems(
    detailState: PackDetailUiState,
    onRetry: () -> Unit
) {
    when {
        detailState.isLoading && detailState.stickers.isEmpty() -> {
            item(key = "detail_loading_stickers") { KmojiLoadingState(cardCount = 2) }
        }
        detailState.stickers.isEmpty() && detailState.errorMessage != null -> {
            item(key = "detail_error_stickers") {
                KmojiErrorState(
                    title = "Không tải được danh sách sticker",
                    message = detailState.errorMessage,
                    onRetry = onRetry
                )
            }
        }
        detailState.stickers.isEmpty() -> {
            item(key = "detail_empty_stickers") {
                KmojiEmptyState(
                    title = "Chưa có ảnh xem trước",
                    message = "Tải bộ sticker để sử dụng toàn bộ sticker trên bàn phím."
                )
            }
        }
        else -> {
            val stickerRows = detailState.stickers.chunked(DETAIL_GRID_COLUMNS)
            item(key = "detail_grid_title") {
                Text(
                    text = "Xem trước sticker (${detailState.stickers.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = KmojiTheme.colors.appTextPrimary
                )
            }
            items(stickerRows.size) { rowIndex ->
                PackStickerGridRow(items = stickerRows[rowIndex])
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PackDetailTopBar(
    title: String,
    onBack: () -> Unit
) {
    val colors = KmojiTheme.colors
    TopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            TextButton(
                onClick = onBack,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pack_detail_back_button")
            ) {
                Text(text = "Trở về", style = MaterialTheme.typography.labelLarge)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.appSurface,
            titleContentColor = colors.appTextPrimary
        )
    )
}

@Composable
private fun PackDetailHeaderCard(
    pack: CatalogPackUiModel,
    attributionUrl: String,
    sampleTags: List<String>,
    onDownloadPack: (String) -> Unit,
    onDeletePack: (String) -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = pack.title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.appTextPrimary
            )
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
            if (attributionUrl.isNotBlank()) {
                Text(
                    text = "Nguồn: $attributionUrl",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.appTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (sampleTags.isNotEmpty()) {
                Text(
                    text = "Từ khóa: ${sampleTags.joinToString(", ")}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.appTextPrimary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            PackDetailActionRow(
                packId = pack.packId,
                downloadState = pack.downloadState,
                onDownloadPack = onDownloadPack,
                onDeletePack = onDeletePack
            )
        }
    }
}

private data class DetailActionStyle(
    val containerColor: Color,
    val contentColor: Color,
    val label: String,
    val canTriggerDownload: Boolean,
    val canDelete: Boolean
)

private fun resolveDetailActionStyle(
    downloadState: PackDownloadUiState,
    colors: KmojiExtendedColors
): DetailActionStyle {
    return when (downloadState) {
        is PackDownloadUiState.NotDownloaded -> DetailActionStyle(
            containerColor = colors.imeAccent,
            contentColor = colors.imeKeyActionOn,
            label = "Tải bộ này",
            canTriggerDownload = true,
            canDelete = false
        )
        is PackDownloadUiState.Downloading -> DetailActionStyle(
            containerColor = colors.appSurfaceVariant,
            contentColor = colors.appTextPrimary,
            label = "Đang tải ${downloadState.progressPercent.coerceIn(0, MAX_PERCENT)}%",
            canTriggerDownload = false,
            canDelete = false
        )
        is PackDownloadUiState.Downloaded -> DetailActionStyle(
            containerColor = colors.statusSuccessBg,
            contentColor = colors.statusSuccess,
            label = "Đã tải về máy",
            canTriggerDownload = false,
            canDelete = true
        )
        is PackDownloadUiState.UpdateAvailable -> DetailActionStyle(
            containerColor = colors.imeAccentContainer,
            contentColor = colors.imeAccent,
            label = "Cập nhật bộ",
            canTriggerDownload = true,
            canDelete = true
        )
    }
}

@Composable
private fun PackDetailActionRow(
    packId: String,
    downloadState: PackDownloadUiState,
    onDownloadPack: (String) -> Unit,
    onDeletePack: (String) -> Unit
) {
    val colors = KmojiTheme.colors
    val style = resolveDetailActionStyle(downloadState, colors)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = { if (style.canTriggerDownload) onDownloadPack(packId) },
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("pack_detail_download_button"),
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = style.containerColor,
                contentColor = style.contentColor
            )
        ) {
            PackDetailActionIcon(downloadState = downloadState)
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = style.label, style = MaterialTheme.typography.labelLarge)
        }
        if (style.canDelete) {
            PackDetailDeleteButton(onClick = { onDeletePack(packId) })
        }
    }
}

@Composable
private fun PackDetailDeleteButton(onClick: () -> Unit) {
    val errorColor = KmojiTheme.colors.statusError
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("pack_detail_delete_button"),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, errorColor)
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_kmoji_delete),
            contentDescription = "Xóa bộ",
            tint = errorColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = "Xóa", color = errorColor)
    }
}

@Composable
private fun PackDetailActionIcon(downloadState: PackDownloadUiState) {
    when (downloadState) {
        is PackDownloadUiState.Downloading -> {
            val fraction = downloadState.progressPercent.coerceIn(0, MAX_PERCENT) / 100f
            CircularProgressIndicator(
                progress = { fraction },
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = KmojiTheme.colors.imeAccent,
                trackColor = KmojiTheme.colors.appOutline
            )
        }
        is PackDownloadUiState.Downloaded -> {
            Icon(
                painter = painterResource(id = R.drawable.ic_kmoji_check_circle),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
        is PackDownloadUiState.NotDownloaded,
        is PackDownloadUiState.UpdateAvailable -> {
            Icon(
                painter = painterResource(id = R.drawable.ic_kmoji_download),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PackStickerGridRow(items: List<CatalogStickerPreviewUiModel>) {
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
    item: CatalogStickerPreviewUiModel,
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
            model = item.imageModel,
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
