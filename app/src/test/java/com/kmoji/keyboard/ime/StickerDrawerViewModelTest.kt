@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.ime

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import com.kmoji.keyboard.data.repository.StickerRepository
import com.kmoji.keyboard.data.repository.VietnameseTagNormalizer
import com.kmoji.keyboard.ime.delivery.ClipboardFallbackHandler
import com.kmoji.keyboard.ime.delivery.FallbackBannerState
import com.kmoji.keyboard.ime.delivery.GifTranscoder
import com.kmoji.keyboard.ime.delivery.MimeNegotiator
import com.kmoji.keyboard.ime.delivery.PngTranscoder
import com.kmoji.keyboard.ime.delivery.ShareIntentFallbackHandler
import com.kmoji.keyboard.ime.delivery.StickerDeliveryManager
import com.kmoji.keyboard.ime.drawer.DrawerModeTab
import com.kmoji.keyboard.ime.drawer.StickerDrawerCallbacks
import com.kmoji.keyboard.ime.drawer.StickerDrawerEvent
import com.kmoji.keyboard.ime.drawer.StickerDrawerScreen
import com.kmoji.keyboard.ime.drawer.StickerDrawerTimingConfig
import com.kmoji.keyboard.ime.drawer.StickerDrawerUiState
import com.kmoji.keyboard.ime.drawer.StickerDrawerViewModel
import com.kmoji.keyboard.ime.drawer.StickerPackSelection
import com.kmoji.keyboard.ui.theme.KmojiTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StickerDrawerViewModelTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var database: KmojiDatabase
    private lateinit var fileStore: StickerFileStore
    private lateinit var stickerRepository: StickerRepository
    private lateinit var preferences: KmojiPreferences
    private lateinit var testScope: CoroutineScope
    private lateinit var prefsScope: CoroutineScope

    private val launchedIntents = mutableListOf<Intent>()
    private var fakeNowMs = 1_700_000_000L

    @Before
    fun setUp() {
        resetFileProviderCache()
        context = RuntimeEnvironment.getApplication()
        database = KmojiDatabase.createInMemory(context)
        fileStore = StickerFileStore(context)
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        prefsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        launchedIntents.clear()
        fakeNowMs = 1_700_000_000L

        val dataStore = PreferenceDataStoreFactory.create(
            scope = prefsScope,
            produceFile = { tempFolder.newFile("drawer_prefs.preferences_pb") }
        )
        preferences = KmojiPreferences(dataStore)
        stickerRepository = StickerRepository(
            database = database,
            stickerFileStore = fileStore,
            gifCacheStore = GifCacheStore(fileStore.gifCacheDir),
            pngCacheStore = PngCacheStore(fileStore.pngCacheDir),
            ioDispatcher = Dispatchers.Unconfined,
            clockMs = { fakeNowMs }
        )
    }

    @After
    fun tearDown() {
        testScope.cancel()
        prefsScope.cancel()
        database.close()
        resetFileProviderCache()
    }

    @Test
    fun searchDebounces80MsAndRunsFtsOnlyForFinalQuery(): Unit = runBlocking {
        assertThat(StickerDrawerViewModel.DEFAULT_SEARCH_DEBOUNCE_MS).isEqualTo(80L)
        seedPackWithTwoStickers()
        val delayController = ControlledDelayProvider()
        val viewModel = createViewModel(delayProvider = delayController::delay)

        waitForState(viewModel) { it.displayedStickers.size == 2 }

        viewModel.onSearchQueryChange("h")
        viewModel.onSearchQueryChange("het")
        viewModel.onSearchQueryChange("het cuu")

        waitUntil { delayController.requestedDurations.size == 3 }
        assertThat(delayController.requestedDurations).containsExactly(80L, 80L, 80L).inOrder()
        assertThat(viewModel.uiState.value.isSearching).isTrue()
        assertThat(viewModel.uiState.value.displayedStickers).isEmpty()

        delayController.completeLatest()

        val searched = waitForState(viewModel) { !it.isSearching && it.displayedStickers.size == 1 }
        assertThat(searched.displayedStickers.map { it.stickerId }).containsExactly("stk_het_cuu")

        viewModel.onSearchQueryChange("")
        val cleared = waitForState(viewModel) { it.searchQuery.isEmpty() && it.displayedStickers.size == 2 }
        assertThat(cleared.displayedStickers).hasSize(2)
    }

    @Test
    fun stickerSendCallsRecordStickerUsageAndUpdatesRecents(): Unit = runBlocking {
        val stickers = seedPackWithTwoStickers()
        val target = stickers.first()
        val viewModel = createViewModel(contentCommitter = { _, _, _, _ -> true })
        waitForState(viewModel) { it.visiblePacks.size == 1 }

        val telegramInfo = createEditorInfo("org.telegram.messenger", arrayOf("image/webp"))
        val ic = BaseInputConnection(View(context), false)

        fakeNowMs = 1_700_001_000L
        viewModel.onStickerClicked(target, telegramInfo, ic)
        waitForState(viewModel) { state ->
            state.recentStickers.any { it.stickerId == target.stickerId }
        }
        assertThat(database.stickerDao().getRecentSticker(target.stickerId)?.useCount).isEqualTo(1)

        fakeNowMs = 1_700_002_000L
        viewModel.onStickerClicked(target, telegramInfo, ic)
        waitUntil { database.stickerDao().getRecentSticker(target.stickerId)?.useCount == 2 }
        assertThat(database.stickerDao().getRecentSticker(target.stickerId)?.useCount).isEqualTo(2)

        viewModel.selectPack(StickerPackSelection.Recent)
        assertThat(viewModel.uiState.value.displayedStickers.map { it.stickerId })
            .containsExactly(target.stickerId)

        val missing = StickerEntity(
            stickerId = "stk_missing",
            packId = "kmoji_vn_daily",
            filePath = "packs/kmoji_vn_daily/missing.webp",
            fileSha256 = "0000111122223333",
            createdAt = 1L
        )
        viewModel.onStickerClicked(missing, telegramInfo, ic)
        val errorState = waitForState(viewModel) { !it.errorMessage.isNullOrEmpty() }
        assertThat(errorState.errorMessage).isNotEmpty()
        assertThat(database.stickerDao().getRecentSticker("stk_missing")).isNull()

        viewModel.dismissError()
        assertThat(viewModel.uiState.value.errorMessage).isNull()
    }

    @Test
    fun copiedToClipboardShowsFallbackBannerFor5SecondsAndSupportsQuickShare(): Unit = runBlocking {
        assertThat(StickerDrawerViewModel.DEFAULT_FALLBACK_BANNER_DURATION_MS).isEqualTo(5_000L)
        val stickers = seedPackWithTwoStickers()
        val target = stickers.first()
        val delayController = ControlledDelayProvider()
        val viewModel = createViewModel(
            delayProvider = delayController::delay,
            contentCommitter = { _, _, _, _ -> false }
        )
        val zaloInfo = createEditorInfo("com.zing.zalo", emptyArray())
        val ic = BaseInputConnection(View(context), false)

        viewModel.onStickerClicked(target, zaloInfo, ic)

        val bannerState = waitForState(viewModel) { it.fallbackBanner != null }
        val banner = requireNotNull(bannerState.fallbackBanner)
        assertThat(banner.stickerId).isEqualTo(target.stickerId)
        assertThat(banner.targetPackage).isEqualTo("com.zing.zalo")
        assertThat(banner.message).contains("Zalo")
        assertThat(banner.shareUri.toString()).endsWith(".png")
        waitUntil { delayController.requestedDurations.size == 1 }
        assertThat(delayController.requestedDurations).containsExactly(5_000L)
        assertThat(database.stickerDao().getRecentSticker(target.stickerId)?.useCount).isEqualTo(1)

        // Banner stays visible until the 5-second timer completes.
        assertThat(viewModel.uiState.value.fallbackBanner).isEqualTo(banner)
        delayController.completeLatest()
        waitForState(viewModel) { it.fallbackBanner == null }

        // Re-trigger and exercise Tier 4 quick share ("Gửi nhanh").
        viewModel.onStickerClicked(target, zaloInfo, ic)
        val secondBanner = requireNotNull(waitForState(viewModel) { it.fallbackBanner != null }.fallbackBanner)
        waitUntil { delayController.requestedDurations.size == 2 }
        viewModel.triggerQuickShare()

        assertThat(viewModel.uiState.value.fallbackBanner).isNull()
        assertThat(launchedIntents).hasSize(1)
        val shareIntent = launchedIntents.first()
        assertThat(shareIntent.action).isEqualTo(Intent.ACTION_SEND)
        assertThat(shareIntent.type).isEqualTo("image/png")
        assertThat(shareIntent.`package`).isEqualTo("com.zing.zalo")
        assertThat(shareIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
        assertThat(shareIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK).isNotEqualTo(0)
        assertThat(IntentCompat.getParcelableExtra(shareIntent, Intent.EXTRA_STREAM, Uri::class.java))
            .isEqualTo(secondBanner.shareUri)
    }

    @Test
    fun autoReturnPreviousImeEmitsReturnEventWhenEnabledAndDeliverySucceeds(): Unit = runBlocking {
        val stickers = seedPackWithTwoStickers()
        val target = stickers.first()
        val delayController = ControlledDelayProvider()
        val viewModel = createViewModel(
            delayProvider = delayController::delay,
            contentCommitter = { _, _, _, _ -> true }
        )
        val receivedEvents = mutableListOf<StickerDrawerEvent>()
        val collectorJob = testScope.launch {
            viewModel.events.collect { receivedEvents.add(it) }
        }
        val telegramInfo = createEditorInfo("org.telegram.messenger", arrayOf("image/webp"))
        val messengerInfo = createEditorInfo("com.facebook.orca", arrayOf("image/gif"))
        val zaloInfo = createEditorInfo("com.zing.zalo", emptyArray())
        val ic = BaseInputConnection(View(context), false)

        // Default preference is false -> no auto-return event emitted.
        viewModel.onStickerClicked(target, telegramInfo, ic)
        waitUntil { database.stickerDao().getRecentSticker(target.stickerId)?.useCount == 1 }
        assertThat(receivedEvents).isEmpty()

        preferences.setAutoReturnPreviousIme(true)
        waitForState(viewModel) { it.autoReturnPreviousIme }

        // Direct WebP delivery emits ReturnToPreviousIme.
        viewModel.onStickerClicked(target, telegramInfo, ic)
        waitUntil { receivedEvents.size == 1 }
        assertThat(receivedEvents).containsExactly(StickerDrawerEvent.ReturnToPreviousIme)

        // GIF delivery emits ReturnToPreviousIme.
        viewModel.onStickerClicked(target, messengerInfo, ic)
        waitUntil { receivedEvents.size == 2 }
        assertThat(receivedEvents).hasSize(2)

        // Clipboard fallback keeps drawer open so user can tap "Gửi nhanh".
        viewModel.onStickerClicked(target, zaloInfo, ic)
        waitForState(viewModel) { it.fallbackBanner != null }
        assertThat(receivedEvents).hasSize(2)
        assertThat(viewModel.uiState.value.fallbackBanner).isNotNull()

        // Tapping "Gửi nhanh" succeeds via ShareIntent and emits ReturnToPreviousIme.
        viewModel.triggerQuickShare()
        waitUntil { receivedEvents.size == 3 }
        assertThat(receivedEvents).hasSize(3)
        collectorJob.cancel()
    }

    @Test
    fun stickerDrawerScreenRendersControlsAndFallbackBanner() {
        var backClicks = 0
        var studioClicks = 0
        var quickShareClicks = 0
        var dismissClicks = 0
        var clickedStickerId = ""
        val samplePack = samplePackFixture()
        val sampleSticker = sampleStickerFixture()
        val banner = FallbackBannerState(
            stickerId = sampleSticker.stickerId,
            shareUri = Uri.parse("content://com.kmoji.keyboard.fileprovider/transcoded_png_cache/01.png"),
            targetPackage = "com.zing.zalo",
            message = "Zalo chưa hỗ trợ chèn trực tiếp — Đã sao chép để bạn dán."
        )

        composeTestRule.setContent {
            KmojiTheme(darkTheme = false) {
                StickerDrawerScreen(
                    uiState = StickerDrawerUiState(
                        selectedPack = StickerPackSelection.Pack(samplePack.packId),
                        visiblePacks = listOf(samplePack),
                        displayedStickers = listOf(sampleSticker),
                        fallbackBanner = banner
                    ),
                    callbacks = StickerDrawerCallbacks(
                        onBackToGboard = { backClicks += 1 },
                        onOpenStudio = { studioClicks += 1 },
                        onSelectTab = {},
                        onSearchQueryChange = {},
                        onSelectPack = {},
                        onStickerClick = { clickedStickerId = it.stickerId },
                        onQuickShare = { quickShareClicks += 1 },
                        onDismissFallbackBanner = { dismissClicks += 1 }
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag("ime_back_to_gboard_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("ime_open_studio_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("fallback_banner_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fallback_banner_quick_share").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("fallback_banner_dismiss").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("ime_sticker_tile_stk_01").assertIsDisplayed().performClick()

        assertThat(backClicks).isEqualTo(1)
        assertThat(studioClicks).isEqualTo(1)
        assertThat(quickShareClicks).isEqualTo(1)
        assertThat(dismissClicks).isEqualTo(1)
        assertThat(clickedStickerId).isEqualTo("stk_01")
    }

    @Test
    fun stickerDrawerScreenSwitchesToTask32UtilitySlots() {
        var activeTab by mutableStateOf(DrawerModeTab.STICKER)
        composeTestRule.setContent {
            KmojiTheme(darkTheme = true) {
                StickerDrawerScreen(
                    uiState = StickerDrawerUiState(activeTab = activeTab),
                    callbacks = StickerDrawerCallbacks(
                        onBackToGboard = {},
                        onOpenStudio = {},
                        onSelectTab = { activeTab = it },
                        onSearchQueryChange = {},
                        onSelectPack = {},
                        onStickerClick = {},
                        onQuickShare = {},
                        onDismissFallbackBanner = {}
                    ),
                    kaomojiContent = { Text("Slot Kaomoji TASK-32") },
                    clipboardContent = { Text("Slot Clipboard TASK-32") },
                    quickPhraseContent = { Text("Slot Mẫu câu TASK-32") }
                )
            }
        }

        composeTestRule.onNodeWithTag("ime_tab_kaomoji").performClick()
        composeTestRule.onNodeWithText("Slot Kaomoji TASK-32").assertIsDisplayed()

        composeTestRule.onNodeWithTag("ime_tab_clipboard").performClick()
        composeTestRule.onNodeWithText("Slot Clipboard TASK-32").assertIsDisplayed()

        composeTestRule.onNodeWithTag("ime_tab_quick_phrase").performClick()
        composeTestRule.onNodeWithText("Slot Mẫu câu TASK-32").assertIsDisplayed()
    }

    private fun samplePackFixture(): StickerPackEntity = StickerPackEntity(
        packId = "kmoji_vn_daily",
        name = "VN Daily",
        sourceType = "BUNDLED",
        installedAt = 1_000L,
        updatedAt = 1_000L
    )

    private fun sampleStickerFixture(): StickerEntity = StickerEntity(
        stickerId = "stk_01",
        packId = "kmoji_vn_daily",
        filePath = "packs/kmoji_vn_daily/01.webp",
        fileSha256 = "aaaa1111bbbb2222",
        tagsRaw = "hết cứu",
        tagsNormalized = "het cuu",
        createdAt = 1_000L
    )

    private fun createViewModel(
        delayProvider: suspend (Long) -> Unit = { _ -> },
        contentCommitter: (InputConnection, EditorInfo, Uri, String) -> Boolean = { _, _, _, _ -> false }
    ): StickerDrawerViewModel {
        val deliveryManager = StickerDeliveryManager(
            context = context,
            stickerFileStore = fileStore,
            mimeNegotiator = MimeNegotiator(),
            gifTranscoder = GifTranscoder(GifCacheStore(fileStore.gifCacheDir), Dispatchers.Unconfined),
            pngTranscoder = PngTranscoder(PngCacheStore(fileStore.pngCacheDir), Dispatchers.Unconfined),
            clipboardFallbackHandler = ClipboardFallbackHandler(context),
            shareIntentFallbackHandler = ShareIntentFallbackHandler(
                context = context,
                intentLauncher = { intent -> launchedIntents.add(intent) }
            ),
            contentCommitter = contentCommitter
        )
        return StickerDrawerViewModel(
            stickerRepository = stickerRepository,
            stickerDeliveryManager = deliveryManager,
            preferences = preferences,
            timingConfig = StickerDrawerTimingConfig(delayProvider = delayProvider),
            overrideScope = testScope
        )
    }

    private suspend fun seedPackWithTwoStickers(): List<StickerEntity> {
        val dao = database.stickerDao()
        val packId = "kmoji_vn_daily"
        dao.insertPack(
            StickerPackEntity(
                packId = packId,
                name = "VN Daily",
                sourceType = "BUNDLED",
                isVisibleOnKeyboard = true,
                sortOrder = 0,
                stickerCount = 2,
                installedAt = 1_000L,
                updatedAt = 1_000L
            )
        )
        val firstFile = writeTestWebp(packId, "het_cuu.webp")
        val secondFile = writeTestWebp(packId, "di_dau.webp")
        val entities = listOf(
            StickerEntity(
                stickerId = "stk_het_cuu",
                packId = packId,
                filePath = "packs/$packId/${firstFile.name}",
                fileSha256 = "aaaa1111bbbb2222",
                tagsRaw = VietnameseTagNormalizer.cleanRawTags("hết cứu, toang"),
                tagsNormalized = VietnameseTagNormalizer.normalize("hết cứu, toang"),
                position = 1,
                createdAt = 1_000L
            ),
            StickerEntity(
                stickerId = "stk_di_dau",
                packId = packId,
                filePath = "packs/$packId/${secondFile.name}",
                fileSha256 = "cccc3333dddd4444",
                tagsRaw = VietnameseTagNormalizer.cleanRawTags("đi đâu, đùa"),
                tagsNormalized = VietnameseTagNormalizer.normalize("đi đâu, đùa"),
                position = 2,
                createdAt = 1_001L
            )
        )
        dao.insertStickers(entities)
        return entities
    }

    @Suppress("DEPRECATION")
    private fun writeTestWebp(packId: String, fileName: String): File {
        val packDir = File(context.filesDir, "packs/$packId").apply { mkdirs() }
        val file = File(packDir, fileName)
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(26, 115, 232) }
        canvas.drawCircle(32f, 32f, 24f, paint)
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
        try {
            FileOutputStream(file).use { stream ->
                assertThat(bitmap.compress(format, 90, stream)).isTrue()
            }
        } finally {
            bitmap.recycle()
        }
        return file
    }

    private fun createEditorInfo(packageName: String, mimeTypes: Array<String>): EditorInfo {
        return EditorInfo().apply {
            this.packageName = packageName
            EditorInfoCompat.setContentMimeTypes(this, mimeTypes)
        }
    }

    private suspend fun waitForState(
        viewModel: StickerDrawerViewModel,
        predicate: (StickerDrawerUiState) -> Boolean
    ): StickerDrawerUiState = withTimeout(STATE_TIMEOUT_MS) {
        viewModel.uiState.first(predicate)
    }

    private suspend fun waitUntil(predicate: suspend () -> Boolean) {
        withTimeout(STATE_TIMEOUT_MS) {
            while (!predicate()) {
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun resetFileProviderCache() {
        val field = FileProvider::class.java.getDeclaredField("sCache")
        field.isAccessible = true
        val cache = field.get(null) as? MutableMap<*, *>
        cache?.clear()
    }

    private class ControlledDelayProvider {
        val requestedDurations = CopyOnWriteArrayList<Long>()
        private val pending = CopyOnWriteArrayList<CompletableDeferred<Unit>>()

        suspend fun delay(durationMs: Long) {
            requestedDurations.add(durationMs)
            val gate = CompletableDeferred<Unit>()
            pending.add(gate)
            gate.await()
        }

        fun completeLatest() {
            pending.lastOrNull()?.complete(Unit)
        }
    }

    private companion object {
        const val STATE_TIMEOUT_MS = 3_000L
        const val POLL_INTERVAL_MS = 10L
    }
}
