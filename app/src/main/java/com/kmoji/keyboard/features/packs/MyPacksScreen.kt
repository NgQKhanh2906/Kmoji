@file:Suppress("MatchingDeclarationName", "TooManyFunctions")

package com.kmoji.keyboard.features.packs

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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

data class MyPacksCallbacks(
    val onOpenPackEditor: (String) -> Unit,
    val onOpenStudio: (String?) -> Unit,
    val onCreatePack: (String) -> Unit,
    val onRenamePack: (String, String) -> Unit,
    val onDeletePack: (String) -> Unit,
    val onMoveUp: (String) -> Unit,
    val onMoveDown: (String) -> Unit,
    val onToggleVisibility: (String, Boolean) -> Unit,
    val onDismissFeedback: () -> Unit,
    val onDismissError: () -> Unit
)

@Composable
fun MyPacksScreen(
    viewModel: MyPacksViewModel,
    onOpenPackEditor: (String) -> Unit,
    onOpenStudio: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val callbacks = remember(viewModel, onOpenPackEditor, onOpenStudio) {
        MyPacksCallbacks(
            onOpenPackEditor = onOpenPackEditor,
            onOpenStudio = onOpenStudio,
            onCreatePack = viewModel::createCustomPack,
            onRenamePack = viewModel::renamePack,
            onDeletePack = viewModel::deletePack,
            onMoveUp = viewModel::movePackUp,
            onMoveDown = viewModel::movePackDown,
            onToggleVisibility = viewModel::setPackVisibility,
            onDismissFeedback = viewModel::dismissFeedback,
            onDismissError = viewModel::dismissError
        )
    }
    MyPacksScreenContent(
        uiState = uiState,
        callbacks = callbacks,
        modifier = modifier
    )
}

@Composable
fun MyPacksScreenContent(
    uiState: MyPacksUiState,
    callbacks: MyPacksCallbacks,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingPack by remember { mutableStateOf<MyPackItemUiModel?>(null) }
    var deletingPack by remember { mutableStateOf<MyPackItemUiModel?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KmojiTheme.colors.appBackground)
    ) {
        MyPacksTopBar()
        MyPacksBody(
            uiState = uiState,
            callbacks = callbacks,
            onOpenCreateDialog = { showCreateDialog = true },
            onRequestRename = { renamingPack = it },
            onRequestDelete = { deletingPack = it }
        )
    }

    MyPacksDialogs(
        showCreateDialog = showCreateDialog,
        renamingPack = renamingPack,
        deletingPack = deletingPack,
        onDismissCreate = { showCreateDialog = false },
        onConfirmCreate = { name ->
            callbacks.onCreatePack(name)
            showCreateDialog = false
        },
        onDismissRename = { renamingPack = null },
        onConfirmRename = { packId, newName ->
            callbacks.onRenamePack(packId, newName)
            renamingPack = null
        },
        onDismissDelete = { deletingPack = null },
        onConfirmDelete = { packId ->
            callbacks.onDeletePack(packId)
            deletingPack = null
        }
    )
}

