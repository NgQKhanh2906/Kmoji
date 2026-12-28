@file:Suppress("MatchingDeclarationName", "TooManyFunctions")

package com.kmoji.keyboard.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kmoji.keyboard.data.local.entity.QuickPhraseEntity
import com.kmoji.keyboard.data.repository.UtilityRepository
import com.kmoji.keyboard.ui.components.KmojiEmptyState
import com.kmoji.keyboard.ui.theme.KmojiTheme

data class QuickPhraseEditorCallbacks(
    val onBack: () -> Unit,
    val onAdd: (label: String, content: String) -> Unit,
    val onUpdate: (id: Long, label: String, content: String, sortOrder: Int) -> Unit,
    val onDelete: (id: Long) -> Unit,
    val onDismissError: () -> Unit
)

@Composable
fun QuickPhraseEditorScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    QuickPhraseEditorScreenContent(
        phrases = uiState.quickPhrases,
        errorMessage = uiState.quickPhraseError,
        callbacks = QuickPhraseEditorCallbacks(
            onBack = onBack,
            onAdd = viewModel::addQuickPhrase,
            onUpdate = viewModel::updateQuickPhrase,
            onDelete = viewModel::deleteQuickPhrase,
            onDismissError = viewModel::clearQuickPhraseError
        ),
        modifier = modifier
    )
}

@Composable
fun QuickPhraseEditorScreenContent(
    phrases: List<QuickPhraseEntity>,
    errorMessage: String?,
    callbacks: QuickPhraseEditorCallbacks,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingPhrase by remember { mutableStateOf<QuickPhraseEntity?>(null) }
    var deletingPhrase by remember { mutableStateOf<QuickPhraseEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KmojiTheme.colors.appBackground)
            .navigationBarsPadding()
    ) {
        QuickPhraseEditorTopBar(
            onBack = callbacks.onBack,
            onAddClick = { showAddDialog = true }
        )
        QuickPhraseEditorBody(
            phrases = phrases,
            errorMessage = errorMessage,
            onDismissError = callbacks.onDismissError,
            onAddClick = { showAddDialog = true },
            onEditClick = { editingPhrase = it },
            onDeleteClick = { deletingPhrase = it }
        )
    }

    QuickPhraseEditorDialogs(
        showAddDialog = showAddDialog,
        editingPhrase = editingPhrase,
        deletingPhrase = deletingPhrase,
        onDismissAdd = { showAddDialog = false },
        onDismissEdit = { editingPhrase = null },
        onDismissDelete = { deletingPhrase = null },
        callbacks = callbacks
    )
}

