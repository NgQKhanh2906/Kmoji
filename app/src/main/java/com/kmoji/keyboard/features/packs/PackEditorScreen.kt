@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.features.packs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.components.KmojiEmptyState
import com.kmoji.keyboard.ui.components.KmojiLoadingState
import com.kmoji.keyboard.ui.components.StickerAsyncImage
import com.kmoji.keyboard.ui.theme.KmojiTheme

private const val EDITOR_GRID_COLUMNS = 3

data class PackEditorCallbacks(
    val onBack: () -> Unit,
    val onOpenStudio: (String?) -> Unit,
    val onRenamePack: (String, String) -> Unit,
    val onUpdateStickerTags: (String, String) -> Unit,
    val onMoveStickerToPack: (String, String) -> Unit,
    val onShareSticker: (String) -> Unit,
    val onDeleteSticker: (String) -> Unit,
    val onDismissFeedback: () -> Unit,
    val onDismissError: () -> Unit
)

@Composable
fun PackEditorScreen(
    packId: String,
    viewModel: MyPacksViewModel,
    onBack: () -> Unit,
    onOpenStudio: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(packId) {
        viewModel.selectPack(packId)
    }

    val callbacks = remember(viewModel, onBack, onOpenStudio) {
        PackEditorCallbacks(
            onBack = onBack,
            onOpenStudio = onOpenStudio,
            onRenamePack = viewModel::renamePack,
            onUpdateStickerTags = viewModel::updateStickerTags,
            onMoveStickerToPack = viewModel::moveStickerToPack,
            onShareSticker = { stickerId -> viewModel.shareSticker(stickerId) },
            onDeleteSticker = viewModel::deleteSticker,
            onDismissFeedback = viewModel::dismissFeedback,
            onDismissError = viewModel::dismissError
        )
    }

    PackEditorScreenContent(
        editorState = uiState.editorState,
        feedbackMessage = uiState.feedbackMessage,
        errorMessage = uiState.errorMessage,
        callbacks = callbacks,
        modifier = modifier
    )
}

@Composable
fun PackEditorScreenContent(
    editorState: PackEditorUiState,
    feedbackMessage: String?,
    errorMessage: String?,
    callbacks: PackEditorCallbacks,
    modifier: Modifier = Modifier
) {
    var dialogState by remember { mutableStateOf(PackEditorDialogState()) }
    val activePack = editorState.pack

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KmojiTheme.colors.appBackground)
            .navigationBarsPadding()
    ) {
        PackEditorTopBar(
            title = activePack?.name ?: "Chỉnh sửa bộ",
            onBack = callbacks.onBack,
            onAddSticker = activePack?.let { pack -> { callbacks.onOpenStudio(pack.packId) } }
        )
        PackEditorBody(
            editorState = editorState,
            feedbackMessage = feedbackMessage,
            errorMessage = errorMessage,
            callbacks = callbacks,
            onRequestRename = { dialogState = dialogState.copy(showRenameDialog = true) },
            onSelectSticker = { sticker ->
                dialogState = dialogState.copy(selectedSticker = sticker)
            }
        )
    }

    PackEditorDialogs(
        dialogState = dialogState,
        activePack = activePack,
        otherPacks = editorState.otherPacks,
        callbacks = callbacks,
        onUpdateDialogState = { dialogState = it }
    )
}

private data class PackEditorDialogState(
    val showRenameDialog: Boolean = false,
    val selectedSticker: EditableStickerUiModel? = null,
    val editingTagsSticker: EditableStickerUiModel? = null,
    val movingSticker: EditableStickerUiModel? = null,
    val deletingSticker: EditableStickerUiModel? = null
)

