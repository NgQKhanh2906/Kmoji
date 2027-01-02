package com.kmoji.keyboard.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.theme.KmojiTheme

@Immutable
sealed interface PackDownloadUiState {
    data object NotDownloaded : PackDownloadUiState
    data class Downloading(val progressPercent: Int) : PackDownloadUiState
    data object Downloaded : PackDownloadUiState
    data object UpdateAvailable : PackDownloadUiState
}

@Immutable
data class CatalogPackUiModel(
    val packId: String,
    val title: String,
    val category: String,
    val author: String,
    val license: String,
    val stickerCount: Int,
    val sizeText: String,
    val previewModels: List<Any?>,
    val downloadState: PackDownloadUiState = PackDownloadUiState.NotDownloaded
)

@Composable
fun CatalogPackCard(
    pack: CatalogPackUiModel,
    onCardClick: () -> Unit,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardIndex: Int = 0
) {
    val colors = KmojiTheme.colors
    val containerColor = if (cardIndex % 2 == 0) colors.cardApricot else colors.cardSage
    Card(
        onClick = onCardClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            CatalogPreviewGrid(
                packTitle = pack.title,
                previewModels = pack.previewModels
            )
            Spacer(modifier = Modifier.height(10.dp))
            CatalogPackMeta(pack = pack)
            Spacer(modifier = Modifier.height(10.dp))
            CatalogPackActionButton(
                state = pack.downloadState,
                onClick = onActionClick
            )
        }
    }
}

@Composable
private fun CatalogPreviewGrid(
    packTitle: String,
    previewModels: List<Any?>
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CatalogPreviewRow(
            packTitle = packTitle,
            firstModel = previewModels.getOrNull(0),
            secondModel = previewModels.getOrNull(1),
            startIndex = 1
        )
        CatalogPreviewRow(
            packTitle = packTitle,
            firstModel = previewModels.getOrNull(2),
            secondModel = previewModels.getOrNull(3),
            startIndex = 3
        )
    }
}

@Composable
private fun CatalogPreviewRow(
    packTitle: String,
    firstModel: Any?,
    secondModel: Any?,
    startIndex: Int
) {
    val cellShape = RoundedCornerShape(14.dp)
    val cellBg = KmojiTheme.colors.appSurface.copy(alpha = 0.78f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StickerAsyncImage(
            model = firstModel,
            contentDescription = "$packTitle xem trước $startIndex",
            modifier = Modifier
                .weight(1f)
                .aspectRatio(1f)
                .clip(cellShape)
                .background(cellBg)
                .padding(6.dp)
        )
        StickerAsyncImage(
            model = secondModel,
            contentDescription = "$packTitle xem trước ${startIndex + 1}",
            modifier = Modifier
                .weight(1f)
                .aspectRatio(1f)
                .clip(cellShape)
                .background(cellBg)
                .padding(6.dp)
        )
    }
}

@Composable
private fun CatalogPackMeta(pack: CatalogPackUiModel) {
    val colors = KmojiTheme.colors
    Text(
        text = pack.title,
        style = MaterialTheme.typography.titleMedium,
        color = colors.appTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
        text = "${pack.category} - ${pack.author} (${pack.license})",
        style = MaterialTheme.typography.labelSmall,
        color = colors.appTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
        text = "${pack.stickerCount} sticker - ${pack.sizeText}",
        style = MaterialTheme.typography.labelSmall,
        color = colors.appTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun CatalogPackActionButton(
    state: PackDownloadUiState,
    onClick: () -> Unit
) {
    val colors = KmojiTheme.colors
    val containerColor = when (state) {
        is PackDownloadUiState.NotDownloaded -> colors.imeAccent
        is PackDownloadUiState.Downloading -> colors.appSurfaceVariant
        is PackDownloadUiState.Downloaded -> colors.statusSuccessBg
        is PackDownloadUiState.UpdateAvailable -> colors.imeAccentContainer
    }
    val contentColor = when (state) {
        is PackDownloadUiState.NotDownloaded -> colors.imeKeyActionOn
        is PackDownloadUiState.Downloading -> colors.appTextPrimary
        is PackDownloadUiState.Downloaded -> colors.statusSuccess
        is PackDownloadUiState.UpdateAvailable -> colors.imeAccent
    }
    val label = when (state) {
        is PackDownloadUiState.NotDownloaded -> "Tải về"
        is PackDownloadUiState.Downloading -> "Đang tải ${state.progressPercent.coerceIn(0, 100)}%"
        is PackDownloadUiState.Downloaded -> "Đã tải"
        is PackDownloadUiState.UpdateAvailable -> "Cập nhật"
    }

    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        CatalogActionLeadingIcon(state = state)
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CatalogActionLeadingIcon(state: PackDownloadUiState) {
    when (state) {
        is PackDownloadUiState.Downloading -> {
            val fraction = state.progressPercent.coerceIn(0, 100) / 100f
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
