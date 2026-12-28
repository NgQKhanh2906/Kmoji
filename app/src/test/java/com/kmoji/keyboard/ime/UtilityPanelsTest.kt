package com.kmoji.keyboard.ime

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.KmojiApplication
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.repository.UtilityRepository
import com.kmoji.keyboard.ime.drawer.ClipboardPanel
import com.kmoji.keyboard.ime.drawer.EmojiKaomojiPanel
import com.kmoji.keyboard.ime.drawer.QuickPhrasePanel
import com.kmoji.keyboard.ime.drawer.UtilityPanelsViewModel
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
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class UtilityPanelsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var database: KmojiDatabase
    private lateinit var preferences: KmojiPreferences
    private lateinit var utilityRepository: UtilityRepository
    private lateinit var testScope: CoroutineScope
    private lateinit var prefsScope: CoroutineScope
    private var fakeNowMs: Long = 1_700_000_000L

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        database = KmojiDatabase.createInMemory(context)
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        prefsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        fakeNowMs = 1_700_000_000L
        val dataStore = PreferenceDataStoreFactory.create(
            scope = prefsScope,
            produceFile = { tempFolder.newFile("utility_panels_prefs.preferences_pb") }
        )
        preferences = KmojiPreferences(dataStore)
        utilityRepository = UtilityRepository(
            context = context,
            database = database,
            stickerFileStore = StickerFileStore(context),
            ioDispatcher = Dispatchers.Unconfined,
            clockMs = { fakeNowMs }
        )
    }

    @After
    fun tearDown() {
        testScope.cancel()
        prefsScope.cancel()
        database.close()
    }

    @Test
    fun emojiKaomojiPanelLoadsCatalogCommitsTextAndRecordsRecent(): Unit = runBlocking {
        val viewModel = UtilityPanelsViewModel(utilityRepository, preferences, testScope)
        val totalCatalogItems = withTimeout(STATE_TIMEOUT_MS) {
            viewModel.uiState.first { state ->
                state.kaomojiCategories.any { it.key == "happy" }
            }.kaomojiCategories
                .filterNot { it.isEmojiGrid || it.key == UtilityPanelsViewModel.CATEGORY_RECENT }
                .sumOf { it.items.size }
        }
        assertThat(totalCatalogItems).isEqualTo(45)

        val committed = mutableListOf<String>()
        composeRule.setContent {
            val state by viewModel.uiState.collectAsState()
            KmojiTheme {
                EmojiKaomojiPanel(
                    uiState = state,
                    onSelectCategory = viewModel::selectKaomojiCategory,
                    onSelectItem = { text, category ->
                        viewModel.onKaomojiSelected(text, category) { value ->
                            committed.add(value)
                            true
                        }
                    }
                )
            }
        }

        composeRule.onNodeWithTag("ime_kaomoji_group_happy").performClick()
        composeRule.onNodeWithTag("ime_kaomoji_item_0").performClick()
        composeRule.waitForIdle()

        assertThat(committed).hasSize(1)
        val recents = withTimeout(STATE_TIMEOUT_MS) {
            utilityRepository.observeRecentKaomoji().first { it.isNotEmpty() }
        }
        assertThat(recents.first().kaomojiText).isEqualTo(committed.first())
    }

    @Test
    fun quickPhrasePanelDisplaysPhrasesAndCommitsContent(): Unit = runBlocking {
        val phrase = utilityRepository.addQuickPhrase("Chào nhanh", "Chào bạn nhé!").getOrThrow()
        val viewModel = UtilityPanelsViewModel(utilityRepository, preferences, testScope)
        withTimeout(STATE_TIMEOUT_MS) {
            viewModel.uiState.first { it.quickPhrases.size == 1 }
        }

        val committed = mutableListOf<String>()
        var openedSettings = false
        composeRule.setContent {
            val state by viewModel.uiState.collectAsState()
            KmojiTheme {
                QuickPhrasePanel(
                    phrases = state.quickPhrases,
                    onSelectPhrase = { item ->
                        viewModel.onQuickPhraseClick(item) { text ->
                            committed.add(text)
                            true
                        }
                    },
                    onOpenPhraseSettings = { openedSettings = true }
                )
            }
        }

        composeRule.onNodeWithTag("ime_quick_phrase_${phrase.id}").performClick()
        composeRule.waitForIdle()
        assertThat(committed).containsExactly("Chào bạn nhé!")
        assertThat(openedSettings).isFalse()
    }

    @Test
    fun clipboardPanelPastePinDeleteClearUnpinnedAndPinLimitError(): Unit = runBlocking {
        val ids = seedClipboardWithMaxPinned()
        val viewModel = UtilityPanelsViewModel(utilityRepository, preferences, testScope)
        withTimeout(STATE_TIMEOUT_MS) {
            viewModel.uiState.first { it.clipboardItems.size == 21 }
        }

        val pasted = mutableListOf<String>()
        mountClipboardPanel(viewModel, pasted)

        val twentyFirstId = ids[20]
        composeRule.onNodeWithTag("ime_clipboard_list")
            .performScrollToNode(hasTestTag("ime_clipboard_item_$twentyFirstId"))
        composeRule.onNodeWithTag("ime_clipboard_item_$twentyFirstId").performClick()
        assertThat(pasted).containsExactly("clip_21")

        composeRule.onNodeWithTag("ime_clipboard_pin_$twentyFirstId").performClick()
        withTimeout(STATE_TIMEOUT_MS) {
            viewModel.uiState.first {
                it.clipboardErrorMessage == UtilityPanelsViewModel.MSG_CLIPBOARD_PIN_LIMIT
            }
        }
        composeRule.onNodeWithTag("ime_clipboard_error_banner").assertIsDisplayed()

        assertClearUnpinnedAndDelete(viewModel, ids[0])
    }

    @Test
    fun imeServiceWiresClipboardMonitorLifecycleSensitiveGuardAndNullInputConnection(): Unit =
        runBlocking {
            val controller = Robolectric.buildService(KmojiStickerImeService::class.java)
            val service = controller.create().get()
            try {
                assertThat(service.commitUtilityText("hello")).isFalse()
                assertThat(service.commitUtilityText("")).isFalse()

                val passwordEditor = EditorInfo().apply {
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
                service.onStartInput(passwordEditor, false)
                val clipboard = requireNotNull(
                    service.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                )
                clipboard.setPrimaryClip(ClipData.newPlainText("secret", "pw_should_skip"))

                val sensitiveClip = ClipData.newPlainText("otp", "654321").apply {
                    description.extras = PersistableBundle().apply {
                        putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                    }
                }
                val normalEditor = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }
                service.onStartInputView(normalEditor, false)
                clipboard.setPrimaryClip(sensitiveClip)

                val container = (service.applicationContext as? KmojiApplication)?.appContainer
                if (container != null) {
                    assertThat(container.utilityRepository.observeClipboardItems().first()).isEmpty()
                }
            } finally {
                controller.destroy()
            }
        }

    private suspend fun seedClipboardWithMaxPinned(): List<Long> {
        val ids = mutableListOf<Long>()
        for (index in 1..21) {
            fakeNowMs += 1000L
            val saved = requireNotNull(utilityRepository.saveClipboardText("clip_$index").getOrThrow())
            ids.add(saved.id)
        }
        for (index in 0 until UtilityRepository.MAX_PINNED_CLIPBOARD_ITEMS) {
            assertThat(utilityRepository.setClipboardPinned(ids[index], true).isSuccess).isTrue()
        }
        return ids
    }

    private fun mountClipboardPanel(
        viewModel: UtilityPanelsViewModel,
        pasted: MutableList<String>
    ) {
        composeRule.setContent {
            val state by viewModel.uiState.collectAsState()
            KmojiTheme {
                ClipboardPanel(
                    items = state.clipboardItems,
                    monitoringEnabled = state.clipboardMonitoringEnabled,
                    errorMessage = state.clipboardErrorMessage,
                    onPaste = { item ->
                        viewModel.onClipboardItemClick(item) { text ->
                            pasted.add(text)
                            true
                        }
                    },
                    onTogglePin = viewModel::toggleClipboardPin,
                    onDelete = viewModel::deleteClipboardItem,
                    onClearUnpinned = viewModel::clearUnpinnedClipboard,
                    onDismissError = viewModel::dismissClipboardError
                )
            }
        }
    }

    private suspend fun assertClearUnpinnedAndDelete(
        viewModel: UtilityPanelsViewModel,
        firstPinnedId: Long
    ) {
        viewModel.clearUnpinnedClipboard()
        val afterClear = withTimeout(STATE_TIMEOUT_MS) {
            utilityRepository.observeClipboardItems().first {
                it.size == UtilityRepository.MAX_PINNED_CLIPBOARD_ITEMS
            }
        }
        assertThat(afterClear.all { it.isPinned }).isTrue()

        viewModel.deleteClipboardItem(firstPinnedId)
        val afterDelete = withTimeout(STATE_TIMEOUT_MS) {
            utilityRepository.observeClipboardItems().first {
                it.size == UtilityRepository.MAX_PINNED_CLIPBOARD_ITEMS - 1
            }
        }
        assertThat(afterDelete.none { it.id == firstPinnedId }).isTrue()
    }

    private companion object {
        const val STATE_TIMEOUT_MS = 10_000L
    }
}