@Composable
private fun PackEditorDialogs(
    dialogState: PackEditorDialogState,
    activePack: MyPackItemUiModel?,
    otherPacks: List<MyPackItemUiModel>,
    callbacks: PackEditorCallbacks,
    onUpdateDialogState: (PackEditorDialogState) -> Unit
) {
    if (dialogState.showRenameDialog && activePack != null) {
        PackNameInputDialog(
            title = "Đổi tên bộ sticker",
            confirmLabel = "Lưu tên",
            initialName = activePack.name,
            onDismiss = { onUpdateDialogState(dialogState.copy(showRenameDialog = false)) },
            onConfirm = { newName ->
                callbacks.onRenamePack(activePack.packId, newName)
                onUpdateDialogState(dialogState.copy(showRenameDialog = false))
            }
        )
    }
    dialogState.selectedSticker?.let { target ->
        StickerActionsDialog(
            sticker = target,
            hasOtherPacks = otherPacks.isNotEmpty(),
            onDismiss = { onUpdateDialogState(dialogState.copy(selectedSticker = null)) },
            onShare = {
                onUpdateDialogState(dialogState.copy(selectedSticker = null))
                callbacks.onShareSticker(target.stickerId)
            },
            onEditTags = {
                onUpdateDialogState(
                    dialogState.copy(selectedSticker = null, editingTagsSticker = target)
                )
            },
            onMovePack = {
                onUpdateDialogState(
                    dialogState.copy(selectedSticker = null, movingSticker = target)
                )
            },
            onDelete = {
                onUpdateDialogState(
                    dialogState.copy(selectedSticker = null, deletingSticker = target)
                )
            }
        )
    }
    StickerMutationDialogs(
        dialogState = dialogState,
        otherPacks = otherPacks,
        callbacks = callbacks,
        onUpdateDialogState = onUpdateDialogState
    )
}

