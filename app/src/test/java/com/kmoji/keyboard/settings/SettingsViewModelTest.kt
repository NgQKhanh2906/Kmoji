@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.data.local.KmojiPreferencesData
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.local.entity.QuickPhraseEntity
import com.kmoji.keyboard.data.repository.UtilityRepository
import com.kmoji.keyboard.features.onboarding.OnboardingCallbacks
import com.kmoji.keyboard.features.onboarding.OnboardingScreenContent
import com.kmoji.keyboard.features.onboarding.RedmiSettingsLauncher
import com.kmoji.keyboard.features.settings.QuickPhraseEditorCallbacks
import com.kmoji.keyboard.features.settings.QuickPhraseEditorScreenContent
import com.kmoji.keyboard.features.settings.SettingsCallbacks
import com.kmoji.keyboard.features.settings.SettingsScreenContent
import com.kmoji.keyboard.features.settings.SettingsUiState
import com.kmoji.keyboard.features.settings.SettingsViewModel
import com.kmoji.keyboard.ime.redmi.XiaomiDeviceDetector
import com.kmoji.keyboard.ui.theme.KmojiTheme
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
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class SettingsViewModelTest {

    @get:Rule
    val composeTestRule = createComposeRule()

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
        assertThat(updated.themeMode).isEqualTo(SettingsViewModel.THEME_LIGHT)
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
    fun settingsScreenRendersControlsLinksAndLicensesDialog() {
        var openedQuickPhrases = false
        var openedOnboarding = false
        var clearedCache = false
        var selectedTheme = ""

        composeTestRule.setContent {
            KmojiTheme(darkTheme = false) {
                SettingsScreenContent(
                    uiState = SettingsUiState(
                        totalCacheBytes = 2_048L,
                        gifCacheBytes = 1_024L,
                        pngCacheBytes = 1_024L
                    ),
                    callbacks = SettingsCallbacks(
                        onSelectThemeMode = { selectedTheme = it },
                        onDrawerHeightChange = {},
                        onHorizontalMarginChange = {},
                        onAutoReturnChange = {},
                        onClipboardMonitorChange = {},
                        onClearCache = { clearedCache = true },
                        onOpenQuickPhraseEditor = { openedQuickPhrases = true },
                        onOpenOnboarding = { openedOnboarding = true }
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag("settings_theme_dark").performClick()
        assertThat(selectedTheme).isEqualTo(SettingsViewModel.THEME_DARK)

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_open_quick_phrases"))
        composeTestRule.onNodeWithTag("settings_open_quick_phrases").performClick()
        assertThat(openedQuickPhrases).isTrue()

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_clear_cache_button"))
        composeTestRule.onNodeWithTag("settings_clear_cache_button").performClick()
        assertThat(clearedCache).isTrue()

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_open_onboarding"))
        composeTestRule.onNodeWithTag("settings_open_onboarding").performClick()
        assertThat(openedOnboarding).isTrue()

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_open_licenses"))
        composeTestRule.onNodeWithTag("settings_open_licenses").performClick()
        composeTestRule.onNodeWithTag("licenses_dialog_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("licenses_dialog_close").performClick()
    }

    @Test
    fun onboardingScreenNavigatesThreeStepsWithExpandableRedmiChecklist() {
        var completed = false
        val nonXiaomiDetector = XiaomiDeviceDetector(
            manufacturer = "Google",
            brand = "Pixel",
            systemPropertyProvider = { null }
        )

        composeTestRule.setContent {
            KmojiTheme(darkTheme = false) {
                OnboardingScreenContent(
                    imeEnabled = false,
                    imeSelected = false,
                    redmiAcknowledged = false,
                    horizontalMarginDp = 3,
                    deviceDetector = nonXiaomiDetector,
                    callbacks = OnboardingCallbacks(
                        onOpenImeSettings = {},
                        onShowImePicker = {},
                        onRedmiAcknowledgedChange = {},
                        onCompleteOnboarding = { completed = true },
                        onClose = {}
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag("onboarding_enable_ime_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.onNodeWithTag("onboarding_pick_ime_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()

        composeTestRule.onNodeWithTag("redmi_checklist_toggle").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("redmi_open_autostart_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_list")
            .performScrollToNode(hasTestTag("onboarding_next_button"))
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        assertThat(completed).isTrue()
    }

    @Test
    fun quickPhraseEditorScreenValidatesAndSubmitsNewPhrase() {
        var addedLabel = ""
        var addedContent = ""

        composeTestRule.setContent {
            KmojiTheme(darkTheme = false) {
                QuickPhraseEditorScreenContent(
                    phrases = listOf(
                        QuickPhraseEntity(
                            id = 1L,
                            label = "Xin chào",
                            content = "Chào bạn nhé!",
                            sortOrder = 1,
                            createdAt = 1L,
                            updatedAt = 1L
                        )
                    ),
                    errorMessage = null,
                    callbacks = QuickPhraseEditorCallbacks(
                        onBack = {},
                        onAdd = { label, content ->
                            addedLabel = label
                            addedContent = content
                        },
                        onUpdate = { _, _, _, _ -> },
                        onDelete = {},
                        onDismissError = {}
                    )
                )
            }
        }

        composeTestRule.onNodeWithText("Xin chào").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_phrase_add_button").performClick()
        composeTestRule.onNodeWithTag("quick_phrase_save_button").performClick()
        composeTestRule.onNodeWithTag("quick_phrase_form_error").assertIsDisplayed()

        composeTestRule.onNodeWithTag("quick_phrase_label_input").performTextInput("OK")
        composeTestRule.onNodeWithTag("quick_phrase_content_input")
            .performTextInput("Đã nhận, cảm ơn bạn!")
        composeTestRule.onNodeWithTag("quick_phrase_save_button").performClick()

        assertThat(addedLabel).isEqualTo("OK")
        assertThat(addedContent).isEqualTo("Đã nhận, cảm ơn bạn!")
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
