package com.kmoji.keyboard.ime.drawer

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import com.kmoji.keyboard.data.repository.StickerRepository
import com.kmoji.keyboard.di.AppContainer
import com.kmoji.keyboard.ime.delivery.FallbackBannerState
import com.kmoji.keyboard.ime.delivery.StickerDeliveryManager
import com.kmoji.keyboard.ime.delivery.StickerDeliveryResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

enum class DrawerModeTab {
    STICKER,
    KAOMOJI,
    CLIPBOARD,
    QUICK_PHRASE
}

sealed interface StickerPackSelection {
    data object Recent : StickerPackSelection
    data object Favorites : StickerPackSelection
    data class Pack(val packId: String) : StickerPackSelection
}

sealed interface StickerDrawerEvent {
    data object ReturnToPreviousIme : StickerDrawerEvent
}

data class StickerDrawerTimingConfig(
    val searchDebounceMs: Long = StickerDrawerViewModel.DEFAULT_SEARCH_DEBOUNCE_MS,
    val fallbackBannerDurationMs: Long = StickerDrawerViewModel.DEFAULT_FALLBACK_BANNER_DURATION_MS,
    val delayProvider: suspend (Long) -> Unit = { durationMs -> delay(durationMs) }
)

@Immutable
data class StickerDrawerUiState(
    val activeTab: DrawerModeTab = DrawerModeTab.STICKER,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val selectedPack: StickerPackSelection = StickerPackSelection.Recent,
    val visiblePacks: List<StickerPackEntity> = emptyList(),
    val recentStickers: List<StickerEntity> = emptyList(),
    val favoriteStickers: List<StickerEntity> = emptyList(),
    val displayedStickers: List<StickerEntity> = emptyList(),
    val fallbackBanner: FallbackBannerState? = null,
    val errorMessage: String? = null,
    val autoReturnPreviousIme: Boolean = false
)

private data class InternalDrawerData(
    val activeTab: DrawerModeTab = DrawerModeTab.STICKER,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val selectedPack: StickerPackSelection = StickerPackSelection.Recent,
    val hasExplicitPackSelection: Boolean = false,
    val visiblePacks: List<StickerPackEntity> = emptyList(),
    val recentStickers: List<StickerEntity> = emptyList(),
    val favoriteStickers: List<StickerEntity> = emptyList(),
    val selectedPackStickers: List<StickerEntity> = emptyList(),
    val searchResults: List<StickerEntity> = emptyList(),
    val fallbackBanner: FallbackBannerState? = null,
    val errorMessage: String? = null,
    val autoReturnPreviousIme: Boolean = false
) {
    val uiState: StickerDrawerUiState
        get() {
            val displayed = if (searchQuery.isNotBlank()) {
                searchResults
            } else {
                when (selectedPack) {
                    StickerPackSelection.Recent -> recentStickers
                    StickerPackSelection.Favorites -> favoriteStickers
                    is StickerPackSelection.Pack -> selectedPackStickers
                }
            }
            return StickerDrawerUiState(
                activeTab = activeTab,
                searchQuery = searchQuery,
                isSearching = isSearching,
                selectedPack = selectedPack,
                visiblePacks = visiblePacks,
                recentStickers = recentStickers,
                favoriteStickers = favoriteStickers,
                displayedStickers = displayed,
                fallbackBanner = fallbackBanner,
                errorMessage = errorMessage,
                autoReturnPreviousIme = autoReturnPreviousIme
            )
        }
}

/**
 * Manages IME drawer tabs, debounced FTS4 Vietnamese sticker search, pack switching,
 * 4-tier sticker delivery, 5-second clipboard fallback banner, and auto-return to previous IME.
 */