@Composable
private fun StickerMutationDialogs(
    dialogState: PackEditorDialogState,
    otherPacks: List<MyPackItemUiModel>,
    callbacks: PackEditorCallbacks,
    onUpdateDialogState: (PackEditorDialogState) -> Unit
) {
    dialogState.editingTagsSticker?.let { target ->
        EditStickerTagsDialog(
            sticker = target,
            onDismiss = { onUpdateDialogState(dialogState.copy(editingTagsSticker = null)) },
            onSave = { tagsRaw ->
                callbacks.onUpdateStickerTags(target.stickerId, tagsRaw)
                onUpdateDialogState(dialogState.copy(editingTagsSticker = null))
            }
        )
    }
    dialogState.movingSticker?.let { target ->
        MoveStickerDialog(
            otherPacks = otherPacks,
            onDismiss = { onUpdateDialogState(dialogState.copy(movingSticker = null)) },
            onSelectPack = { targetPackId ->
                callbacks.onMoveStickerToPack(target.stickerId, targetPackId)
                onUpdateDialogState(dialogState.copy(movingSticker = null))
            }
        )
    }
    dialogState.deletingSticker?.let { target ->
        DeleteStickerConfirmDialog(
            sticker = target,
            onDismiss = { onUpdateDialogState(dialogState.copy(deletingSticker = null)) },
            onConfirm = {
                callbacks.onDeleteSticker(target.stickerId)
                onUpdateDialogState(dialogState.copy(deletingSticker = null))
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PackEditorTopBar(
    title: String,
    onBack: () -> Unit,
    onAddSticker: (() -> Unit)?
) {
    val colors = KmojiTheme.colors
    TopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("pack_editor_top_bar_title")
            )
        },
        navigationIcon = {
            TextButton(
                onClick = onBack,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pack_editor_back_button")
            ) {
                Text(text = "Trở về", style = MaterialTheme.typography.labelLarge)
            }
        },
        actions = {
            if (onAddSticker != null) {
                TextButton(
                    onClick = onAddSticker,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("pack_editor_add_studio_button")
                ) {
                    Text(text = "Thêm sticker", style = MaterialTheme.typography.labelLarge)
                }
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
private fun PackEditorBody(
    editorState: PackEditorUiState,
    feedbackMessage: String?,
    errorMessage: String?,
    callbacks: PackEditorCallbacks,
    onRequestRename: () -> Unit,
    onSelectSticker: (EditableStickerUiModel) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pack_editor_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        statusBannerItems(
            feedbackMessage = feedbackMessage,
            errorMessage = errorMessage,
            onDismissFeedback = callbacks.onDismissFeedback,
            onDismissError = callbacks.onDismissError
        )
        packEditorContentItems(
            editorState = editorState,
            callbacks = callbacks,
            onRequestRename = onRequestRename,
            onSelectSticker = onSelectSticker
        )
    }
}

private fun LazyListScope.packEditorContentItems(
    editorState: PackEditorUiState,
    callbacks: PackEditorCallbacks,
    onRequestRename: () -> Unit,
    onSelectSticker: (EditableStickerUiModel) -> Unit
) {
    val pack = editorState.pack
    if (editorState.isLoading) {
        item(key = "pack_editor_loading") { KmojiLoadingState(cardCount = 2) }
        return
    }
    if (pack == null) {
        item(key = "pack_editor_missing") {
            KmojiEmptyState(
                title = "Không tìm thấy bộ sticker",
                message = "Bộ sticker này có thể đã bị xóa.",
                actionLabel = "Trở về",
                onAction = callbacks.onBack
            )
        }
        return
    }
    item(key = "pack_editor_header") {
        PackEditorHeaderCard(
            pack = pack,
            onRename = onRequestRename,
            onOpenStudio = { callbacks.onOpenStudio(pack.packId) }
        )
    }
    stickerGridSection(
        pack = pack,
        stickers = editorState.stickers,
        onOpenStudio = { callbacks.onOpenStudio(pack.packId) },
        onSelectSticker = onSelectSticker
    )
}

private fun LazyListScope.stickerGridSection(
    pack: MyPackItemUiModel,
    stickers: List<EditableStickerUiModel>,
    onOpenStudio: () -> Unit,
    onSelectSticker: (EditableStickerUiModel) -> Unit
) {
    item(key = "pack_editor_grid_header") {
        Text(
            text = "Sticker trong bộ (${stickers.size}) - Chạm để chia sẻ hoặc sửa tag",
            style = MaterialTheme.typography.titleMedium,
            color = KmojiTheme.colors.appTextPrimary
        )
    }
    if (stickers.isEmpty()) {
        item(key = "pack_editor_empty") {
            KmojiEmptyState(
                title = "Bộ \"${pack.name}\" chưa có sticker",
                message = "Mở Sticker Studio để tạo sticker mới cho bộ này.",
                actionLabel = "Tạo Sticker mới",
                onAction = onOpenStudio,
                modifier = Modifier.testTag("pack_editor_empty_state")
            )
        }
    } else {
        val rows = stickers.chunked(EDITOR_GRID_COLUMNS)
        items(rows.size, key = { rowIndex -> "sticker_row_$rowIndex" }) { rowIndex ->
            EditableStickerGridRow(
                items = rows[rowIndex],
                onSelectSticker = onSelectSticker
            )
        }
    }
}

@Composable
private fun PackEditorHeaderCard(
    pack: MyPackItemUiModel,
    onRename: () -> Unit,
    onOpenStudio: () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = pack.name,
                style = MaterialTheme.typography.titleLarge,
                color = colors.appTextPrimary
            )
            Text(
                text = "${pack.stickerCount} sticker - ${pack.sizeText} - ${pack.sourceLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.appTextSecondary
            )
            PackEditorHeaderActions(onRename = onRename, onOpenStudio = onOpenStudio)
        }
    }
}

@Composable
private fun PackEditorHeaderActions(
    onRename: () -> Unit,
    onOpenStudio: () -> Unit
) {
    val colors = KmojiTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onRename,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("pack_editor_rename_button"),
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(text = "Đổi tên bộ", style = MaterialTheme.typography.labelLarge)
        }
        Button(
            onClick = onOpenStudio,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("pack_editor_studio_button"),
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.imeAccent,
                contentColor = colors.imeKeyActionOn
            )
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_kmoji_add),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "Thêm bằng Studio", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun EditableStickerGridRow(
    items: List<EditableStickerUiModel>,
    onSelectSticker: (EditableStickerUiModel) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        for (column in 0 until EDITOR_GRID_COLUMNS) {
            val sticker = items.getOrNull(column)
            if (sticker != null) {
                EditableStickerTile(
                    sticker = sticker,
                    onClick = { onSelectSticker(sticker) },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun EditableStickerTile(
    sticker: EditableStickerUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("editor_sticker_${sticker.stickerId}"),
        shape = RoundedCornerShape(12.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StickerAsyncImage(
                model = sticker.imageModel,
                contentDescription = sticker.displayLabel,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.appSurfaceVariant)
                    .padding(4.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = sticker.displayLabel,
                style = MaterialTheme.typography.labelSmall,
                color = colors.appTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun StickerActionsDialog(
    sticker: EditableStickerUiModel,
    hasOtherPacks: Boolean,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onEditTags: () -> Unit,
    onMovePack: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = KmojiTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = sticker.displayLabel,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            StickerActionsDialogBody(
                sticker = sticker,
                hasOtherPacks = hasOtherPacks,
                onShare = onShare,
                onEditTags = onEditTags,
                onMovePack = onMovePack,
                onDelete = onDelete
            )
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(text = "Đóng", color = colors.appTextPrimary)
            }
        }
    )
}

@Suppress("LongParameterList")
@Composable
private fun StickerActionsDialogBody(
    sticker: EditableStickerUiModel,
    hasOtherPacks: Boolean,
    onShare: () -> Unit,
    onEditTags: () -> Unit,
    onMovePack: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = KmojiTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StickerAsyncImage(
            model = sticker.imageModel,
            contentDescription = sticker.displayLabel,
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.appSurfaceVariant)
                .padding(8.dp)
        )
        val tagSummary = if (sticker.tags.isEmpty()) "Chưa có từ khóa" else sticker.tags.joinToString(", ")
        Text(
            text = "Từ khóa: $tagSummary",
            style = MaterialTheme.typography.bodySmall,
            color = colors.appTextSecondary
        )
        StickerActionButtons(
            hasOtherPacks = hasOtherPacks,
            onShare = onShare,
            onEditTags = onEditTags,
            onMovePack = onMovePack,
            onDelete = onDelete
        )
    }
}

@Composable
private fun StickerActionButtons(
    hasOtherPacks: Boolean,
    onShare: () -> Unit,
    onEditTags: () -> Unit,
    onMovePack: () -> Unit,
    onDelete: () -> Unit
) {
    StickerSharePrimaryButton(onShare = onShare)
    OutlinedButton(
        onClick = onEditTags,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("sticker_action_edit_tags"),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(text = "Sửa từ khóa")
    }
    if (hasOtherPacks) {
        OutlinedButton(
            onClick = onMovePack,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("sticker_action_move_pack"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(text = "Chuyển sang bộ khác")
        }
    }
    StickerDeleteActionButton(onDelete = onDelete)
}

@Composable
private fun StickerSharePrimaryButton(onShare: () -> Unit) {
    val colors = KmojiTheme.colors
    Button(
        onClick = onShare,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("sticker_action_share"),
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.imeAccent,
            contentColor = colors.imeKeyActionOn
        )
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_kmoji_share),
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = "Chia sẻ trực tiếp")
    }
}

