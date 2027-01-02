@file:Suppress("MatchingDeclarationName")

package com.kmoji.keyboard.ime.drawer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.data.local.entity.ClipboardItemEntity
import com.kmoji.keyboard.ui.theme.KmojiImeTextStyles
import com.kmoji.keyboard.ui.theme.KmojiTheme

@Suppress("LongParameterList")
@Composable
fun ClipboardPanel(
    items: List<ClipboardItemEntity>,
    monitoringEnabled: Boolean,
    errorMessage: String?,
    onPaste: (ClipboardItemEntity) -> Unit,
    onTogglePin: (ClipboardItemEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onClearUnpinned: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().testTag("ime_clipboard_panel")) {
        ClipboardHeaderRow(
            itemCount = items.size,
            hasUnpinned = items.any { !it.isPinned },
            onClearUnpinned = onClearUnpinned
        )
        if (!monitoringEnabled) {
            ClipboardNoticeBanner(
                text = "Đã tắt tự động ghi nhớ Clipboard trong Cài đặt.",
                testTag = "ime_clipboard_disabled_banner"
            )
        }
        if (!errorMessage.isNullOrBlank()) {
            ClipboardErrorBanner(message = errorMessage, onDismiss = onDismissError)
        }
        if (items.isEmpty()) {
            ClipboardEmptyState(modifier = Modifier.weight(1f).fillMaxWidth())
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("ime_clipboard_list"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    ClipboardItemCard(
                        item = item,
                        onPaste = { onPaste(item) },
                        onTogglePin = { onTogglePin(item) },
                        onDelete = { onDelete(item.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ClipboardHeaderRow(
    itemCount: Int,
    hasUnpinned: Boolean,
    onClearUnpinned: () -> Unit
) {
    val colors = KmojiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Clipboard ($itemCount mục)",
            style = MaterialTheme.typography.labelMedium,
            color = colors.imeTextSecondary
        )
        TextButton(
            onClick = onClearUnpinned,
            enabled = hasUnpinned,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("ime_clipboard_clear_unpinned")
        ) {
            Text(text = "Xóa mục chưa ghim")
        }
    }
}

@Composable
private fun ClipboardNoticeBanner(
    text: String,
    testTag: String
) {
    val colors = KmojiTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.imeToolbarSurface)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Text(
            text = text,
            style = KmojiImeTextStyles.ToolbarSuggestion,
            color = colors.imeTextSecondary
        )
    }
}

@Composable
private fun ClipboardErrorBanner(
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
            .testTag("ime_clipboard_error_banner"),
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
            modifier = Modifier.size(48.dp).testTag("ime_clipboard_error_dismiss")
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
private fun ClipboardEmptyState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Chưa có mục nào được sao chép",
            style = MaterialTheme.typography.bodySmall,
            color = KmojiTheme.colors.imeTextSecondary
        )
    }
}

@Composable
private fun ClipboardItemCard(
    item: ClipboardItemEntity,
    onPaste: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onPaste)
            .testTag("ime_clipboard_item_${item.id}"),
        shape = RoundedCornerShape(10.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, if (item.isPinned) colors.imeAccent else colors.appOutline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.appTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.isPinned) "Đã ghim" else "Chạm để dán",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.isPinned) colors.imeAccent else colors.appTextSecondary
                )
            }
            ClipboardActionButtons(item = item, onTogglePin = onTogglePin, onDelete = onDelete)
        }
    }
}

@Composable
private fun ClipboardActionButtons(
    item: ClipboardItemEntity,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = KmojiTheme.colors
    IconButton(
        onClick = onTogglePin,
        modifier = Modifier
            .size(48.dp)
            .testTag("ime_clipboard_pin_${item.id}")
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_kmoji_pin),
            contentDescription = if (item.isPinned) "Bỏ ghim" else "Ghim",
            tint = if (item.isPinned) colors.imeAccent else colors.appTextSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
    IconButton(
        onClick = onDelete,
        modifier = Modifier
            .size(48.dp)
            .testTag("ime_clipboard_delete_${item.id}")
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_kmoji_delete),
            contentDescription = "Xóa mục clipboard",
            tint = colors.statusError,
            modifier = Modifier.size(18.dp)
        )
    }
}
