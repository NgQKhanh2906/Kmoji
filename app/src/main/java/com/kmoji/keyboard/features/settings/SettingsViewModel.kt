@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.features.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.entity.QuickPhraseEntity
import com.kmoji.keyboard.data.repository.UtilityRepository
import com.kmoji.keyboard.di.AppContainer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val BYTES_PER_KILOBYTE = 1024L
private const val BYTES_PER_MEGABYTE = 1024L * 1024L

enum class ThemeModeOption(
    val storageValue: String,
    val label: String
) {
    SYSTEM(storageValue = SettingsViewModel.THEME_SYSTEM, label = "Hệ thống"),
    LIGHT(storageValue = SettingsViewModel.THEME_LIGHT, label = "Sáng"),
    DARK_AMOLED(storageValue = SettingsViewModel.THEME_DARK, label = "Tối AMOLED")
}

@Immutable
data class SettingsUiState(
    val themeMode: String = KmojiPreferences.DEFAULT_THEME_MODE,
    val imeDrawerHeightDp: Int = KmojiPreferences.DEFAULT_DRAWER_HEIGHT_DP,
    val horizontalMarginDp: Int = KmojiPreferences.DEFAULT_HORIZONTAL_MARGIN_DP,
    val autoReturnPreviousIme: Boolean = false,
    val enableClipboardMonitor: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val redmiChecklistAcknowledged: Boolean = false,
    val gifCacheBytes: Long = 0L,
    val pngCacheBytes: Long = 0L,
    val totalCacheBytes: Long = 0L,
    val cacheClearedNotice: Boolean = false,
    val quickPhrases: List<QuickPhraseEntity> = emptyList(),
    val quickPhraseError: String? = null
)