class StickerDrawerViewModel(
    private val stickerRepository: StickerRepository,
    private val stickerDeliveryManager: StickerDeliveryManager,
    private val preferences: KmojiPreferences,
    private val timingConfig: StickerDrawerTimingConfig = StickerDrawerTimingConfig(),
    private val overrideScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope
        get() = overrideScope ?: viewModelScope

    private val internalState = MutableStateFlow(InternalDrawerData())
    private val activePackIdFlow = MutableStateFlow<String?>(null)

    private val _uiState = MutableStateFlow(StickerDrawerUiState())
    val uiState: StateFlow<StickerDrawerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<StickerDrawerEvent>(extraBufferCapacity = EVENT_BUFFER_CAPACITY)
    val events: SharedFlow<StickerDrawerEvent> = _events.asSharedFlow()

    private var searchJob: Job? = null
    private var fallbackBannerJob: Job? = null

    init {
        scope.launch {
            preferences.prefsFlow.collect { prefs ->
                updateState { it.copy(autoReturnPreviousIme = prefs.autoReturnPreviousIme) }
            }
        }
        scope.launch {
            stickerRepository.observeRecentStickers().collect { recents ->
                updateState { it.copy(recentStickers = recents) }
            }
        }
        scope.launch {
            stickerRepository.observeFavoriteStickers().collect { favorites ->
                updateState { it.copy(favoriteStickers = favorites) }
            }
        }
        scope.launch {
            activePackIdFlow.collectLatest { packId ->
                if (packId == null) {
                    updateState { it.copy(selectedPackStickers = emptyList()) }
                } else {
                    stickerRepository.observeStickersInPack(packId).collect { stickers ->
                        updateState { it.copy(selectedPackStickers = stickers) }
                    }
                }
            }
        }
        scope.launch {
            stickerRepository.observeVisiblePacks().collect { packs ->
                val updated = updateState { current ->
                    val currentPack = current.selectedPack
                    val resolvedSelection = when {
                        !current.hasExplicitPackSelection && packs.isNotEmpty() ->
                            StickerPackSelection.Pack(packs.first().packId)
                        currentPack is StickerPackSelection.Pack &&
                            packs.none { it.packId == currentPack.packId } ->
                            packs.firstOrNull()?.let { StickerPackSelection.Pack(it.packId) }
                                ?: StickerPackSelection.Recent
                        else -> currentPack
                    }
                    current.copy(visiblePacks = packs, selectedPack = resolvedSelection)
                }
                activePackIdFlow.value = (updated.selectedPack as? StickerPackSelection.Pack)?.packId
            }
        }
    }

    fun selectTab(tab: DrawerModeTab) {
        updateState { it.copy(activeTab = tab) }
    }

    fun selectPack(selection: StickerPackSelection) {
        searchJob?.cancel()
        updateState {
            it.copy(
                activeTab = DrawerModeTab.STICKER,
                selectedPack = selection,
                hasExplicitPackSelection = true,
                searchQuery = "",
                isSearching = false,
                searchResults = emptyList()
            )
        }
        activePackIdFlow.value = (selection as? StickerPackSelection.Pack)?.packId
    }

    fun onSearchQueryChange(rawQuery: String) {
        searchJob?.cancel()
        if (rawQuery.isBlank()) {
            updateState {
                it.copy(
                    searchQuery = rawQuery,
                    isSearching = false,
                    searchResults = emptyList()
                )
            }
            return
        }
        updateState {
            it.copy(
                activeTab = DrawerModeTab.STICKER,
                searchQuery = rawQuery,
                isSearching = true
            )
        }
        searchJob = scope.launch {
            timingConfig.delayProvider(timingConfig.searchDebounceMs)
            if (internalState.value.searchQuery != rawQuery) {
                return@launch
            }
            val matches = stickerRepository.searchStickersFts(rawQuery)
            if (internalState.value.searchQuery != rawQuery) {
                return@launch
            }
            updateState {
                it.copy(
                    searchResults = matches,
                    isSearching = false
                )
            }
        }
    }

    fun onStickerClicked(
        sticker: StickerEntity,
        editorInfo: EditorInfo?,
        inputConnection: InputConnection?
    ) {
        scope.launch {
            when (val result = stickerDeliveryManager.sendSticker(sticker, editorInfo, inputConnection)) {
                is StickerDeliveryResult.DeliveredDirect,
                is StickerDeliveryResult.DeliveredAsGif -> {
                    stickerRepository.recordStickerUsage(sticker.stickerId)
                    fallbackBannerJob?.cancel()
                    updateState { it.copy(fallbackBanner = null, errorMessage = null) }
                    if (internalState.value.autoReturnPreviousIme) {
                        _events.tryEmit(StickerDrawerEvent.ReturnToPreviousIme)
                    }
                }
                is StickerDeliveryResult.CopiedToClipboard -> {
                    stickerRepository.recordStickerUsage(sticker.stickerId)
                    showFallbackBanner(
                        FallbackBannerState(
                            stickerId = sticker.stickerId,
                            shareUri = result.shareUri,
                            targetPackage = result.targetPackage,
                            message = result.reason
                        )
                    )
                }
                is StickerDeliveryResult.SharedViaIntent -> {
                    stickerRepository.recordStickerUsage(sticker.stickerId)
                    fallbackBannerJob?.cancel()
                    updateState { it.copy(fallbackBanner = null, errorMessage = null) }
                    if (internalState.value.autoReturnPreviousIme) {
                        _events.tryEmit(StickerDrawerEvent.ReturnToPreviousIme)
                    }
                }
                is StickerDeliveryResult.Failed -> {
                    updateState { it.copy(errorMessage = result.userMessage) }
                }
            }
        }
    }

    fun triggerQuickShare() {
        val banner = internalState.value.fallbackBanner ?: return
        fallbackBannerJob?.cancel()
        updateState { it.copy(fallbackBanner = null) }
        when (val result = stickerDeliveryManager.sharePreparedUri(banner.shareUri, banner.targetPackage)) {
            is StickerDeliveryResult.SharedViaIntent -> {
                updateState { it.copy(errorMessage = null) }
                if (internalState.value.autoReturnPreviousIme) {
                    _events.tryEmit(StickerDrawerEvent.ReturnToPreviousIme)
                }
            }
            is StickerDeliveryResult.Failed -> {
                updateState { it.copy(errorMessage = result.userMessage) }
            }
            is StickerDeliveryResult.DeliveredDirect,
            is StickerDeliveryResult.DeliveredAsGif,
            is StickerDeliveryResult.CopiedToClipboard -> Unit
        }
    }

    fun dismissFallbackBanner() {
        fallbackBannerJob?.cancel()
        updateState { it.copy(fallbackBanner = null) }
    }

    fun dismissError() {
        updateState { it.copy(errorMessage = null) }
    }

    private fun showFallbackBanner(banner: FallbackBannerState) {
        fallbackBannerJob?.cancel()
        updateState { it.copy(fallbackBanner = banner, errorMessage = null) }
        fallbackBannerJob = scope.launch {
            timingConfig.delayProvider(timingConfig.fallbackBannerDurationMs)
            updateState { current ->
                if (current.fallbackBanner == banner) {
                    current.copy(fallbackBanner = null)
                } else {
                    current
                }
            }
        }
    }

    private fun updateState(transform: (InternalDrawerData) -> InternalDrawerData): InternalDrawerData {
        val updated = internalState.updateAndGet(transform)
        _uiState.value = updated.uiState
        return updated
    }

    companion object {
        const val DEFAULT_SEARCH_DEBOUNCE_MS = 80L
        const val DEFAULT_FALLBACK_BANNER_DURATION_MS = 5_000L
        private const val EVENT_BUFFER_CAPACITY = 4

        fun factory(appContainer: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                StickerDrawerViewModel(
                    stickerRepository = appContainer.stickerRepository,
                    stickerDeliveryManager = appContainer.stickerDeliveryManager,
                    preferences = appContainer.preferences
                )
            }
        }
    }
}
