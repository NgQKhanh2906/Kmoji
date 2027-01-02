@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.ime.drawer

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.data.local.entity.ClipboardItemEntity
import com.kmoji.keyboard.data.local.entity.KaomojiRecentEntity
import com.kmoji.keyboard.data.local.entity.QuickPhraseEntity
import com.kmoji.keyboard.data.repository.UtilityRepository
import com.kmoji.keyboard.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class KaomojiCategoryGroup(
    val key: String,
    val label: String,
    val items: List<String>,
    val isEmojiGrid: Boolean = false
)

@Immutable
data class UtilityPanelsUiState(
    val kaomojiCategories: List<KaomojiCategoryGroup> = emptyList(),
    val selectedCategoryKey: String = UtilityPanelsViewModel.CATEGORY_EMOJI,
    val clipboardItems: List<ClipboardItemEntity> = emptyList(),
    val clipboardMonitoringEnabled: Boolean = true,
    val clipboardErrorMessage: String? = null,
    val quickPhrases: List<QuickPhraseEntity> = emptyList()
)

private data class InternalUtilityData(
    val catalog: Map<String, List<String>> = emptyMap(),
    val recents: List<KaomojiRecentEntity> = emptyList(),
    val selectedCategoryKey: String = UtilityPanelsViewModel.CATEGORY_EMOJI,
    val clipboardItems: List<ClipboardItemEntity> = emptyList(),
    val clipboardMonitoringEnabled: Boolean = true,
    val clipboardErrorMessage: String? = null,
    val quickPhrases: List<QuickPhraseEntity> = emptyList()
)

/**
 * Manages Emoji/Kaomoji catalog & recents, Clipboard history CRUD with 20-pin limit messaging,
 * and Quick Phrases inside the companion IME drawer.
 */
