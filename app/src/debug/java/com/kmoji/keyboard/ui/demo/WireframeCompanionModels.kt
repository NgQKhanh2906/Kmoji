package com.kmoji.keyboard.ui.demo

import androidx.compose.runtime.Immutable
import com.kmoji.keyboard.ui.components.PackDownloadUiState

internal const val MAX_PACK_NAME_LENGTH = 40
internal const val MIN_IME_DRAWER_HEIGHT_DP = 260
internal const val MAX_IME_DRAWER_HEIGHT_DP = 340
internal const val MIN_HYPEROS_MARGIN_DP = 0
internal const val MAX_HYPEROS_MARGIN_DP = 12

@Immutable
internal data class DemoSettingsState(
    val themeMode: String = "Hệ thống",
    val imeDrawerHeightDp: Int = 300,
    val hyperOsMarginDp: Int = 3,
    val autoReturnToGboard: Boolean = false,
    val clipboardManagerEnabled: Boolean = true,
    val cacheSizeLabel: String = "18.4 MB",
    val cacheClearedNotice: Boolean = false
)

@Immutable
internal data class DemoOnboardingState(
    val currentStep: Int = 1,
    val imeEnabled: Boolean = false,
    val defaultImePicked: Boolean = false,
    val testInputText: String = "",
    val autostartCompleted: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val edgeMarginChecked: Boolean = false
)

@Immutable
internal data class CatalogScreenState(
    val screenState: DemoScreenState,
    val categories: List<String>,
    val selectedCategory: String,
    val searchQuery: String,
    val packs: List<DemoPackDetail>
)

@Immutable
internal data class CatalogScreenCallbacks(
    val onSelectScreenState: (DemoScreenState) -> Unit,
    val onSelectCategory: (String) -> Unit,
    val onSearchQueryChange: (String) -> Unit,
    val onOpenPackDetail: (String) -> Unit,
    val onToggleDownload: (String) -> Unit,
    val onResetFilters: () -> Unit
)

@Immutable
internal data class MyPacksScreenCallbacks(
    val onOpenPackEditor: (String) -> Unit,
    val onMoveUp: (Int) -> Unit,
    val onMoveDown: (Int) -> Unit,
    val onToggleVisibility: (String, Boolean) -> Unit,
    val onCreateCustomPack: (String) -> Unit
)

@Immutable
internal data class PackEditorCallbacks(
    val onRenamePack: (String, String) -> Unit,
    val onUpdateStickerTags: (String, String, List<String>) -> Unit,
    val onMoveStickerToOtherPack: (String, String) -> Unit,
    val onDeleteSticker: (String, String) -> Unit
)

@Immutable
internal data class SettingsScreenCallbacks(
    val onSelectThemeMode: (String) -> Unit,
    val onImeHeightChange: (Int) -> Unit,
    val onMarginChange: (Int) -> Unit,
    val onAutoReturnChange: (Boolean) -> Unit,
    val onClipboardToggle: (Boolean) -> Unit,
    val onClearCache: () -> Unit,
    val onOpenOnboarding: () -> Unit
)

internal fun togglePackDownloadState(
    packs: List<DemoPackDetail>,
    packId: String
): List<DemoPackDetail> = packs.map { detail ->
    if (detail.pack.packId != packId) {
        detail
    } else {
        val nextState = when (detail.pack.downloadState) {
            is PackDownloadUiState.NotDownloaded -> PackDownloadUiState.Downloading(65)
            is PackDownloadUiState.Downloading -> PackDownloadUiState.Downloaded
            is PackDownloadUiState.UpdateAvailable -> PackDownloadUiState.Downloaded
            is PackDownloadUiState.Downloaded -> PackDownloadUiState.NotDownloaded
        }
        detail.copy(pack = detail.pack.copy(downloadState = nextState))
    }
}

internal fun deletePackDownloadState(
    packs: List<DemoPackDetail>,
    packId: String
): List<DemoPackDetail> = packs.map { detail ->
    if (detail.pack.packId == packId) {
        detail.copy(pack = detail.pack.copy(downloadState = PackDownloadUiState.NotDownloaded))
    } else {
        detail
    }
}

internal fun movePackInList(
    packs: List<DemoPackDetail>,
    index: Int,
    delta: Int
): List<DemoPackDetail> {
    val targetIndex = index + delta
    if (index !in packs.indices || targetIndex !in packs.indices) {
        return packs
    }
    val mutable = packs.toMutableList()
    val moved = mutable.removeAt(index)
    mutable.add(targetIndex, moved)
    return mutable
}

internal fun updatePackVisibility(
    packs: List<DemoPackDetail>,
    packId: String,
    visible: Boolean
): List<DemoPackDetail> = packs.map { detail ->
    if (detail.pack.packId == packId) detail.copy(isVisibleOnIme = visible) else detail
}

internal fun renamePackInList(
    packs: List<DemoPackDetail>,
    packId: String,
    rawName: String
): List<DemoPackDetail> {
    val cleaned = rawName.trim().take(MAX_PACK_NAME_LENGTH)
    if (cleaned.isEmpty()) return packs
    return packs.map { detail ->
        if (detail.pack.packId == packId) {
            detail.copy(pack = detail.pack.copy(title = cleaned))
        } else {
            detail
        }
    }
}

internal fun updateStickerTagsInPacks(
    packs: List<DemoPackDetail>,
    packId: String,
    stickerId: String,
    newTags: List<String>
): List<DemoPackDetail> = packs.map { detail ->
    if (detail.pack.packId != packId) {
        detail
    } else {
        val updatedStickers = detail.stickers.map { sticker ->
            if (sticker.id == stickerId) sticker.copy(tags = newTags) else sticker
        }
        detail.copy(stickers = updatedStickers)
    }
}

internal fun deleteStickerInPacks(
    packs: List<DemoPackDetail>,
    packId: String,
    stickerId: String
): List<DemoPackDetail> = packs.map { detail ->
    if (detail.pack.packId != packId) {
        detail
    } else {
        val updated = detail.stickers.filterNot { it.id == stickerId }
        detail.copy(
            pack = detail.pack.copy(stickerCount = updated.size),
            stickers = updated
        )
    }
}

internal fun moveStickerToNextPack(
    packs: List<DemoPackDetail>,
    sourcePackId: String,
    stickerId: String
): List<DemoPackDetail> {
    if (packs.size < 2) return packs
    val sourceIndex = packs.indexOfFirst { it.pack.packId == sourcePackId }
    if (sourceIndex < 0) return packs
    val sticker = packs[sourceIndex].stickers.firstOrNull { it.id == stickerId } ?: return packs
    val targetIndex = (sourceIndex + 1) % packs.size
    return packs.mapIndexed { idx, detail ->
        when (idx) {
            sourceIndex -> {
                val remaining = detail.stickers.filterNot { it.id == stickerId }
                detail.copy(
                    pack = detail.pack.copy(stickerCount = remaining.size),
                    stickers = remaining
                )
            }
            targetIndex -> {
                val added = detail.stickers + sticker
                detail.copy(
                    pack = detail.pack.copy(stickerCount = added.size),
                    stickers = added
                )
            }
            else -> detail
        }
    }
}