@Suppress("LongParameterList")
@Composable
private fun MyPacksDialogs(
    showCreateDialog: Boolean,
    renamingPack: MyPackItemUiModel?,
    deletingPack: MyPackItemUiModel?,
    onDismissCreate: () -> Unit,
    onConfirmCreate: (String) -> Unit,
    onDismissRename: () -> Unit,
    onConfirmRename: (String, String) -> Unit,
    onDismissDelete: () -> Unit,
    onConfirmDelete: (String) -> Unit
) {
    if (showCreateDialog) {
        PackNameInputDialog(
            title = "Tạo bộ sticker mới",
            confirmLabel = "Tạo bộ",
            initialName = "",
            onDismiss = onDismissCreate,
            onConfirm = onConfirmCreate
        )
    }
    renamingPack?.let { target ->
        PackNameInputDialog(
            title = "Đổi tên bộ sticker",
            confirmLabel = "Lưu tên",
            initialName = target.name,
            onDismiss = onDismissRename,
            onConfirm = { newName -> onConfirmRename(target.packId, newName) }
        )
    }
    deletingPack?.let { target ->
        DeletePackConfirmDialog(
            pack = target,
            onDismiss = onDismissDelete,
            onConfirm = { onConfirmDelete(target.packId) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MyPacksTopBar() {
    val colors = KmojiTheme.colors
    TopAppBar(
        title = {
            Text(
                text = "Bộ của tôi",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag("my_packs_top_bar_title")
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.appBackground,
            titleContentColor = colors.appTextPrimary
        )
    )
}

private const val MY_PACKS_FADE_MS = 180

@Composable
private fun MyPacksBody(
    uiState: MyPacksUiState,
    callbacks: MyPacksCallbacks,
    onOpenCreateDialog: () -> Unit,
    onRequestRename: (MyPackItemUiModel) -> Unit,
    onRequestDelete: (MyPackItemUiModel) -> Unit
) {
    Crossfade(
        targetState = uiState.isLoading,
        animationSpec = tween(durationMillis = MY_PACKS_FADE_MS),
        label = "my_packs_body_state"
    ) { isLoading ->
        if (isLoading) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("my_packs_loading_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { KmojiLoadingState(cardCount = 2) }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("my_packs_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                statusBannerItems(
                    feedbackMessage = uiState.feedbackMessage,
                    errorMessage = uiState.errorMessage,
                    onDismissFeedback = callbacks.onDismissFeedback,
                    onDismissError = callbacks.onDismissError
                )
                item(key = "create_custom_pack_action") {
                    CreatePackHeaderAction(onClick = onOpenCreateDialog)
                }
                packListItems(
                    packs = uiState.packs,
                    callbacks = callbacks,
                    onRequestRename = onRequestRename,
                    onRequestDelete = onRequestDelete
                )
            }
        }
    }
}

private fun LazyListScope.packListItems(
    packs: List<MyPackItemUiModel>,
    callbacks: MyPacksCallbacks,
    onRequestRename: (MyPackItemUiModel) -> Unit,
    onRequestDelete: (MyPackItemUiModel) -> Unit
) {
    if (packs.isEmpty()) {
        item(key = "my_packs_empty") {
            KmojiEmptyState(
                title = "Chưa có bộ sticker nào",
                message = "Tạo bộ cá nhân mới hoặc mở Sticker Studio để thêm sticker đầu tiên.",
                actionLabel = "Mở Sticker Studio",
                onAction = { callbacks.onOpenStudio(null) },
                modifier = Modifier.testTag("my_packs_empty_state")
            )
        }
    } else {
        items(packs, key = { it.packId }) { pack ->
            MyPackCard(
                pack = pack,
                onOpenPackEditor = { callbacks.onOpenPackEditor(pack.packId) },
                onMoveUp = { callbacks.onMoveUp(pack.packId) },
                onMoveDown = { callbacks.onMoveDown(pack.packId) },
                onToggleVisibility = { visible -> callbacks.onToggleVisibility(pack.packId, visible) },
                onRename = { onRequestRename(pack) },
                onDelete = { onRequestDelete(pack) },
                onAddSticker = { callbacks.onOpenStudio(pack.packId) }
            )
        }
    }
}

@Composable
private fun CreatePackHeaderAction(onClick: () -> Unit) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.cardSage,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = "Bộ sưu tập cá nhân",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.appTextPrimary
                )
                Text(
                    text = "Sắp xếp tab hiển thị trên bàn phím IME",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.appTextSecondary
                )
            }
            Button(
                onClick = onClick,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("create_custom_pack_button"),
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
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Tạo bộ", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun MyPackCard(
    pack: MyPackItemUiModel,
    onOpenPackEditor: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleVisibility: (Boolean) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onAddSticker: () -> Unit
) {
    val colors = KmojiTheme.colors
    Card(
        onClick = onOpenPackEditor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("my_pack_card_${pack.packId}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colors.appSurface),
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MyPackSummaryRow(pack = pack)
            MyPackOrderAndVisibilityRow(
                pack = pack,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
                onToggleVisibility = onToggleVisibility
            )
            MyPackManageActionsRow(
                pack = pack,
                onRename = onRename,
                onAddSticker = onAddSticker,
                onDelete = onDelete
            )
        }
    }
}

@Composable
private fun MyPackSummaryRow(pack: MyPackItemUiModel) {
    val colors = KmojiTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StickerAsyncImage(
            model = pack.coverModel,
            contentDescription = pack.name,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(colors.cardSand)
                .padding(8.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = pack.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${pack.stickerCount} sticker - ${pack.sizeText} - ${pack.sourceLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.appTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MyPackOrderAndVisibilityRow(
    pack: MyPackItemUiModel,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleVisibility: (Boolean) -> Unit
) {
    val colors = KmojiTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = onMoveUp,
                enabled = pack.canMoveUp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pack_move_up_${pack.packId}"),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Text(text = "Lên", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onMoveDown,
                enabled = pack.canMoveDown,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pack_move_down_${pack.packId}"),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Text(text = "Xuống", style = MaterialTheme.typography.labelMedium)
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Hiện tab",
                style = MaterialTheme.typography.labelSmall,
                color = colors.appTextSecondary
            )
            Switch(
                checked = pack.isVisibleOnKeyboard,
                onCheckedChange = onToggleVisibility,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pack_visibility_${pack.packId}")
            )
        }
    }
}

@Composable
private fun MyPackManageActionsRow(
    pack: MyPackItemUiModel,
    onRename: () -> Unit,
    onAddSticker: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = KmojiTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = onRename,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("pack_rename_${pack.packId}"),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            Text(text = "Đổi tên", style = MaterialTheme.typography.labelMedium)
        }
        if (pack.isCustom) {
            OutlinedButton(
                onClick = onAddSticker,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pack_add_sticker_${pack.packId}"),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Text(text = "Thêm sticker", style = MaterialTheme.typography.labelMedium)
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        TextButton(
            onClick = onDelete,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("pack_delete_${pack.packId}")
        ) {
            Text(
                text = "Xóa",
                style = MaterialTheme.typography.labelLarge,
                color = colors.statusError
            )
        }
    }
}

@Composable
internal fun PackNameInputDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var draftName by remember(initialName) { mutableStateOf(initialName) }
    var hasEdited by remember(initialName) { mutableStateOf(initialName.isNotEmpty()) }
    val validation = MyPacksViewModel.validateAndSanitizePackName(draftName)
    val errorText = if (hasEdited && validation is PackNameValidation.Invalid) {
        validation.errorMessage
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
        text = {
            PackNameTextField(
                value = draftName,
                errorText = errorText,
                onValueChange = {
                    draftName = it
                    hasEdited = true
                }
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(draftName) },
                enabled = validation is PackNameValidation.Valid,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pack_name_dialog_confirm")
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pack_name_dialog_cancel")
            ) {
                Text(text = "Hủy")
            }
        }
    )
}

@Composable
private fun PackNameTextField(
    value: String,
    errorText: String?,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pack_name_dialog_input"),
        singleLine = true,
        isError = errorText != null,
        label = {
            Text(text = "Tên bộ (tối đa ${MyPacksViewModel.MAX_PACK_NAME_LENGTH} ký tự)")
        },
        supportingText = {
            val counter = "${value.trim().length}/${MyPacksViewModel.MAX_PACK_NAME_LENGTH}"
            Text(text = errorText ?: counter)
        }
    )
}