class SettingsViewModel(
    private val preferences: KmojiPreferences,
    private val gifCacheStore: GifCacheStore,
    private val pngCacheStore: PngCacheStore,
    private val utilityRepository: UtilityRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val overrideScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope
        get() = overrideScope ?: viewModelScope

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        observePreferences()
        observeQuickPhrases()
        refreshCacheSize()
    }

    fun setThemeMode(mode: String) {
        val normalized = normalizeThemeModeInput(mode)
        scope.launch {
            preferences.setThemeMode(normalized)
        }
    }

    fun setDrawerHeightDp(dp: Int) {
        scope.launch {
            preferences.setDrawerHeightDp(dp)
        }
    }

    fun setHorizontalMarginDp(dp: Int) {
        scope.launch {
            preferences.setHorizontalMarginDp(dp)
        }
    }

    fun setAutoReturnPreviousIme(enabled: Boolean) {
        scope.launch {
            preferences.setAutoReturnPreviousIme(enabled)
        }
    }

    fun setClipboardMonitorEnabled(enabled: Boolean) {
        scope.launch {
            preferences.setClipboardMonitorEnabled(enabled)
        }
    }

    fun markOnboardingCompleted(done: Boolean = true) {
        scope.launch {
            preferences.markOnboardingCompleted(done)
        }
    }

    fun markRedmiChecklistAcknowledged(done: Boolean = true) {
        scope.launch {
            preferences.markRedmiChecklistAcknowledged(done)
        }
    }

    fun refreshCacheSize() {
        scope.launch {
            val (gifBytes, pngBytes) = withContext(ioDispatcher) {
                gifCacheStore.totalSizeBytes().coerceAtLeast(0L) to
                    pngCacheStore.totalSizeBytes().coerceAtLeast(0L)
            }
            _uiState.update { current ->
                current.copy(
                    gifCacheBytes = gifBytes,
                    pngCacheBytes = pngBytes,
                    totalCacheBytes = gifBytes + pngBytes
                )
            }
        }
    }

    fun clearMediaCaches() {
        scope.launch {
            val (gifBytes, pngBytes) = withContext(ioDispatcher) {
                gifCacheStore.clearAll()
                pngCacheStore.clearAll()
                gifCacheStore.totalSizeBytes().coerceAtLeast(0L) to
                    pngCacheStore.totalSizeBytes().coerceAtLeast(0L)
            }
            _uiState.update { current ->
                current.copy(
                    gifCacheBytes = gifBytes,
                    pngCacheBytes = pngBytes,
                    totalCacheBytes = gifBytes + pngBytes,
                    cacheClearedNotice = true
                )
            }
        }
    }

    fun dismissCacheClearedNotice() {
        _uiState.update { it.copy(cacheClearedNotice = false) }
    }

    fun addQuickPhrase(label: String, content: String) {
        val validationError = validateQuickPhraseInput(label, content)
        if (validationError != null) {
            _uiState.update { it.copy(quickPhraseError = validationError) }
            return
        }
        scope.launch {
            val result = utilityRepository.addQuickPhrase(label = label, content = content)
            val error = result.exceptionOrNull()?.let(::mapQuickPhraseError)
            _uiState.update { it.copy(quickPhraseError = error) }
        }
    }

    fun updateQuickPhrase(
        id: Long,
        label: String,
        content: String,
        sortOrder: Int
    ) {
        val validationError = validateQuickPhraseInput(label, content)
        if (validationError != null) {
            _uiState.update { it.copy(quickPhraseError = validationError) }
            return
        }
        scope.launch {
            val result = utilityRepository.updateQuickPhrase(
                id = id,
                label = label,
                content = content,
                sortOrder = sortOrder
            )
            val error = result.exceptionOrNull()?.let(::mapQuickPhraseError)
            _uiState.update { it.copy(quickPhraseError = error) }
        }
    }

    fun deleteQuickPhrase(id: Long) {
        scope.launch {
            utilityRepository.deleteQuickPhrase(id)
            _uiState.update { it.copy(quickPhraseError = null) }
        }
    }

    fun clearQuickPhraseError() {
        _uiState.update { it.copy(quickPhraseError = null) }
    }

    private fun observePreferences() {
        scope.launch {
            preferences.prefsFlow.collect { prefs ->
                _uiState.update { current ->
                    current.copy(
                        themeMode = prefs.themeMode,
                        imeDrawerHeightDp = prefs.imeDrawerHeightDp,
                        horizontalMarginDp = prefs.horizontalMarginDp,
                        autoReturnPreviousIme = prefs.autoReturnPreviousIme,
                        enableClipboardMonitor = prefs.enableClipboardMonitor,
                        onboardingCompleted = prefs.onboardingCompleted,
                        redmiChecklistAcknowledged = prefs.redmiChecklistAcknowledged
                    )
                }
            }
        }
    }

    private fun observeQuickPhrases() {
        scope.launch {
            utilityRepository.observeQuickPhrases().collect { phrases ->
                _uiState.update { it.copy(quickPhrases = phrases) }
            }
        }
    }

    private fun normalizeThemeModeInput(raw: String): String {
        val normalized = raw.trim().uppercase(Locale.ROOT)
        return when (normalized) {
            THEME_LIGHT, "SÁNG" -> THEME_LIGHT
            THEME_DARK, "AMOLED", "DARK_AMOLED", "TỐI AMOLED" -> THEME_DARK
            else -> THEME_SYSTEM
        }
    }

    private fun mapQuickPhraseError(throwable: Throwable): String {
        return when (throwable) {
            is NoSuchElementException -> "Không tìm thấy mẫu câu cần chỉnh sửa."
            is IllegalArgumentException -> throwable.message ?: "Dữ liệu mẫu câu không hợp lệ."
            else -> "Không thể lưu mẫu câu. Vui lòng thử lại."
        }
    }

    companion object {
        const val THEME_SYSTEM = "SYSTEM"
        const val THEME_LIGHT = "LIGHT"
        const val THEME_DARK = "DARK"

        fun validateQuickPhraseInput(label: String, content: String): String? {
            val cleanLabel = label.trim()
            val cleanContent = content.trim()
            return when {
                cleanLabel.isEmpty() -> "Nhãn mẫu câu không được để trống."
                cleanLabel.length > UtilityRepository.MAX_QUICK_PHRASE_LABEL_LENGTH ->
                    "Nhãn tối đa ${UtilityRepository.MAX_QUICK_PHRASE_LABEL_LENGTH} ký tự."
                cleanContent.isEmpty() -> "Nội dung mẫu câu không được để trống."
                cleanContent.length > UtilityRepository.MAX_QUICK_PHRASE_CONTENT_LENGTH ->
                    "Nội dung tối đa ${UtilityRepository.MAX_QUICK_PHRASE_CONTENT_LENGTH} ký tự."
                else -> null
            }
        }

        fun factory(appContainer: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    preferences = appContainer.preferences,
                    gifCacheStore = appContainer.gifCacheStore,
                    pngCacheStore = appContainer.pngCacheStore,
                    utilityRepository = appContainer.utilityRepository
                )
            }
        }
    }
}

internal fun formatCacheSize(sizeBytes: Long): String {
    val safeBytes = sizeBytes.coerceAtLeast(0L)
    return when {
        safeBytes == 0L -> "0 B"
        safeBytes < BYTES_PER_KILOBYTE -> "$safeBytes B"
        safeBytes < BYTES_PER_MEGABYTE ->
            String.format(Locale.US, "%.1f KB", safeBytes.toDouble() / BYTES_PER_KILOBYTE)
        else ->
            String.format(Locale.US, "%.1f MB", safeBytes.toDouble() / BYTES_PER_MEGABYTE)
    }
}