@Suppress("LongParameterList")
@Composable
private fun QuickPhraseEditorDialogs(
    showAddDialog: Boolean,
    editingPhrase: QuickPhraseEntity?,
    deletingPhrase: QuickPhraseEntity?,
    onDismissAdd: () -> Unit,
    onDismissEdit: () -> Unit,
    onDismissDelete: () -> Unit,
    callbacks: QuickPhraseEditorCallbacks
) {
    if (showAddDialog) {
        QuickPhraseFormDialog(
            title = "Thêm mẫu câu nhanh",
            initialLabel = "",
            initialContent = "",
            onDismiss = onDismissAdd,
            onSave = { label, content ->
                callbacks.onAdd(label, content)
                onDismissAdd()
            }
        )
    }

    if (editingPhrase != null) {
        QuickPhraseFormDialog(
            title = "Chỉnh sửa mẫu câu",
            initialLabel = editingPhrase.label,
            initialContent = editingPhrase.content,
            onDismiss = onDismissEdit,
            onSave = { label, content ->
                callbacks.onUpdate(editingPhrase.id, label, content, editingPhrase.sortOrder)
                onDismissEdit()
            }
        )
    }

    if (deletingPhrase != null) {
        DeleteQuickPhraseDialog(
            phrase = deletingPhrase,
            onDismiss = onDismissDelete,
            onConfirm = {
                callbacks.onDelete(deletingPhrase.id)
                onDismissDelete()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickPhraseEditorTopBar(
    onBack: () -> Unit,
    onAddClick: () -> Unit
) {
    val colors = KmojiTheme.colors
    TopAppBar(
        title = { Text(text = "Mẫu câu nhanh", style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
            TextButton(
                onClick = onBack,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_phrase_back_button")
            ) {
                Text(text = "Trở về")
            }
        },
        actions = {
            TextButton(
                onClick = onAddClick,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_phrase_add_button")
            ) {
                Text(text = "Thêm")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.appSurface,
            titleContentColor = colors.appTextPrimary
        )
    )
}

@Suppress("LongParameterList")
@Composable
private fun QuickPhraseEditorBody(
    phrases: List<QuickPhraseEntity>,
    errorMessage: String?,
    onDismissError: () -> Unit,
    onAddClick: () -> Unit,
    onEditClick: (QuickPhraseEntity) -> Unit,
    onDeleteClick: (QuickPhraseEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("quick_phrase_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (errorMessage != null) {
            item(key = "error_banner") {
                QuickPhraseErrorBanner(
                    message = errorMessage,
                    onDismiss = onDismissError
                )
            }
        }
        if (phrases.isEmpty()) {
            item(key = "empty_state") {
                KmojiEmptyState(
                    title = "Chưa có mẫu câu nhanh",
                    message = "Tạo các câu trả lời thường dùng để chèn nhanh 1 chạm từ bàn phím.",
                    actionLabel = "Thêm mẫu câu",
                    onAction = onAddClick
                )
            }
        } else {
            items(phrases, key = { it.id }) { phrase ->
                QuickPhraseItemCard(
                    phrase = phrase,
                    onEdit = { onEditClick(phrase) },
                    onDelete = { onDeleteClick(phrase) }
                )
            }
        }
    }
}

@Composable
private fun QuickPhraseErrorBanner(
    message: String,
    onDismiss: () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_phrase_error_banner"),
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
                Text(text = "Đóng", color = colors.statusError)
            }
        }
    }
}

@Composable
private fun QuickPhraseItemCard(
    phrase: QuickPhraseEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_phrase_item_${phrase.id}"),
        shape = RoundedCornerShape(14.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = phrase.label,
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = phrase.content,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.appTextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("quick_phrase_edit_${phrase.id}"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(text = "Sửa")
                }
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("quick_phrase_delete_${phrase.id}")
                ) {
                    Text(text = "Xóa", color = colors.statusError)
                }
            }
        }
    }
}

@Composable
private fun QuickPhraseFormDialog(
    title: String,
    initialLabel: String,
    initialContent: String,
    onDismiss: () -> Unit,
    onSave: (label: String, content: String) -> Unit
) {
    var label by remember(initialLabel) { mutableStateOf(initialLabel) }
    var content by remember(initialContent) { mutableStateOf(initialContent) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            QuickPhraseFormFields(
                label = label,
                content = content,
                validationError = validationError,
                onLabelChange = { next ->
                    label = next
                    validationError = null
                },
                onContentChange = { next ->
                    content = next
                    validationError = null
                }
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val error = SettingsViewModel.validateQuickPhraseInput(label, content)
                    if (error != null) {
                        validationError = error
                    } else {
                        onSave(label.trim(), content.trim())
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_phrase_save_button")
            ) {
                Text(text = "Lưu")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(text = "Hủy")
            }
        }
    )
}

@Composable
private fun QuickPhraseFormFields(
    label: String,
    content: String,
    validationError: String?,
    onLabelChange: (String) -> Unit,
    onContentChange: (String) -> Unit
) {
    val colors = KmojiTheme.colors
    val maxLabel = UtilityRepository.MAX_QUICK_PHRASE_LABEL_LENGTH
    val maxContent = UtilityRepository.MAX_QUICK_PHRASE_CONTENT_LENGTH

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = label,
            onValueChange = onLabelChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_phrase_label_input"),
            singleLine = true,
            label = { Text(text = "Nhãn ngắn") },
            supportingText = { Text(text = "${label.trim().length}/$maxLabel ký tự") }
        )
        OutlinedTextField(
            value = content,
            onValueChange = onContentChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_phrase_content_input"),
            minLines = 2,
            maxLines = 5,
            label = { Text(text = "Nội dung câu") },
            supportingText = { Text(text = "${content.trim().length}/$maxContent ký tự") }
        )
        if (validationError != null) {
            Text(
                text = validationError,
                style = MaterialTheme.typography.bodySmall,
                color = colors.statusError,
                modifier = Modifier.testTag("quick_phrase_form_error")
            )
        }
    }
}

@Composable
private fun DeleteQuickPhraseDialog(
    phrase: QuickPhraseEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = KmojiTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Xóa mẫu câu nhanh") },
        text = { Text(text = "Bạn có chắc muốn xóa mẫu câu \"${phrase.label}\"?") },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_phrase_confirm_delete")
            ) {
                Text(text = "Xóa", color = colors.statusError)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(text = "Hủy")
            }
        }
    )
}
