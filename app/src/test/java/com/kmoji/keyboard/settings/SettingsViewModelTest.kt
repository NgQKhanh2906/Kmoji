@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.data.local.KmojiPreferencesData
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.repository.UtilityRepository
import com.kmoji.keyboard.features.onboarding.OnboardingImeHelper
import com.kmoji.keyboard.features.onboarding.RedmiSettingsLauncher
import com.kmoji.keyboard.features.settings.SettingsUiState
import com.kmoji.keyboard.features.settings.SettingsViewModel
import com.kmoji.keyboard.features.settings.formatCacheSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var database: KmojiDatabase
    private lateinit var preferences: KmojiPreferences
    private lateinit var gifCacheStore: GifCacheStore
    private lateinit var pngCacheStore: PngCacheStore
    private lateinit var utilityRepository: UtilityRepository
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var viewModelScope: CoroutineScope
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        database = KmojiDatabase.createInMemory(context)
        dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { tempFolder.newFile("settings_test.preferences_pb") }
        )
        preferences = KmojiPreferences(dataStore)
        gifCacheStore = GifCacheStore(cacheDir = tempFolder.newFolder("gif_cache"))
        pngCacheStore = PngCacheStore(cacheDir = tempFolder.newFolder("png_cache"))
        utilityRepository = UtilityRepository(
            context = context,
            database = database,
            stickerFileStore = StickerFileStore(context),
            ioDispatcher = Dispatchers.Unconfined
        )
        viewModel = SettingsViewModel(
            preferences = preferences,
            gifCacheStore = gifCacheStore,
            pngCacheStore = pngCacheStore,
            utilityRepository = utilityRepository,
            ioDispatcher = Dispatchers.Unconfined,
            overrideScope = viewModelScope
        )
    }

    @After
    fun tearDown() {
        viewModelScope.cancel()
        dataStoreScope.cancel()
        gifCacheStore.clearAll()
        pngCacheStore.clearAll()
        database.close()
    }

    @Test
    fun initialStateReflectsDefaultPreferencesAndZeroCache() = runBlocking {
        val state = waitForState { it.themeMode == KmojiPreferencesData().themeMode }
        assertThat(state.themeMode).isEqualTo(KmojiPreferences.DEFAULT_THEME_MODE)
        assertThat(state.imeDrawerHeightDp).isEqualTo(KmojiPreferences.DEFAULT_DRAWER_HEIGHT_DP)
        assertThat(state.horizontalMarginDp).isEqualTo(KmojiPreferences.DEFAULT_HORIZONTAL_MARGIN_DP)
        assertThat(state.autoReturnPreviousIme).isFalse()
        assertThat(state.enableClipboardMonitor).isTrue()
        assertThat(state.onboardingCompleted).isFalse()
        assertThat(state.redmiChecklistAcknowledged).isFalse()
        assertThat(state.totalCacheBytes).isEqualTo(0L)
    }

    @Test
    fun preferenceChangesPersistThemeHeightMarginAutoReturnAndFlags() = runBlocking {
        viewModel.setThemeMode("AMOLED")
        waitForState { it.themeMode == SettingsViewModel.THEME_DARK }

        viewModel.setThemeMode("LIGHT")
        waitForState { it.themeMode == SettingsViewModel.THEME_LIGHT }

        viewModel.setThemeMode("SYSTEM")
        waitForState { it.themeMode == SettingsViewModel.THEME_SYSTEM }

        viewModel.setDrawerHeightDp(320)
        waitForState { it.imeDrawerHeightDp == 320 }
        viewModel.setDrawerHeightDp(180)
        waitForState { it.imeDrawerHeightDp == KmojiPreferences.MIN_DRAWER_HEIGHT_DP }
        viewModel.setDrawerHeightDp(500)
        waitForState { it.imeDrawerHeightDp == KmojiPreferences.MAX_DRAWER_HEIGHT_DP }

        viewModel.setHorizontalMarginDp(8)
        waitForState { it.horizontalMarginDp == 8 }
        viewModel.setHorizontalMarginDp(-4)
        waitForState { it.horizontalMarginDp == KmojiPreferences.MIN_HORIZONTAL_MARGIN_DP }
        viewModel.setHorizontalMarginDp(42)
        waitForState { it.horizontalMarginDp == KmojiPreferences.MAX_HORIZONTAL_MARGIN_DP }

        viewModel.setAutoReturnPreviousIme(true)
        viewModel.setClipboardMonitorEnabled(false)
        viewModel.markOnboardingCompleted(true)
        viewModel.markRedmiChecklistAcknowledged(true)

        val updated = waitForState {
            it.autoReturnPreviousIme &&
                !it.enableClipboardMonitor &&
                it.onboardingCompleted &&
                it.redmiChecklistAcknowledged
        }
        assertThat(updated.themeMode).isEqualTo(SettingsViewModel.THEME_SYSTEM)
        assertThat(updated.imeDrawerHeightDp).isEqualTo(KmojiPreferences.MAX_DRAWER_HEIGHT_DP)
        assertThat(updated.horizontalMarginDp).isEqualTo(KmojiPreferences.MAX_HORIZONTAL_MARGIN_DP)
    }

    @Test
    fun clearMediaCachesResetsCombinedGifAndPngCacheSizeToZero() = runBlocking {
        gifCacheStore.put("aa11", ByteArray(2_048) { 1 })
        pngCacheStore.put("bb22", ByteArray(4_096) { 2 })

        viewModel.refreshCacheSize()
        val populated = waitForState { it.totalCacheBytes == 6_144L }
        assertThat(populated.gifCacheBytes).isEqualTo(2_048L)
        assertThat(populated.pngCacheBytes).isEqualTo(4_096L)
        assertThat(populated.totalCacheBytes).isEqualTo(6_144L)

        viewModel.clearMediaCaches()
        val cleared = waitForState { it.totalCacheBytes == 0L && it.cacheClearedNotice }
        assertThat(cleared.gifCacheBytes).isEqualTo(0L)
        assertThat(cleared.pngCacheBytes).isEqualTo(0L)
        assertThat(cleared.totalCacheBytes).isEqualTo(0L)
        assertThat(gifCacheStore.totalSizeBytes()).isEqualTo(0L)
        assertThat(pngCacheStore.totalSizeBytes()).isEqualTo(0L)

        viewModel.dismissCacheClearedNotice()
        assertThat(viewModel.uiState.value.cacheClearedNotice).isFalse()
    }

    @Test
    fun quickPhraseCrudAndValidationWorkEndToEnd() = runBlocking {
        viewModel.addQuickPhrase("   ", "Nội dung hợp lệ")
        assertThat(viewModel.uiState.value.quickPhraseError).isNotNull()

        viewModel.addQuickPhrase("a".repeat(25), "Nội dung hợp lệ")
        assertThat(viewModel.uiState.value.quickPhraseError).isNotNull()

        viewModel.addQuickPhrase("Chào buổi sáng", "   ")
        assertThat(viewModel.uiState.value.quickPhraseError).isNotNull()

        viewModel.addQuickPhrase("Dài", "x".repeat(501))
        assertThat(viewModel.uiState.value.quickPhraseError).isNotNull()

        viewModel.clearQuickPhraseError()
        assertThat(viewModel.uiState.value.quickPhraseError).isNull()

        viewModel.addQuickPhrase("Chào", "Chào bạn, chúc ngày mới tốt lành!")
        val addedState = waitForState { it.quickPhrases.size == 1 }
        val phrase = addedState.quickPhrases.first()
        assertThat(phrase.label).isEqualTo("Chào")
        assertThat(phrase.content).isEqualTo("Chào bạn, chúc ngày mới tốt lành!")

        viewModel.updateQuickPhrase(
            id = phrase.id,
            label = "Cảm ơn",
            content = "Cảm ơn bạn rất nhiều!",
            sortOrder = phrase.sortOrder
        )
        val updatedState = waitForState {
            it.quickPhrases.firstOrNull()?.label == "Cảm ơn"
        }
        assertThat(updatedState.quickPhrases.first().content).isEqualTo("Cảm ơn bạn rất nhiều!")

        viewModel.deleteQuickPhrase(phrase.id)
        val deletedState = waitForState { it.quickPhrases.isEmpty() }
        assertThat(deletedState.quickPhrases).isEmpty()
    }

    @Test
    fun redmiSettingsLauncherSafelyCatchesExceptionsAndFallsBackToAppDetails() {
        val detailsIntent = RedmiSettingsLauncher.createAppDetailsIntent(context)
        assertThat(detailsIntent.action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        assertThat(detailsIntent.data?.schemeSpecificPart).isEqualTo(context.packageName)

        val throwingContext = object : ContextWrapper(context) {
            override fun startActivity(intent: Intent?) {
                throw ActivityNotFoundException("Not available")
            }
        }
        val securityThrowingContext = object : ContextWrapper(context) {
            override fun startActivity(intent: Intent?) {
                throw SecurityException("Permission denied")
            }
        }
        assertThat(RedmiSettingsLauncher.launchSafely(throwingContext, detailsIntent)).isFalse()
        assertThat(RedmiSettingsLauncher.launchSafely(securityThrowingContext, detailsIntent))
            .isFalse()

        var attemptedCount = 0
        val launched = RedmiSettingsLauncher.launchFirstAvailable(
            context = context,
            candidates = listOf(Intent("custom.first"), detailsIntent),
            launcher = { _, intent ->
                attemptedCount += 1
                intent.action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            }
        )
        assertThat(launched).isTrue()
        assertThat(attemptedCount).isEqualTo(2)
    }

    @Test
    fun onboardingImeHelperHandlesFallbackAndDefaultStateSafely() {
        val throwingContext = object : ContextWrapper(context) {
            override fun startActivity(intent: Intent?) {
                throw ActivityNotFoundException("Unavailable")
            }
        }
        assertThat(OnboardingImeHelper.openInputMethodSettings(throwingContext)).isFalse()
        assertThat(OnboardingImeHelper.isKmojiImeEnabled(context)).isFalse()
        assertThat(OnboardingImeHelper.isKmojiImeSelected(context)).isFalse()
    }

    @Test
    fun formatCacheSizeFormatsBytesKilobytesAndMegabytes() {
        assertThat(formatCacheSize(-10L)).isEqualTo("0 B")
        assertThat(formatCacheSize(0L)).isEqualTo("0 B")
        assertThat(formatCacheSize(512L)).isEqualTo("512 B")
        assertThat(formatCacheSize(2_048L)).isEqualTo("2.0 KB")
        assertThat(formatCacheSize(2L * 1024L * 1024L)).isEqualTo("2.0 MB")
    }

    private suspend fun waitForState(
        predicate: (SettingsUiState) -> Boolean
    ): SettingsUiState = withTimeout(STATE_TIMEOUT_MS) {
        viewModel.uiState.first(predicate)
    }

    private companion object {
        const val STATE_TIMEOUT_MS = 3_000L
    }
}
