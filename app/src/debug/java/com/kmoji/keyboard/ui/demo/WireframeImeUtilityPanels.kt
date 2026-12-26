package com.kmoji.keyboard.ui.demo

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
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
import com.kmoji.keyboard.ui.theme.KmojiTheme

private const val KAOMOJI_GRID_COLUMNS = 3

@Composable
internal fun ImeKaomojiPanel(
    selectedGroupIndex: Int,
    onSelectGroup: (Int) -> Unit,
    onInsertKaomoji: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val groups = DemoFixtures.kaomojiGroups
    val activeGroup = groups.getOrElse(selectedGroupIndex) { groups.first() }
    Column(modifier = modifier.fillMaxWidth().testTag("ime_kaomoji_panel")) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(groups) { index, group ->
                FilterChip(
                    selected = index == selectedGroupIndex,
                    onClick = { onSelectGroup(index) },
                    label = { Text(text = group.name) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("ime_kaomoji_group_$index")
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(KAOMOJI_GRID_COLUMNS),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(activeGroup.items) { index, kaomoji ->
                ImeKaomojiItemChip(kaomoji, index, onInsertKaomoji)
            }
        }
    }
}

@Composable
private fun ImeKaomojiItemChip(
    kaomoji: String,
    index: Int,
    onInsertKaomoji: (String) -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onInsertKaomoji(kaomoji) }
            .testTag("ime_kaomoji_item_$index"),
        shape = RoundedCornerShape(8.dp),
        color = colors.appSurfaceVariant
    ) {
        Box(modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(
                text = kaomoji,
                style = MaterialTheme.typography.bodySmall,
                color = colors.appTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ImeClipboardPanel(
    entries: List<DemoClipboardEntry>,
    callbacks: ImePreviewCallbacks,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Column(modifier = modifier.fillMaxWidth().testTag("ime_clipboard_panel")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Clipboard (${entries.size} mục)",
                style = MaterialTheme.typography.labelMedium,
                color = colors.imeTextSecondary
            )
            TextButton(
                onClick = callbacks.onClearUnpinnedClipboard,
                modifier = Modifier.heightIn(min = 48.dp).testTag("ime_clipboard_clear_unpinned")
            ) {
                Text(text = "Xóa mục chưa ghim")
            }
        }
        if (entries.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "Chưa có mục nào được sao chép",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.imeTextSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(entries, key = { it.id }) { entry ->
                    ImeClipboardItemCard(entry = entry, callbacks = callbacks)
                }
            }
        }
    }
}

@Composable
private fun ImeClipboardItemCard(
    entry: DemoClipboardEntry,
    callbacks: ImePreviewCallbacks
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { callbacks.onPasteClipboard(entry) }
            .testTag("ime_clipboard_item_${entry.id}"),
        shape = RoundedCornerShape(10.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, if (entry.isPinned) colors.imeAccent else colors.appOutline)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.appTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (entry.isPinned) colors.imeAccent else colors.appTextSecondary
                )
            }
            ImeClipboardActionButtons(entry = entry, callbacks = callbacks)
        }
    }
}

@Composable
private fun ImeClipboardActionButtons(
    entry: DemoClipboardEntry,
    callbacks: ImePreviewCallbacks
) {
    val colors = KmojiTheme.colors
    IconButton(
        onClick = { callbacks.onTogglePinClipboard(entry.id) },
        modifier = Modifier.size(48.dp).testTag("ime_clipboard_pin_${entry.id}")
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_kmoji_pin),
            contentDescription = if (entry.isPinned) "Bỏ ghim" else "Ghim",
            tint = if (entry.isPinned) colors.imeAccent else colors.appTextSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
    IconButton(
        onClick = { callbacks.onDeleteClipboard(entry.id) },
        modifier = Modifier.size(48.dp).testTag("ime_clipboard_delete_${entry.id}")
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_kmoji_delete),
            contentDescription = "Xóa mục clipboard",
            tint = colors.statusError,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun ImeQuickPhrasesPanel(
    onInsertPhrase: (DemoQuickPhrase) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth().testTag("ime_quick_phrases_panel"),
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(DemoFixtures.quickPhrases, key = { it.id }) { phrase ->
            ImeQuickPhraseCard(phrase = phrase, onClick = { onInsertPhrase(phrase) })
        }
    }
}

@Composable
private fun ImeQuickPhraseCard(
    phrase: DemoQuickPhrase,
    onClick: () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("ime_quick_phrase_${phrase.id}"),
        shape = RoundedCornerShape(10.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(phrase.title, style = MaterialTheme.typography.labelLarge, color = colors.imeAccent)
            Text(
                text = phrase.content,
                style = MaterialTheme.typography.bodySmall,
                color = colors.appTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
