package com.kmoji.keyboard.ui.demo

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.components.KmojiEmptyState
import com.kmoji.keyboard.ui.components.StickerAsyncImage
import com.kmoji.keyboard.ui.theme.KmojiTheme

@Composable
internal fun WireframeMyPacksScreen(
    packs: List<DemoPackDetail>,
    callbacks: MyPacksScreenCallbacks,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(KmojiTheme.colors.appBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("create_custom_pack_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_kmoji_add),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Tạo bộ cá nhân mới")
            }
        }
        itemsIndexed(packs, key = { _, item -> item.pack.packId }) { index, detail ->
            MyPackItemCard(
                packDetail = detail,
                index = index,
                totalCount = packs.size,
                callbacks = callbacks
            )
        }
    }

    if (showCreateDialog) {
        CreateCustomPackDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { packName ->
                callbacks.onCreateCustomPack(packName)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun MyPackItemCard(
    packDetail: DemoPackDetail,
    index: Int,
    totalCount: Int,
    callbacks: MyPacksScreenCallbacks
) {
    val colors = KmojiTheme.colors
    Card(
        onClick = { callbacks.onOpenPackEditor(packDetail.pack.packId) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.appSurface),
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MyPackSummaryRow(packDetail = packDetail)
            MyPackControlsRow(
                packDetail = packDetail,
                index = index,
                totalCount = totalCount,
                callbacks = callbacks
            )
        }
    }
}

@Composable
private fun MyPackSummaryRow(packDetail: DemoPackDetail) {
    val colors = KmojiTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StickerAsyncImage(
            model = packDetail.stickers.firstOrNull()?.assetUri,
            contentDescription = packDetail.pack.title,
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.appSurfaceVariant)
                .padding(6.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = packDetail.pack.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val packKind = if (packDetail.isCustom) "Bộ cá nhân" else "Bộ đã tải"
            Text(
                text = "${packDetail.stickers.size} sticker - $packKind",
                style = MaterialTheme.typography.labelSmall,
                color = colors.appTextSecondary
            )
        }
    }
}

@Composable
private fun MyPackControlsRow(
    packDetail: DemoPackDetail,
    index: Int,
    totalCount: Int,
    callbacks: MyPacksScreenCallbacks
) {
    val colors = KmojiTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { callbacks.onMoveUp(index) },
                enabled = index > 0,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 10.dp)
            ) {
                Text(text = "Lên", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = { callbacks.onMoveDown(index) },
                enabled = index < totalCount - 1,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 10.dp)
            ) {
                Text(text = "Xuống", style = MaterialTheme.typography.labelMedium)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Hiện trên bàn phím",
                style = MaterialTheme.typography.labelSmall,
                color = colors.appTextSecondary
            )
            Switch(
                checked = packDetail.isVisibleOnIme,
                onCheckedChange = { checked -> callbacks.onToggleVisibility(packDetail.pack.packId, checked) }
            )
        }
    }
}

@Composable
private fun CreateCustomPackDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var packName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Tạo bộ sticker mới") },
        text = {
            OutlinedTextField(
                value = packName,
                onValueChange = { packName = it.take(MAX_PACK_NAME_LENGTH) },
                singleLine = true,
                label = { Text(text = "Tên bộ (tối đa $MAX_PACK_NAME_LENGTH ký tự)") },
                supportingText = { Text(text = "${packName.length}/$MAX_PACK_NAME_LENGTH") }
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(packName.trim()) },
                enabled = packName.trim().isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(text = "Tạo bộ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(text = "Hủy")
            }
        }
    )
}

