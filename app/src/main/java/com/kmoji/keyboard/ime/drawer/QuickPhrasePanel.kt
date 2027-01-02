@file:Suppress("MatchingDeclarationName")

package com.kmoji.keyboard.ime.drawer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.data.local.entity.QuickPhraseEntity
import com.kmoji.keyboard.ui.theme.KmojiTheme

@Composable
fun QuickPhrasePanel(
    phrases: List<QuickPhraseEntity>,
    onSelectPhrase: (QuickPhraseEntity) -> Unit,
    onOpenPhraseSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (phrases.isEmpty()) {
        QuickPhraseEmptyState(
            onOpenPhraseSettings = onOpenPhraseSettings,
            modifier = modifier.fillMaxSize()
        )
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxWidth()
                .testTag("ime_quick_phrases_panel"),
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(phrases, key = { it.id }) { phrase ->
                QuickPhraseCard(
                    phrase = phrase,
                    onClick = { onSelectPhrase(phrase) }
                )
            }
        }
    }
}

@Composable
private fun QuickPhraseCard(
    phrase: QuickPhraseEntity,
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
            Text(
                text = phrase.label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.imeAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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

@Composable
private fun QuickPhraseEmptyState(
    onOpenPhraseSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(16.dp)
            .testTag("ime_quick_phrases_empty"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Chưa có mẫu câu nhanh",
            style = MaterialTheme.typography.bodySmall,
            color = KmojiTheme.colors.imeTextSecondary
        )
        OutlinedButton(
            onClick = onOpenPhraseSettings,
            modifier = Modifier
                .padding(top = 8.dp)
                .heightIn(min = 48.dp)
                .testTag("ime_quick_phrases_manage_button"),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(text = "Thêm mẫu câu trong Kmoji")
        }
    }
}
