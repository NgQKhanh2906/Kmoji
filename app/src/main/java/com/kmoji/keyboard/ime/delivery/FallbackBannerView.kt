@file:Suppress("MatchingDeclarationName")

package com.kmoji.keyboard.ime.delivery

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.theme.KmojiImeTextStyles
import com.kmoji.keyboard.ui.theme.KmojiTheme

/**
 * UI state for the Tier 3 clipboard fallback banner displayed inside the IME drawer.
 */
@Immutable
data class FallbackBannerState(
    val stickerId: String,
    val shareUri: Uri,
    val targetPackage: String?,
    val message: String = DEFAULT_COPIED_MESSAGE
) {
    companion object {
        const val DEFAULT_COPIED_MESSAGE =
            "App này chưa hỗ trợ chèn trực tiếp — Đã sao chép để bạn dán."
    }
}

/**
 * Compact IME banner confirming that the sticker was copied to clipboard and offering
 * a 48dp quick-share action (Tier 4) plus a dismiss button.
 */
@Composable
fun FallbackBannerView(
    state: FallbackBannerState,
    onQuickShare: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    val displayMessage = state.message.ifBlank { FallbackBannerState.DEFAULT_COPIED_MESSAGE }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(colors.statusWarningBg)
            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            .testTag("fallback_banner_view"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = displayMessage,
            style = KmojiImeTextStyles.ToolbarSuggestion,
            color = colors.statusWarning,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Surface(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .widthIn(min = 48.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable(onClick = onQuickShare)
                .testTag("fallback_banner_quick_share"),
            shape = RoundedCornerShape(999.dp),
            color = colors.imeAccent
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Gửi nhanh",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.imeKeyActionOn
                )
            }
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(48.dp)
                .testTag("fallback_banner_dismiss")
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_kmoji_close),
                contentDescription = "Đóng thông báo",
                tint = colors.statusWarning,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
