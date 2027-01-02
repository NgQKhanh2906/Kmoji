@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.packs

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.repository.StickerRepository
import com.kmoji.keyboard.features.packs.EditableStickerUiModel
import com.kmoji.keyboard.features.packs.MyPackItemUiModel
import com.kmoji.keyboard.features.packs.MyPacksCallbacks
import com.kmoji.keyboard.features.packs.MyPacksScreenContent
import com.kmoji.keyboard.features.packs.MyPacksUiState
import com.kmoji.keyboard.features.packs.MyPacksViewModel
import com.kmoji.keyboard.features.packs.PackEditorCallbacks
import com.kmoji.keyboard.features.packs.PackEditorScreenContent
import com.kmoji.keyboard.features.packs.PackEditorUiState
import com.kmoji.keyboard.features.packs.PackNameValidation
import com.kmoji.keyboard.ime.delivery.ClipboardFallbackHandler
import com.kmoji.keyboard.ime.delivery.GifTranscoder
import com.kmoji.keyboard.ime.delivery.MimeNegotiator
import com.kmoji.keyboard.ime.delivery.PngTranscoder
import com.kmoji.keyboard.ime.delivery.ShareIntentFallbackHandler
import com.kmoji.keyboard.ime.delivery.StickerDeliveryManager
import com.kmoji.keyboard.ime.delivery.StickerDeliveryResult
import com.kmoji.keyboard.ui.theme.KmojiTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelAndJoin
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
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MyPacksViewModelTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var database: KmojiDatabase
    private lateinit var fileStore: StickerFileStore
    private lateinit var repository: StickerRepository
    private lateinit var testDispatcher: ExecutorCoroutineDispatcher
    private lateinit var testScope: CoroutineScope
    private var fakeNowMs: Long = 1_700_000_000L

    @Before
    fun setUp() {
        resetFileProviderCache()
        context = RuntimeEnvironment.getApplication()
        database = KmojiDatabase.createInMemory(context)
        fileStore = StickerFileStore(context) { StickerFileStore.MIN_STORAGE_BYTES * 4L }
        fakeNowMs = 1_700_000_000L
        // Serialize ViewModel state updates and repository work on one dispatcher thread so Room's
        // async invalidation tracker cannot trigger stale overwrites in MyPacksViewModel.updateState.
        testDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        repository = StickerRepository(
            database = database,
            stickerFileStore = fileStore,
            gifCacheStore = GifCacheStore(fileStore.gifCacheDir),
            pngCacheStore = PngCacheStore(fileStore.pngCacheDir),
            ioDispatcher = testDispatcher,
            clockMs = { fakeNowMs }
        )
        testScope = CoroutineScope(SupervisorJob() + testDispatcher)
    }

    @After
    fun tearDown() {
        runBlocking {
            testScope.coroutineContext[Job]?.cancelAndJoin()
        }
        database.close()
        testDispatcher.close()
        resetFileProviderCache()
    }

    @Test
    fun validatePackNameHandlesBlankInvalidOverLengthAndSanitizesValid() {
        assertThat(MyPacksViewModel.validateAndSanitizePackName(""))
            .isEqualTo(PackNameValidation.Invalid(MyPacksViewModel.ERROR_PACK_NAME_BLANK))
        assertThat(MyPacksViewModel.validateAndSanitizePackName("   \t\n  "))
            .isEqualTo(PackNameValidation.Invalid(MyPacksViewModel.ERROR_PACK_NAME_BLANK))

        assertThat(MyPacksViewModel.validateAndSanitizePackName("../etc/passwd"))
            .isEqualTo(PackNameValidation.Invalid(MyPacksViewModel.ERROR_PACK_NAME_INVALID_CHARS))
        assertThat(MyPacksViewModel.validateAndSanitizePackName("pack/evil"))
            .isEqualTo(PackNameValidation.Invalid(MyPacksViewModel.ERROR_PACK_NAME_INVALID_CHARS))
        assertThat(MyPacksViewModel.validateAndSanitizePackName("<script>alert(1)</script>"))
            .isEqualTo(PackNameValidation.Invalid(MyPacksViewModel.ERROR_PACK_NAME_INVALID_CHARS))
        assertThat(MyPacksViewModel.validateAndSanitizePackName("!!! --- ???"))
            .isEqualTo(PackNameValidation.Invalid(MyPacksViewModel.ERROR_PACK_NAME_INVALID_CHARS))

        val tooLong = "a".repeat(MyPacksViewModel.MAX_PACK_NAME_LENGTH + 1)
        assertThat(MyPacksViewModel.validateAndSanitizePackName(tooLong))
            .isEqualTo(PackNameValidation.Invalid(MyPacksViewModel.ERROR_PACK_NAME_TOO_LONG))

        val sanitized = MyPacksViewModel.validateAndSanitizePackName("  Bộ   Meme\tViệt  Nam  ")
        assertThat(sanitized).isEqualTo(PackNameValidation.Valid("Bộ Meme Việt Nam"))

        val maxLengthValid = "a".repeat(MyPacksViewModel.MAX_PACK_NAME_LENGTH)
        assertThat(MyPacksViewModel.validateAndSanitizePackName(maxLengthValid))
            .isEqualTo(PackNameValidation.Valid(maxLengthValid))
    }

    @Test
    fun createAndRenamePackPersistSanitizedValuesAndRejectInvalidInputs(): Unit = runBlocking(testDispatcher) {
        val viewModel = createViewModel()
        waitForState(viewModel) { !it.isLoading }

        viewModel.createCustomPack("   ")
        assertThat(viewModel.uiState.value.errorMessage)
            .isEqualTo(MyPacksViewModel.ERROR_PACK_NAME_BLANK)
        assertThat(viewModel.uiState.value.packs).isEmpty()

        viewModel.createCustomPack("../evil")
        assertThat(viewModel.uiState.value.errorMessage)
            .isEqualTo(MyPacksViewModel.ERROR_PACK_NAME_INVALID_CHARS)
        assertThat(viewModel.uiState.value.packs).isEmpty()

        viewModel.createCustomPack("  Bộ   Cà   Khịa  ")
        val createdState = waitForState(viewModel) { it.packs.size == 1 && it.errorMessage == null }
        val pack = createdState.packs.first()
        assertThat(pack.name).isEqualTo("Bộ Cà Khịa")
        assertThat(pack.isCustom).isTrue()
        assertThat(createdState.errorMessage).isNull()

        viewModel.renamePack(pack.packId, "<bad>")
        assertThat(viewModel.uiState.value.errorMessage)
            .isEqualTo(MyPacksViewModel.ERROR_PACK_NAME_INVALID_CHARS)
        assertThat(repository.getPackById(pack.packId)?.name).isEqualTo("Bộ Cà Khịa")

        viewModel.renamePack(pack.packId, "  Bộ   Mới   2026  ")
        val renamedState = waitForState(viewModel) {
            it.packs.firstOrNull { p -> p.packId == pack.packId }?.name == "Bộ Mới 2026" &&
                it.errorMessage == null
        }
        assertThat(renamedState.errorMessage).isNull()
        assertThat(repository.getPackById(pack.packId)?.name).isEqualTo("Bộ Mới 2026")
    }

    @Test
    fun reorderPacksAndMoveUpDownUpdateTabOrderInRepository(): Unit = runBlocking(testDispatcher) {
        fakeNowMs = 1_700_000_100L
        val packA = repository.createCustomPack("Pack Alpha").getOrThrow()
        fakeNowMs = 1_700_000_200L
        val packB = repository.createCustomPack("Pack Beta").getOrThrow()
        repository.updatePackOrder(listOf(packA.packId, packB.packId))

        val viewModel = createViewModel()
        val initial = waitForState(viewModel) { it.packs.size == 2 }
        assertThat(initial.packs.map { it.packId })
            .containsExactly(packA.packId, packB.packId)
            .inOrder()
        assertThat(initial.packs[0].canMoveUp).isFalse()
        assertThat(initial.packs[0].canMoveDown).isTrue()
        assertThat(initial.packs[1].canMoveUp).isTrue()
        assertThat(initial.packs[1].canMoveDown).isFalse()

        viewModel.movePackUp(packB.packId)
        val afterMoveUp = waitForState(viewModel) {
            it.packs.firstOrNull()?.packId == packB.packId
        }
        assertThat(afterMoveUp.packs.map { it.packId })
            .containsExactly(packB.packId, packA.packId)
            .inOrder()
        assertThat(repository.observeVisiblePacks().first().map { it.packId })
            .containsExactly(packB.packId, packA.packId)
            .inOrder()

        viewModel.movePackDown(packB.packId)
        val afterMoveDown = waitForState(viewModel) {
            it.packs.firstOrNull()?.packId == packA.packId
        }
        assertThat(afterMoveDown.packs.map { it.packId })
            .containsExactly(packA.packId, packB.packId)
            .inOrder()
    }

    @Test
    fun setPackVisibilityTogglesKeyboardTabVisibility(): Unit = runBlocking(testDispatcher) {
        val pack = repository.createCustomPack("Bộ Ẩn Hiện").getOrThrow()
        val viewModel = createViewModel()
        waitForState(viewModel) { it.packs.size == 1 }
        assertThat(viewModel.uiState.value.packs.first().isVisibleOnKeyboard).isTrue()

        viewModel.setPackVisibility(pack.packId, visible = false)
        waitForState(viewModel) { !it.packs.first().isVisibleOnKeyboard }
        assertThat(repository.observeVisiblePacks().first()).isEmpty()

        viewModel.setPackVisibility(pack.packId, visible = true)
        waitForState(viewModel) { it.packs.first().isVisibleOnKeyboard }
        assertThat(repository.observeVisiblePacks().first().map { it.packId })
            .containsExactly(pack.packId)
    }

    @Test
    fun editStickerTagsMoveAndDeleteStickerUpdateRepositoryAndFts(): Unit = runBlocking(testDispatcher) {
        val packA = repository.createCustomPack("Pack Nguồn").getOrThrow()
        val packB = repository.createCustomPack("Pack Đích").getOrThrow()
        val sourceWebp = createRealWebpFile("sample_tag.webp")
        val saved = repository.saveCustomSticker(
            packId = packA.packId,
            sourceWebpFile = sourceWebp,
            tagsRaw = "hết cứu, đi ngủ"
        ).getOrThrow()

        val viewModel = createViewModel()
        viewModel.selectPack(packA.packId)
        val loaded = waitForState(viewModel) {
            it.editorState.pack?.packId == packA.packId && it.editorState.stickers.size == 1
        }
        assertThat(loaded.editorState.stickers.first().tags).containsExactly("hết cứu", "đi ngủ")

        viewModel.updateStickerTags(saved.stickerId, "đùa xíu, cười, dua xiu")
        val updated = waitForState(viewModel) {
            it.editorState.stickers.firstOrNull()?.tagsRaw == "đùa xíu, cười"
        }
        assertThat(updated.editorState.stickers.first().displayLabel).isEqualTo("đùa xíu")
        assertThat(repository.searchStickersFts("dua xiu").map { it.stickerId })
            .containsExactly(saved.stickerId)
        assertThat(repository.searchStickersFts("het cuu")).isEmpty()

        viewModel.moveStickerToPack(saved.stickerId, packB.packId)
        waitForState(viewModel) {
            it.editorState.stickers.isEmpty() && it.feedbackMessage != null
        }

        viewModel.selectPack(packB.packId)
        waitForState(viewModel) {
            it.editorState.pack?.packId == packB.packId && it.editorState.stickers.size == 1
        }

        viewModel.deleteSticker(saved.stickerId)
        waitForState(viewModel) {
            it.editorState.stickers.isEmpty() && it.feedbackMessage != null
        }
        assertThat(repository.getStickerById(saved.stickerId)).isNull()
    }

    @Test
    fun deletePackRemovesPackAndStickersFromDatabaseAndUiState(): Unit = runBlocking(testDispatcher) {
        val pack = repository.createCustomPack("Pack Xóa").getOrThrow()
        val sticker = repository.saveCustomSticker(
            packId = pack.packId,
            sourceWebpFile = createRealWebpFile("delete_me.webp"),
            tagsRaw = "tạm biệt"
        ).getOrThrow()

        val viewModel = createViewModel()
        viewModel.selectPack(pack.packId)
        waitForState(viewModel) {
            it.packs.size == 1 && it.editorState.stickers.size == 1
        }

        viewModel.deletePack(pack.packId)
        val afterDelete = waitForState(viewModel) { it.packs.isEmpty() }
        assertThat(afterDelete.editorState.pack).isNull()
        assertThat(repository.getPackById(pack.packId)).isNull()
        assertThat(repository.getStickerById(sticker.stickerId)).isNull()
    }

    @Test
    fun shareStickerInvokesDeliveryManagerShareFromAppAndRecordsUsage(): Unit = runBlocking(testDispatcher) {
        val launchedIntents = mutableListOf<Intent>()
        val viewModel = createViewModel(intentLauncher = { launchedIntents.add(it) })
        val pack = repository.createCustomPack("Pack Chia Sẻ").getOrThrow()
        val sticker = repository.saveCustomSticker(
            packId = pack.packId,
            sourceWebpFile = createRealWebpFile("share_direct.webp"),
            tagsRaw = "chia sẻ"
        ).getOrThrow()

        viewModel.selectPack(pack.packId)
        waitForState(viewModel) { it.editorState.stickers.size == 1 }

        viewModel.shareSticker(sticker.stickerId)
        val afterChooser = waitForState(viewModel) {
            it.lastShareResult == StickerDeliveryResult.SharedViaIntent(null)
        }
        assertThat(afterChooser.errorMessage).isNull()
        assertThat(launchedIntents).hasSize(1)
        assertChooserShareIntent(launchedIntents[0])
        assertThat(database.stickerDao().getRecentSticker(sticker.stickerId)?.useCount)
            .isEqualTo(1)

        viewModel.shareSticker(sticker.stickerId, targetPackage = "com.zing.zalo")
        waitForState(viewModel) {
            it.lastShareResult == StickerDeliveryResult.SharedViaIntent("com.zing.zalo")
        }
        assertThat(launchedIntents).hasSize(2)
        assertDirectShareIntent(launchedIntents[1], expectedPackage = "com.zing.zalo")
    }

    @Test
    fun shareStickerWithMissingFileSurfacesDeliveryFailure(): Unit = runBlocking(testDispatcher) {
        val pack = repository.createCustomPack("Pack Lỗi").getOrThrow()
        val missingSticker = StickerEntity(
            stickerId = "missing_sticker_01",
            packId = pack.packId,
            filePath = "custom_packs/${pack.packId}/missing.webp",
            fileSha256 = "aaaa1111bbbb2222",
            createdAt = fakeNowMs
        )
        database.stickerDao().insertSticker(missingSticker)

        val viewModel = createViewModel()
        viewModel.selectPack(pack.packId)
        waitForState(viewModel) { it.editorState.stickers.size == 1 }

        viewModel.shareSticker(missingSticker.stickerId)
        val failedState = waitForState(viewModel) {
            it.lastShareResult is StickerDeliveryResult.Failed
        }
        val failed = failedState.lastShareResult as? StickerDeliveryResult.Failed
            ?: error("Expected Failed result")
        assertThat(failed.errorCode).isEqualTo(StickerDeliveryManager.ERROR_FILE_MISSING)
        assertThat(failedState.errorMessage).isEqualTo(failed.userMessage)
    }

    @Test
    fun myPacksScreenContentHandlesDialogsVisibilityAndNavigationCallbacks() {
        var deletedPackId = ""
        var movedUpPackId = ""
        var toggledVisibility: Pair<String, Boolean>? = null
        var openedPackId = ""
        val firstPack = samplePackUiModel(
            packId = "custom_01",
            name = "Meme Hằng Ngày",
            canMoveDown = true
        )
        val secondPack = samplePackUiModel(
            packId = "custom_02",
            name = "Bộ Thứ Hai",
            canMoveUp = true
        )

        composeTestRule.setContent {
            KmojiTheme(darkTheme = false) {
                MyPacksScreenContent(
                    uiState = MyPacksUiState(
                        isLoading = false,
                        packs = listOf(firstPack, secondPack)
                    ),
                    callbacks = MyPacksCallbacks(
                        onOpenPackEditor = { openedPackId = it },
                        onOpenStudio = {},
                        onCreatePack = {},
                        onRenamePack = { _, _ -> },
                        onDeletePack = { deletedPackId = it },
                        onMoveUp = { movedUpPackId = it },
                        onMoveDown = {},
                        onToggleVisibility = { id, visible -> toggledVisibility = id to visible },
                        onDismissFeedback = {},
                        onDismissError = {}
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag("create_custom_pack_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pack_move_up_custom_02").performClick()
        assertThat(movedUpPackId).isEqualTo("custom_02")

        composeTestRule.onNodeWithTag("pack_delete_custom_01").performClick()
        composeTestRule.onNodeWithTag("delete_pack_dialog_confirm").performClick()
        assertThat(deletedPackId).isEqualTo("custom_01")

        composeTestRule.onNodeWithTag("pack_visibility_custom_01").performClick()
        assertThat(toggledVisibility).isEqualTo("custom_01" to false)

        composeTestRule.onNodeWithTag("my_pack_card_custom_01").performClick()
        assertThat(openedPackId).isEqualTo("custom_01")
    }

    @Test
    fun packEditorScreenContentRendersGridAndHandlesShareAndStudioActions() {
        var sharedStickerId = ""
        var studioPackId: String? = null
        val pack = samplePackUiModel(packId = "custom_01", name = "Meme Hằng Ngày")
        val sticker = EditableStickerUiModel(
            stickerId = "st_01",
            packId = "custom_01",
            imageModel = null,
            displayLabel = "hết cứu",
            tagsRaw = "hết cứu, deadline",
            tags = listOf("hết cứu", "deadline"),
            isFavorite = false,
            sizeText = "24 KB"
        )

        composeTestRule.setContent {
            KmojiTheme(darkTheme = true) {
                PackEditorScreenContent(
                    editorState = PackEditorUiState(
                        packId = pack.packId,
                        pack = pack,
                        stickers = listOf(sticker),
                        otherPacks = emptyList(),
                        isLoading = false
                    ),
                    feedbackMessage = null,
                    errorMessage = null,
                    callbacks = PackEditorCallbacks(
                        onBack = {},
                        onOpenStudio = { studioPackId = it },
                        onRenamePack = { _, _ -> },
                        onUpdateStickerTags = { _, _ -> },
                        onMoveStickerToPack = { _, _ -> },
                        onShareSticker = { sharedStickerId = it },
                        onDeleteSticker = {},
                        onDismissFeedback = {},
                        onDismissError = {}
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag("editor_sticker_st_01").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("sticker_action_share").assertIsDisplayed().performClick()
        assertThat(sharedStickerId).isEqualTo("st_01")

        composeTestRule.onNodeWithText("Thêm bằng Studio").assertIsDisplayed().performClick()
        assertThat(studioPackId).isEqualTo("custom_01")
    }

    private fun createViewModel(
        intentLauncher: (Intent) -> Unit = {}
    ): MyPacksViewModel {
        val deliveryManager = StickerDeliveryManager(
            context = context,
            stickerFileStore = fileStore,
            mimeNegotiator = MimeNegotiator(),
            gifTranscoder = GifTranscoder(GifCacheStore(fileStore.gifCacheDir), testDispatcher),
            pngTranscoder = PngTranscoder(PngCacheStore(fileStore.pngCacheDir), testDispatcher),
            clipboardFallbackHandler = ClipboardFallbackHandler(context),
            shareIntentFallbackHandler = ShareIntentFallbackHandler(
                context = context,
                intentLauncher = intentLauncher
            )
        )
        return MyPacksViewModel(
            stickerRepository = repository,
            stickerDeliveryManager = deliveryManager,
            stickerFileStore = fileStore,
            overrideScope = testScope
        )
    }

    private suspend fun waitForState(
        viewModel: MyPacksViewModel,
        predicate: (MyPacksUiState) -> Boolean
    ): MyPacksUiState = withTimeout(STATE_TIMEOUT_MS) {
        viewModel.uiState.first(predicate)
    }

    private fun assertChooserShareIntent(chooser: Intent) {
        assertThat(chooser.action).isEqualTo(Intent.ACTION_CHOOSER)
        assertThat(chooser.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
        val inner = requireNotNull(
            IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java)
        )
        assertThat(inner.action).isEqualTo(Intent.ACTION_SEND)
        assertThat(inner.type).isEqualTo("image/png")
        val uri = requireNotNull(
            IntentCompat.getParcelableExtra(inner, Intent.EXTRA_STREAM, Uri::class.java)
        )
        assertThat(uri.toString()).endsWith(".png")
    }

    private fun assertDirectShareIntent(intent: Intent, expectedPackage: String) {
        assertThat(intent.action).isEqualTo(Intent.ACTION_SEND)
        assertThat(intent.type).isEqualTo("image/png")
        assertThat(intent.`package`).isEqualTo(expectedPackage)
        assertThat(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
    }

    private fun samplePackUiModel(
        packId: String,
        name: String,
        canMoveUp: Boolean = false,
        canMoveDown: Boolean = false
    ): MyPackItemUiModel {
        return MyPackItemUiModel(
            packId = packId,
            name = name,
            sourceType = "CUSTOM",
            isCustom = true,
            sourceLabel = "Bộ cá nhân",
            stickerCount = 2,
            sizeText = "48 KB",
            coverModel = null,
            isVisibleOnKeyboard = true,
            sortOrder = 0,
            canMoveUp = canMoveUp,
            canMoveDown = canMoveDown
        )
    }

    @Suppress("DEPRECATION")
    private fun createRealWebpFile(fileName: String): File {
        val file = tempFolder.newFile(fileName)
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(26, 115, 232) }
        canvas.drawCircle(32f, 32f, 22f, paint)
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

    private fun resetFileProviderCache() {
        val field = FileProvider::class.java.getDeclaredField("sCache")
        field.isAccessible = true
        val cache = field.get(null) as? MutableMap<*, *>
        cache?.clear()
    }

    private companion object {
        const val STATE_TIMEOUT_MS = 10_000L
    }
}