@Composable
private fun DeletePackConfirmDialog(
    pack: MyPackItemUiModel,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = KmojiTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Xóa bộ sticker?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(
                text = "Bộ \"${pack.name}\" và toàn bộ ${pack.stickerCount} sticker bên trong " +
                    "sẽ bị xóa khỏi máy.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("delete_pack_dialog_confirm"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.statusError,
                    contentColor = colors.appSurface
                )
            ) {
                Text(text = "Xóa bộ")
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

internal fun LazyListScope.statusBannerItems(
    feedbackMessage: String?,
    errorMessage: String?,
    onDismissFeedback: () -> Unit,
    onDismissError: () -> Unit
) {
    if (errorMessage != null) {
        item(key = "packs_error_banner") {
            PacksStatusBanner(
                message = errorMessage,
                isError = true,
                onDismiss = onDismissError,
                modifier = Modifier.testTag("packs_error_banner")
            )
        }
    }
    if (feedbackMessage != null) {
        item(key = "packs_feedback_banner") {
            PacksStatusBanner(
                message = feedbackMessage,
                isError = false,
                onDismiss = onDismissFeedback,
                modifier = Modifier.testTag("packs_feedback_banner")
            )
        }
    }
}

@Composable
internal fun PacksStatusBanner(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    val containerColor = if (isError) colors.statusErrorBg else colors.statusSuccessBg
    val accentColor = if (isError) colors.statusError else colors.statusSuccess
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor)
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
                color = accentColor,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = "Đóng",
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor
                )
            }
        }
    }
}
