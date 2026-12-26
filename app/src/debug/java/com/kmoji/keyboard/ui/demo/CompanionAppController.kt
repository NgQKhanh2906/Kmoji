package com.kmoji.keyboard.ui.demo

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kmoji.keyboard.ui.components.CatalogPackUiModel
import com.kmoji.keyboard.ui.components.PackDownloadUiState

@Stable
internal class CompanionAppController(
    private val initialRoute: CompanionRoute,
    darkTheme: Boolean,
    private val onToggleTheme: (() -> Unit)?,
    private val onBackToHub: (() -> Unit)?
) {
    private var currentDarkTheme: Boolean = darkTheme

    var route by mutableStateOf(initialRoute)
    var screenState by mutableStateOf(DemoScreenState.CONTENT)
    var selectedCategory by mutableStateOf(DemoFixtures.catalogCategories.first())
    var searchQuery by mutableStateOf("")
    var catalogPacks by mutableStateOf(DemoFixtures.catalogPacks)
    var myPacks by mutableStateOf(DemoFixtures.myPacks)
    var selectedCatalogPackId by mutableStateOf(DemoFixtures.catalogPacks.first().pack.packId)
    var selectedMyPackId by mutableStateOf(DemoFixtures.myPacks.first().pack.packId)
    var settingsState by mutableStateOf(
        DemoSettingsState(themeMode = if (darkTheme) "Tối AMOLED" else "Sáng")
    )

    val isTopLevelTab: Boolean
        get() = route == CompanionRoute.CATALOG ||
            route == CompanionRoute.MY_PACKS ||
            route == CompanionRoute.SETTINGS

    val showStudioFab: Boolean
        get() = route == CompanionRoute.CATALOG || route == CompanionRoute.MY_PACKS

    val currentCatalogPack: DemoPackDetail
        get() = catalogPacks.firstOrNull { it.pack.packId == selectedCatalogPackId } ?: catalogPacks.first()

    val currentMyPack: DemoPackDetail
        get() = myPacks.firstOrNull { it.pack.packId == selectedMyPackId } ?: myPacks.first()

    fun syncDarkTheme(darkTheme: Boolean) {
        currentDarkTheme = darkTheme
    }

    fun navigateBack() {
        route = when (route) {
            CompanionRoute.PACK_DETAIL -> CompanionRoute.CATALOG
            CompanionRoute.PACK_EDITOR -> CompanionRoute.MY_PACKS
            CompanionRoute.ONBOARDING -> {
                if (initialRoute == CompanionRoute.ONBOARDING && onBackToHub != null) {
                    onBackToHub.invoke()
                    route
                } else {
                    CompanionRoute.SETTINGS
                }
            }
            else -> {
                onBackToHub?.invoke()
                route
            }
        }
    }

    fun catalogState(): CatalogScreenState = CatalogScreenState(
        screenState = screenState,
        categories = DemoFixtures.catalogCategories,
        selectedCategory = selectedCategory,
        searchQuery = searchQuery,
        packs = catalogPacks
    )

    fun catalogCallbacks(): CatalogScreenCallbacks = CatalogScreenCallbacks(
        onSelectScreenState = { screenState = it },
        onSelectCategory = { selectedCategory = it },
        onSearchQueryChange = { searchQuery = it },
        onOpenPackDetail = { id ->
            selectedCatalogPackId = id
            route = CompanionRoute.PACK_DETAIL
        },
        onToggleDownload = { id -> catalogPacks = togglePackDownloadState(catalogPacks, id) },
        onResetFilters = {
            selectedCategory = DemoFixtures.catalogCategories.first()
            searchQuery = ""
        }
    )

    fun myPacksCallbacks(): MyPacksScreenCallbacks = MyPacksScreenCallbacks(
        onOpenPackEditor = { id ->
            selectedMyPackId = id
            route = CompanionRoute.PACK_EDITOR
        },
        onMoveUp = { idx -> myPacks = movePackInList(myPacks, idx, -1) },
        onMoveDown = { idx -> myPacks = movePackInList(myPacks, idx, 1) },
        onToggleVisibility = { id, visible -> myPacks = updatePackVisibility(myPacks, id, visible) },
        onCreateCustomPack = { name -> myPacks = appendDemoCustomPack(myPacks, name) }
    )

    fun packEditorCallbacks(): PackEditorCallbacks = PackEditorCallbacks(
        onRenamePack = { id, name -> myPacks = renamePackInList(myPacks, id, name) },
        onUpdateStickerTags = { packId, stickerId, tags ->
            myPacks = updateStickerTagsInPacks(myPacks, packId, stickerId, tags)
        },
        onMoveStickerToOtherPack = { packId, stickerId ->
            myPacks = moveStickerToNextPack(myPacks, packId, stickerId)
        },
        onDeleteSticker = { packId, stickerId ->
            myPacks = deleteStickerInPacks(myPacks, packId, stickerId)
        }
    )

    fun settingsCallbacks(): SettingsScreenCallbacks = SettingsScreenCallbacks(
        onSelectThemeMode = { mode ->
            settingsState = settingsState.copy(themeMode = mode)
            val needsToggle = (mode == "Tối AMOLED" && !currentDarkTheme) ||
                (mode == "Sáng" && currentDarkTheme)
            if (needsToggle) {
                onToggleTheme?.invoke()
            }
        },
        onImeHeightChange = { h -> settingsState = settingsState.copy(imeDrawerHeightDp = h) },
        onMarginChange = { m -> settingsState = settingsState.copy(hyperOsMarginDp = m) },
        onAutoReturnChange = { on -> settingsState = settingsState.copy(autoReturnToGboard = on) },
        onClipboardToggle = { on -> settingsState = settingsState.copy(clipboardManagerEnabled = on) },
        onClearCache = { settingsState = settingsState.copy(cacheSizeLabel = "0 MB", cacheClearedNotice = true) },
        onOpenOnboarding = { route = CompanionRoute.ONBOARDING }
    )
}

private fun appendDemoCustomPack(
    existing: List<DemoPackDetail>,
    rawName: String
): List<DemoPackDetail> {
    val cleaned = rawName.trim().take(MAX_PACK_NAME_LENGTH)
    if (cleaned.isEmpty()) return existing
    val newPackId = "custom_pack_${existing.size + 1}"
    val sampleSticker = DemoFixtures.studioSampleStickers.first()
    val newDetail = DemoPackDetail(
        pack = CatalogPackUiModel(
            packId = newPackId,
            title = cleaned,
            category = "Bộ cá nhân",
            author = "Tự tạo từ Studio",
            license = "Cá nhân",
            stickerCount = 1,
            sizeText = "0.1 MB",
            previewModels = listOf(sampleSticker.assetUri),
            downloadState = PackDownloadUiState.Downloaded
        ),
        description = "Bộ sticker cá nhân mới tạo trong bản mẫu.",
        stickers = listOf(sampleSticker.copy(id = "${newPackId}_s1")),
        isCustom = true,
        isVisibleOnIme = true
    )
    return listOf(newDetail) + existing
}
