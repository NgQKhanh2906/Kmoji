@file:Suppress("MatchingDeclarationName")

package com.kmoji.keyboard.ime.drawer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kmoji.keyboard.ui.theme.KmojiTheme

private const val EMOJI_GRID_COLUMNS = 6
private const val KAOMOJI_GRID_COLUMNS = 3

@Composable
fun EmojiKaomojiPanel(
    uiState: UtilityPanelsUiState,
    onSelectCategory: (String) -> Unit,
    onSelectItem: (text: String, category: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = uiState.kaomojiCategories
    val activeGroup = categories.firstOrNull { it.key == uiState.selectedCategoryKey }
        ?: categories.firstOrNull()
    val columns = if (activeGroup?.isEmojiGrid == true) EMOJI_GRID_COLUMNS else KAOMOJI_GRID_COLUMNS

    Column(modifier = modifier.fillMaxWidth().testTag("ime_kaomoji_panel")) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(categories, key = { it.key }) { group ->
                FilterChip(
                    selected = group.key == activeGroup?.key,
                    onClick = { onSelectCategory(group.key) },
                    label = { Text(text = group.label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ime_kaomoji_group_${group.key}")
                )
            }
        }
        if (activeGroup == null || activeGroup.items.isEmpty()) {
            EmptyKaomojiState(modifier = Modifier.weight(1f).fillMaxWidth())
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(activeGroup.items) { index, value ->
                    KaomojiGridItem(
                        value = value,
                        index = index,
                        isEmoji = activeGroup.isEmojiGrid,
                        onClick = { onSelectItem(value, activeGroup.key) }
                    )
                }
            }
        }
    }
}

@Composable
private fun KaomojiGridItem(
    value: String,
    index: Int,
    isEmoji: Boolean,
    onClick: () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag("ime_kaomoji_item_$index"),
        shape = RoundedCornerShape(8.dp),
        color = colors.appSurfaceVariant
    ) {
        Box(
            modifier = Modifier.padding(horizontal = if (isEmoji) 2.dp else 6.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = value,
                style = if (isEmoji) {
                    MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp)
                } else {
                    MaterialTheme.typography.bodySmall
                },
                color = colors.appTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyKaomojiState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Chưa có dữ liệu Kaomoji",
            style = MaterialTheme.typography.bodySmall,
            color = KmojiTheme.colors.imeTextSecondary
        )
    }
}