@Composable
private fun StickerDeleteActionButton(onDelete: () -> Unit) {
    val errorColor = KmojiTheme.colors.statusError
    TextButton(
        onClick = onDelete,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("sticker_action_delete")
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_kmoji_delete),
            contentDescription = null,
            tint = errorColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = "Xóa sticker", color = errorColor)
    }
}

@Composable
private fun EditStickerTagsDialog(
    sticker: EditableStickerUiModel,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var tagsText by remember(sticker.stickerId) { mutableStateOf(sticker.tagsRaw) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Sửa từ khóa sticker", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_sticker_tags_input"),
                label = { Text(text = "Từ khóa phân cách bằng dấu phẩy") },
                supportingText = { Text(text = "Ví dụ: hết cứu, buồn ngủ, deadline") }
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(tagsText) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("edit_sticker_tags_save")
            ) {
                Text(text = "Lưu từ khóa")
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
private fun MoveStickerDialog(
    otherPacks: List<MyPackItemUiModel>,
    onDismiss: () -> Unit,
    onSelectPack: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Chọn bộ sticker đích", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                otherPacks.forEach { pack ->
                    OutlinedButton(
                        onClick = { onSelectPack(pack.packId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("move_target_${pack.packId}"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${pack.name} (${pack.stickerCount})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        confirmButton = {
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
private fun DeleteStickerConfirmDialog(
    sticker: EditableStickerUiModel,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = KmojiTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Xóa sticker?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(
                text = "Sticker \"${sticker.displayLabel}\" sẽ bị xóa vĩnh viễn khỏi bộ này.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("delete_sticker_dialog_confirm"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.statusError,
                    contentColor = colors.appSurface
                )
            ) {
                Text(text = "Xóa")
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
