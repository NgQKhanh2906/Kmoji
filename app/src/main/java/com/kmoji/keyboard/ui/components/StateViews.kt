package com.kmoji.keyboard.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.theme.KmojiTheme

private const val DEFAULT_LOADING_CARD_COUNT = 4
private const val SHIMMER_MIN_ALPHA = 0.45f
private const val SHIMMER_MAX_ALPHA = 0.90f
private const val SHIMMER_HALF_CYCLE_MS = 650

@Composable
fun KmojiLoadingState(
    cardCount: Int = DEFAULT_LOADING_CARD_COUNT,
    modifier: Modifier = Modifier
) {
    val safeCount = cardCount.coerceAtLeast(1)
    val infiniteTransition = rememberInfiniteTransition(label = "kmoji_loading_shimmer")
    val shimmerAlpha by infiniteTransition.animateFloat(
        initialValue = SHIMMER_MIN_ALPHA,
        targetValue = SHIMMER_MAX_ALPHA,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SHIMMER_HALF_CYCLE_MS),
            repeatMode = RepeatMode.Reverse
        ),
        label = "kmoji_loading_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("kmoji_loading_state"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        var index = 0
        while (index < safeCount) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LoadingPackPlaceholderCard(
                    cardIndex = index,
                    alphaProvider = { shimmerAlpha },
                    modifier = Modifier.weight(1f)
                )
                if (index + 1 < safeCount) {
                    LoadingPackPlaceholderCard(
                        cardIndex = index + 1,
                        alphaProvider = { shimmerAlpha },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            index += 2
        }
    }
}

@Composable
private fun LoadingPackPlaceholderCard(
    cardIndex: Int,
    alphaProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = modifier.testTag("kmoji_loading_card_$cardIndex"),
        shape = RoundedCornerShape(22.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .graphicsLayer { alpha = alphaProvider() },
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LoadingPreviewPlaceholderRow()
            LoadingPreviewPlaceholderRow()
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.appSurfaceVariant)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.appSurfaceVariant)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.appSurfaceVariant)
            )
        }
    }
}

@Composable
private fun LoadingPreviewPlaceholderRow() {
    val placeholderColor = KmojiTheme.colors.appSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(placeholderColor)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(placeholderColor)
        )
    }
}

@Composable
fun KmojiEmptyState(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    StateMessageCard(
        config = StateCardConfig(
            iconRes = R.drawable.ic_kmoji_sticker,
            iconContainerColor = colors.appSurfaceVariant,
            iconTint = colors.appTextSecondary,
            containerColor = colors.appSurface,
            borderColor = colors.appOutline,
            title = title,
            message = message,
            buttonLabel = actionLabel,
            onButtonClick = onAction
        ),
        modifier = modifier
    )
}

@Composable
fun KmojiErrorState(
    title: String,
    message: String,
    retryLabel: String = "Thử lại",
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    StateMessageCard(
        config = StateCardConfig(
            iconRes = R.drawable.ic_kmoji_close,
            iconContainerColor = colors.statusErrorBg,
            iconTint = colors.statusError,
            containerColor = colors.appSurface,
            borderColor = colors.statusError,
            title = title,
            message = message,
            buttonLabel = retryLabel,
            onButtonClick = onRetry
        ),
        modifier = modifier
    )
}

@Composable
fun KmojiOfflineBanner(
    message: String = "Đang xem ngoại tuyến",
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.statusWarningBg,
        border = BorderStroke(1.dp, colors.statusWarning)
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
                color = colors.statusWarning,
                modifier = Modifier.weight(1f)
            )
            if (onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Thử lại",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.statusWarning
                    )
                }
            }
        }
    }
}

@Composable
fun KmojiOfflineState(
    title: String = "Không có kết nối mạng",
    message: String,
    retryLabel: String = "Thử lại",
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    StateMessageCard(
        config = StateCardConfig(
            iconRes = R.drawable.ic_kmoji_download,
            iconContainerColor = colors.statusWarningBg,
            iconTint = colors.statusWarning,
            containerColor = colors.appSurface,
            borderColor = colors.statusWarning,
            title = title,
            message = message,
            buttonLabel = retryLabel,
            onButtonClick = onRetry
        ),
        modifier = modifier
    )
}

private data class StateCardConfig(
    @DrawableRes val iconRes: Int,
    val iconContainerColor: Color,
    val iconTint: Color,
    val containerColor: Color,
    val borderColor: Color,
    val title: String,
    val message: String,
    val buttonLabel: String?,
    val onButtonClick: (() -> Unit)?
)

@Composable
private fun StateMessageCard(
    config: StateCardConfig,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = config.containerColor,
        border = BorderStroke(1.dp, config.borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StateIconBadge(
                iconRes = config.iconRes,
                containerColor = config.iconContainerColor,
                iconTint = config.iconTint
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = config.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = config.message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.appTextSecondary,
                textAlign = TextAlign.Center
            )
            if (config.buttonLabel != null && config.onButtonClick != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = config.onButtonClick,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.imeAccent,
                        contentColor = colors.imeKeyActionOn
                    )
                ) {
                    Text(
                        text = config.buttonLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun StateIconBadge(
    @DrawableRes iconRes: Int,
    containerColor: Color,
    iconTint: Color
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(24.dp)
        )
    }
}