@Composable
internal fun WireframePackEditorScreen(
    packDetail: DemoPackDetail,
    hasOtherPacks: Boolean,
    callbacks: PackEditorCallbacks,
    modifier: Modifier = Modifier
) {
    var editingSticker by remember { mutableStateOf<DemoStickerItem?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(KmojiTheme.colors.appBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { PackNameEditorCard(packDetail.pack.packId, packDetail.pack.title, callbacks.onRenamePack) }
        item {
            Text(
                text = "Danh sách sticker trong bộ (${packDetail.stickers.size})",
                style = MaterialTheme.typography.titleMedium,
                color = KmojiTheme.colors.appTextPrimary
            )
        }
        if (packDetail.stickers.isEmpty()) {
            item {
                KmojiEmptyState(
                    title = "Bộ này chưa có sticker",
                    message = "Quay lại và dùng Tạo Sticker để thêm mẫu mới vào bộ."
                )
            }
        } else {
            itemsIndexed(packDetail.stickers, key = { _, item -> item.id }) { _, sticker ->
                EditableStickerCard(
                    sticker = sticker,
                    canMovePack = hasOtherPacks,
                    onEditTags = { editingSticker = sticker },
                    onMovePack = { callbacks.onMoveStickerToOtherPack(packDetail.pack.packId, sticker.id) },
                    onDelete = { callbacks.onDeleteSticker(packDetail.pack.packId, sticker.id) }
                )
            }
        }
    }

    editingSticker?.let { target ->
        EditStickerTagsDialog(
            sticker = target,
            onDismiss = { editingSticker = null },
            onSaveTags = { tags ->
                callbacks.onUpdateStickerTags(packDetail.pack.packId, target.id, tags)
                editingSticker = null
            }
        )
    }
}

@Composable
private fun PackNameEditorCard(
    packId: String,
    currentName: String,
    onSaveName: (String, String) -> Unit
) {
    var draftName by remember(packId, currentName) { mutableStateOf(currentName) }
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text = "Tên bộ sticker", style = MaterialTheme.typography.titleMedium, color = colors.appTextPrimary)
            OutlinedTextField(
                value = draftName,
                onValueChange = { draftName = it.take(MAX_PACK_NAME_LENGTH) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pack_name_input"),
                singleLine = true,
                supportingText = { Text(text = "${draftName.length}/$MAX_PACK_NAME_LENGTH ký tự") }
            )
            Button(
                onClick = { onSaveName(packId, draftName) },
                enabled = draftName.trim().isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(text = "Lưu tên bộ")
            }
        }
    }
}

@Composable
private fun EditableStickerCard(
    sticker: DemoStickerItem,
    canMovePack: Boolean,
    onEditTags: () -> Unit,
    onMovePack: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StickerAsyncImage(
                    model = sticker.assetUri,
                    contentDescription = sticker.label,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.appSurfaceVariant)
                        .padding(6.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sticker.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.appTextPrimary
                    )
                    Text(
                        text = "Tag: ${sticker.tags.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.appTextSecondary
                    )
                }
            }
            EditableStickerActionsRow(
                canMovePack = canMovePack,
                onEditTags = onEditTags,
                onMovePack = onMovePack,
                onDelete = onDelete
            )
        }
    }
}

@Composable
private fun EditableStickerActionsRow(
    canMovePack: Boolean,
    onEditTags: () -> Unit,
    onMovePack: () -> Unit,
    onDelete: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onEditTags, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(text = "Sửa tag")
        }
        if (canMovePack) {
            OutlinedButton(onClick = onMovePack, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(text = "Chuyển bộ")
            }
        }
        TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(text = "Xóa", color = KmojiTheme.colors.statusError)
        }
    }
}

@Composable
private fun EditStickerTagsDialog(
    sticker: DemoStickerItem,
    onDismiss: () -> Unit,
    onSaveTags: (List<String>) -> Unit
) {
    var tagsText by remember(sticker.id) { mutableStateOf(sticker.tags.joinToString(", ")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Sửa từ khóa cho ${sticker.label}") },
        text = {
            OutlinedTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                label = { Text(text = "Từ khóa phân cách bằng dấu phẩy") }
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onSaveTags(parsed)
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(text = "Lưu tag")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(text = "Hủy")
            }
        }
    )
}