class UtilityPanelsViewModel(
    private val utilityRepository: UtilityRepository,
    private val preferences: KmojiPreferences,
    private val overrideScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope
        get() = overrideScope ?: viewModelScope

    private val internalState = MutableStateFlow(InternalUtilityData())
    private val _uiState = MutableStateFlow(buildUiState(InternalUtilityData()))
    val uiState: StateFlow<UtilityPanelsUiState> = _uiState.asStateFlow()

    init {
        loadCatalog()
        observeRecents()
        observeClipboard()
        observeQuickPhrases()
        observePreferences()
    }

    fun selectKaomojiCategory(categoryKey: String) {
        updateState { it.copy(selectedCategoryKey = categoryKey) }
    }

    fun onKaomojiSelected(
        text: String,
        category: String,
        commitText: (String) -> Boolean
    ): Boolean {
        if (text.isEmpty()) {
            return false
        }
        val committed = commitText(text)
        if (committed) {
            scope.launch {
                val safeCategory = if (category == CATEGORY_RECENT) {
                    UtilityRepository.DEFAULT_KAOMOJI_CATEGORY
                } else {
                    category
                }
                utilityRepository.recordKaomojiUsage(text, safeCategory)
            }
        }
        return committed
    }

    fun onClipboardItemClick(
        item: ClipboardItemEntity,
        commitText: (String) -> Boolean
    ): Boolean {
        if (item.content.isEmpty()) {
            return false
        }
        return commitText(item.content)
    }

    fun toggleClipboardPin(item: ClipboardItemEntity) {
        updateState { it.copy(clipboardErrorMessage = null) }
        scope.launch {
            val result = utilityRepository.setClipboardPinned(item.id, !item.isPinned)
            if (result.isFailure) {
                val errorText = mapClipboardError(result.exceptionOrNull()?.message)
                updateState { it.copy(clipboardErrorMessage = errorText) }
            }
        }
    }

    fun deleteClipboardItem(id: Long) {
        updateState { it.copy(clipboardErrorMessage = null) }
        scope.launch {
            utilityRepository.deleteClipboardItem(id)
        }
    }

    fun clearUnpinnedClipboard() {
        updateState { it.copy(clipboardErrorMessage = null) }
        scope.launch {
            utilityRepository.clearUnpinnedClipboard()
        }
    }

    fun onQuickPhraseClick(
        phrase: QuickPhraseEntity,
        commitText: (String) -> Boolean
    ): Boolean {
        if (phrase.content.isEmpty()) {
            return false
        }
        return commitText(phrase.content)
    }

    fun dismissClipboardError() {
        updateState { it.copy(clipboardErrorMessage = null) }
    }

    private fun loadCatalog() {
        scope.launch {
            val loaded = utilityRepository.loadKaomojiCatalog()
            updateState { it.copy(catalog = loaded) }
        }
    }

    private fun observeRecents() {
        scope.launch {
            utilityRepository.observeRecentKaomoji(UtilityRepository.MAX_RECENT_KAOMOJI)
                .collect { recents ->
                    updateState { it.copy(recents = recents) }
                }
        }
    }

    private fun observeClipboard() {
        scope.launch {
            utilityRepository.observeClipboardItems().collect { items ->
                updateState { it.copy(clipboardItems = items) }
            }
        }
    }

    private fun observeQuickPhrases() {
        scope.launch {
            utilityRepository.observeQuickPhrases().collect { phrases ->
                updateState { it.copy(quickPhrases = phrases) }
            }
        }
    }

    private fun observePreferences() {
        scope.launch {
            preferences.prefsFlow.collect { prefs ->
                updateState { it.copy(clipboardMonitoringEnabled = prefs.enableClipboardMonitor) }
            }
        }
    }

    private fun updateState(transform: (InternalUtilityData) -> InternalUtilityData) {
        internalState.update(transform)
        _uiState.value = buildUiState(internalState.value)
    }

    private fun buildUiState(data: InternalUtilityData): UtilityPanelsUiState {
        val categories = buildKaomojiCategories(data.catalog, data.recents)
        val validKey = if (categories.any { it.key == data.selectedCategoryKey }) {
            data.selectedCategoryKey
        } else {
            CATEGORY_EMOJI
        }
        return UtilityPanelsUiState(
            kaomojiCategories = categories,
            selectedCategoryKey = validKey,
            clipboardItems = data.clipboardItems,
            clipboardMonitoringEnabled = data.clipboardMonitoringEnabled,
            clipboardErrorMessage = data.clipboardErrorMessage,
            quickPhrases = data.quickPhrases
        )
    }

    private fun buildKaomojiCategories(
        catalog: Map<String, List<String>>,
        recents: List<KaomojiRecentEntity>
    ): List<KaomojiCategoryGroup> {
        val groups = mutableListOf<KaomojiCategoryGroup>()
        if (recents.isNotEmpty()) {
            groups.add(
                KaomojiCategoryGroup(
                    key = CATEGORY_RECENT,
                    label = "Gần đây",
                    items = recents.map { it.kaomojiText }
                )
            )
        }
        groups.add(
            KaomojiCategoryGroup(
                key = CATEGORY_EMOJI,
                label = "Emoji",
                items = CURATED_EMOJIS,
                isEmojiGrid = true
            )
        )
        ORDERED_KAOMOJI_KEYS.forEach { (key, label) ->
            val items = catalog[key].orEmpty()
            if (items.isNotEmpty()) {
                groups.add(KaomojiCategoryGroup(key = key, label = label, items = items))
            }
        }
        return groups
    }

    private fun mapClipboardError(rawMessage: String?): String {
        return if (rawMessage == UtilityRepository.ERROR_CLIPBOARD_PIN_LIMIT) {
            MSG_CLIPBOARD_PIN_LIMIT
        } else {
            MSG_CLIPBOARD_UPDATE_FAILED
        }
    }

    companion object {
        const val CATEGORY_RECENT = "recent"
        const val CATEGORY_EMOJI = "emoji"
        const val MSG_CLIPBOARD_PIN_LIMIT =
            "Đã đạt tối đa 20 mục ghim. Hãy bỏ ghim bớt để thêm mục mới."
        private const val MSG_CLIPBOARD_UPDATE_FAILED =
            "Không thể cập nhật mục Clipboard. Vui lòng thử lại."

        private val ORDERED_KAOMOJI_KEYS = listOf(
            "happy" to "Vui vẻ",
            "sad" to "Buồn",
            "shock" to "Ngạc nhiên",
            "love" to "Yêu thương",
            "decor" to "Trang trí"
        )

        val CURATED_EMOJIS = listOf(
            "\uD83D\uDE00", "\uD83D\uDE02", "\uD83E\uDD23", "\uD83D\uDE0A",
            "\uD83D\uDE0D", "\uD83E\uDD70", "\uD83D\uDE18", "\uD83D\uDE0E",
            "\uD83E\uDD14", "\uD83D\uDE22", "\uD83D\uDE2D", "\uD83D\uDE21",
            "\uD83D\uDE31", "\uD83E\uDD7A", "\uD83D\uDE34", "\uD83E\uDD2F",
            "\uD83D\uDC4D", "\uD83D\uDC4E", "\uD83D\uDC4F", "\uD83D\uDE4F",
            "\uD83D\uDCAA", "\u2764\uFE0F", "\uD83D\uDC95", "\uD83D\uDC94",
            "\uD83D\uDD25", "\u2728", "\uD83C\uDF89", "\uD83D\uDCAF",
            "\u2705", "\u274C", "\u2B50", "\uD83C\uDF1F",
            "\uD83C\uDF39", "\u2615", "\uD83C\uDF5C", "\uD83C\uDF7B"
        )

        fun factory(appContainer: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                UtilityPanelsViewModel(
                    utilityRepository = appContainer.utilityRepository,
                    preferences = appContainer.preferences
                )
            }
        }
    }
}
