@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.google.common.truth.Truth.assertThat
import com.google.mlkit.common.MlKitException
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.repository.StickerRepository
import com.kmoji.keyboard.features.studio.BrushMode
import com.kmoji.keyboard.features.studio.BrushPoint
import com.kmoji.keyboard.features.studio.DefaultStudioImageImporter
import com.kmoji.keyboard.features.studio.ImageImportHelper
import com.kmoji.keyboard.features.studio.MaskBrushEngine
import com.kmoji.keyboard.features.studio.OutlineColorPreset
import com.kmoji.keyboard.features.studio.SegmenterBackend
import com.kmoji.keyboard.features.studio.SegmenterOutput
import com.kmoji.keyboard.features.studio.StickerOutlineRenderer
import com.kmoji.keyboard.features.studio.StickerStudioActions
import com.kmoji.keyboard.features.studio.StickerStudioActivity
import com.kmoji.keyboard.features.studio.StickerStudioScreenContent
import com.kmoji.keyboard.features.studio.StickerStudioStep
import com.kmoji.keyboard.features.studio.StickerStudioUiState
import com.kmoji.keyboard.features.studio.StickerStudioViewModel
import com.kmoji.keyboard.features.studio.StudioFont
import com.kmoji.keyboard.features.studio.SubjectSegmenterHelper
import com.kmoji.keyboard.features.studio.TextOverlayLayer
import com.kmoji.keyboard.features.studio.TextOverlayState
import com.kmoji.keyboard.features.studio.WebpStickerExporter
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
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StickerStudioViewModelTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var database: KmojiDatabase
    private lateinit var stickerFileStore: StickerFileStore
    private lateinit var stickerRepository: StickerRepository
    private lateinit var testScope: CoroutineScope
    private lateinit var tempExportDir: File

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        database = KmojiDatabase.createInMemory(context)
        stickerFileStore = StickerFileStore(
            context = context,
            availableBytesProvider = { 512L * 1024L * 1024L }
        )
        stickerRepository = StickerRepository(
            database = database,
            stickerFileStore = stickerFileStore,
            gifCacheStore = GifCacheStore.create(context),
            pngCacheStore = PngCacheStore.create(context),
            ioDispatcher = Dispatchers.Unconfined
        )
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        tempExportDir = tempFolder.newFolder("studio_export")
    }

    @After
    fun tearDown() {
        testScope.cancel()
        database.close()
    }

    @Test
    fun fiveStepStateTransitionsFlowCleanlyAfterImageImport(): Unit = runBlocking {
        val viewModel = createViewModel(
            segmenterBackend = FakeSegmenterBackend { bitmap ->
                SegmenterOutput(foregroundBitmap = createSolidBitmap(bitmap.width, bitmap.height, Color.CYAN))
            }
        )

        assertThat(viewModel.uiState.value.currentStep).isEqualTo(StickerStudioStep.PICK_IMAGE)
        assertThat(viewModel.uiState.value.hasImportedImage).isFalse()

        // Guard: cannot move past PICK_IMAGE before importing an image.
        viewModel.nextStep()
        assertThat(viewModel.uiState.value.currentStep).isEqualTo(StickerStudioStep.PICK_IMAGE)
        viewModel.goToStep(StickerStudioStep.SAVE_SHEET)
        assertThat(viewModel.uiState.value.currentStep).isEqualTo(StickerStudioStep.PICK_IMAGE)

        viewModel.importImageFromBytes(createPngBytes(96, 96, Color.BLUE))
        val segmented = waitForState(viewModel) { it.hasImportedImage && !it.isSegmenting }

        assertThat(segmented.currentStep).isEqualTo(StickerStudioStep.SEGMENT)
        assertThat(segmented.aiSegmentationSucceeded).isTrue()
        assertThat(segmented.isManualCutoutMode).isFalse()
        assertThat(viewModel.previewBitmap.value).isNotNull()

        viewModel.nextStep()
        assertThat(viewModel.uiState.value.currentStep).isEqualTo(StickerStudioStep.BRUSH_MASK)

        viewModel.nextStep()
        assertThat(viewModel.uiState.value.currentStep).isEqualTo(StickerStudioStep.OUTLINE_AND_TEXT)

        viewModel.nextStep()
        assertThat(viewModel.uiState.value.currentStep).isEqualTo(StickerStudioStep.SAVE_SHEET)

        viewModel.previousStep()
        assertThat(viewModel.uiState.value.currentStep).isEqualTo(StickerStudioStep.OUTLINE_AND_TEXT)
    }

    @Test
    fun noGmsErrorTransitionsGracefullyToManualCutoutModeWithVietnameseNotice(): Unit = runBlocking {
        val viewModel = createViewModel(
            segmenterBackend = FakeSegmenterBackend {
                throw MlKitException("Google Play Services unavailable", MlKitException.UNAVAILABLE)
            }
        )

        viewModel.importImageFromBytes(createPngBytes(80, 80, Color.MAGENTA))
        val fallbackState = waitForState(viewModel) { it.hasImportedImage && !it.isSegmenting }

        assertThat(fallbackState.currentStep).isEqualTo(StickerStudioStep.BRUSH_MASK)
        assertThat(fallbackState.isManualCutoutMode).isTrue()
        assertThat(fallbackState.aiSegmentationSucceeded).isFalse()
        assertThat(fallbackState.segmentationErrorCode)
            .isEqualTo(SubjectSegmenterHelper.ERROR_CODE_NO_GMS)
        assertThat(fallbackState.segmentationNotice).contains("Google Play Services")
        assertThat(fallbackState.segmentationNotice).contains("cắt thủ công")

        // User can immediately erase using manual brush in fallback mode.
        viewModel.setBrushMode(BrushMode.ERASE)
        viewModel.applyBrushStroke(listOf(BrushPoint(40f, 40f)))
        assertThat(viewModel.uiState.value.canUndo).isTrue()
        val erasedPixel = requireNotNull(viewModel.previewBitmap.value).getPixel(40, 40)
        assertThat(Color.alpha(erasedPixel)).isEqualTo(0)
    }

    @Test
    fun invalidImageImportStaysOnPickImageAndShowsError(): Unit = runBlocking {
        val viewModel = createViewModel(
            segmenterBackend = FakeSegmenterBackend { SegmenterOutput(null) }
        )

        viewModel.importImageFromBytes("not-a-valid-image".toByteArray(Charsets.UTF_8))
        val errorState = waitForState(viewModel) { !it.isImporting && it.importErrorMessage != null }

        assertThat(errorState.currentStep).isEqualTo(StickerStudioStep.PICK_IMAGE)
        assertThat(errorState.hasImportedImage).isFalse()
        assertThat(errorState.importErrorMessage).isEqualTo(ImageImportHelper.ERROR_MESSAGE_IMAGE_DECODE)
    }

    @Test
    fun brushMaskStrokesAndUndoRedoUpdateMaskAndHistoryState(): Unit = runBlocking {
        val viewModel = createViewModel(
            segmenterBackend = FakeSegmenterBackend { bitmap ->
                SegmenterOutput(foregroundBitmap = createSolidBitmap(bitmap.width, bitmap.height, Color.RED))
            }
        )

        viewModel.importImageFromBytes(createPngBytes(96, 96, Color.RED))
        waitForState(viewModel) { it.hasImportedImage && !it.isSegmenting }
        viewModel.goToStep(StickerStudioStep.BRUSH_MASK)

        viewModel.setBrushSizePx(200f)
        assertThat(viewModel.uiState.value.brushSizePx).isEqualTo(MaskBrushEngine.MAX_BRUSH_SIZE_PX)
        viewModel.setBrushSizePx(4f)
        assertThat(viewModel.uiState.value.brushSizePx).isEqualTo(MaskBrushEngine.MIN_BRUSH_SIZE_PX)
        viewModel.setBrushSizePx(28f)

        viewModel.setBrushMode(BrushMode.ERASE)
        viewModel.applyBrushStroke(listOf(BrushPoint(48f, 48f), BrushPoint(56f, 48f)))

        assertThat(viewModel.uiState.value.canUndo).isTrue()
        assertThat(viewModel.uiState.value.canRedo).isFalse()
        assertThat(viewModel.uiState.value.undoCount).isEqualTo(1)
        assertThat(Color.alpha(requireNotNull(viewModel.previewBitmap.value).getPixel(48, 48)))
            .isEqualTo(0)

        viewModel.undo()
        assertThat(viewModel.uiState.value.canUndo).isFalse()
        assertThat(viewModel.uiState.value.canRedo).isTrue()
        assertThat(viewModel.uiState.value.redoCount).isEqualTo(1)
        assertThat(Color.alpha(requireNotNull(viewModel.previewBitmap.value).getPixel(48, 48)))
            .isEqualTo(255)

        viewModel.redo()
        assertThat(viewModel.uiState.value.canUndo).isTrue()
        assertThat(viewModel.uiState.value.canRedo).isFalse()
        assertThat(Color.alpha(requireNotNull(viewModel.previewBitmap.value).getPixel(48, 48)))
            .isEqualTo(0)

        viewModel.setBrushMode(BrushMode.RESTORE)
        viewModel.applyBrushStroke(listOf(BrushPoint(48f, 48f)))
        assertThat(Color.alpha(requireNotNull(viewModel.previewBitmap.value).getPixel(48, 48)))
            .isEqualTo(255)
        assertThat(viewModel.uiState.value.undoCount).isEqualTo(2)
        assertThat(viewModel.uiState.value.canRedo).isFalse()
    }

    @Test
    fun outlineAndTextOverlayStateUpdatesRespectConstraintsAnd4OflFonts(): Unit = runBlocking {
        val viewModel = createViewModel(
            segmenterBackend = FakeSegmenterBackend { bitmap ->
                SegmenterOutput(foregroundBitmap = createSolidBitmap(bitmap.width, bitmap.height, Color.GREEN))
            }
        )

        viewModel.importImageFromBytes(createPngBytes(64, 64, Color.GREEN))
        waitForState(viewModel) { it.hasImportedImage && !it.isSegmenting }
        viewModel.goToStep(StickerStudioStep.OUTLINE_AND_TEXT)

        viewModel.setOutlineWidthPx(40)
        assertThat(viewModel.uiState.value.outlineWidthPx).isEqualTo(StickerOutlineRenderer.MAX_OUTLINE_PX)
        viewModel.setOutlineWidthPx(-10)
        assertThat(viewModel.uiState.value.outlineWidthPx).isEqualTo(StickerOutlineRenderer.MIN_OUTLINE_PX)
        viewModel.setOutlineWidthPx(14)
        assertThat(viewModel.uiState.value.outlineWidthPx).isEqualTo(14)

        assertThat(OutlineColorPreset.entries).hasSize(8)
        OutlineColorPreset.entries.forEach { preset ->
            viewModel.selectOutlineColor(preset)
            assertThat(viewModel.uiState.value.outlineColorPreset).isEqualTo(preset)
        }

        // Max 3 text layers + 4 OFL fonts.
        viewModel.addTextLayer("Lớp một")
        viewModel.addTextLayer("Lớp hai")
        viewModel.addTextLayer("Lớp ba")
        viewModel.addTextLayer("Vượt quá 3")
        assertThat(viewModel.uiState.value.textOverlayState.layers).hasSize(TextOverlayState.MAX_LAYERS)

        viewModel.updateActiveTextContent("Hết cứu thật rồi")
        assertThat(StudioFont.entries).hasSize(4)
        StudioFont.entries.forEach { font ->
            viewModel.selectActiveTextFont(font)
            assertThat(viewModel.uiState.value.activeTextLayer?.font).isEqualTo(font)
        }

        viewModel.selectActiveTextColor(OutlineColorPreset.YELLOW.colorArgb)
        viewModel.setActiveTextStrokeEnabled(false)
        viewModel.updateActiveTextTransform(offsetX = 12f, offsetY = -30f, scale = 1.5f, rotationDegrees = 10f)

        val active = requireNotNull(viewModel.uiState.value.activeTextLayer)
        assertThat(active.text).isEqualTo("Hết cứu thật rồi")
        assertThat(active.colorArgb).isEqualTo(OutlineColorPreset.YELLOW.colorArgb)
        assertThat(active.strokeEnabled).isFalse()
        assertThat(active.offsetX).isEqualTo(12f)
        assertThat(active.offsetY).isEqualTo(-30f)
        assertThat(active.scale).isEqualTo(1.5f)
        assertThat(active.rotationDegrees).isEqualTo(10f)

        viewModel.removeTextLayer(active.id)
        assertThat(viewModel.uiState.value.textOverlayState.layers).hasSize(2)
    }

    @Test
    fun saveStickerExportsWebpAndPersistsToStickerRepositoryDatabase(): Unit = runBlocking {
        val viewModel = createViewModel(
            segmenterBackend = FakeSegmenterBackend { bitmap ->
                SegmenterOutput(foregroundBitmap = createSolidBitmap(bitmap.width, bitmap.height, Color.BLUE))
            },
            launchSource = StickerStudioActivity.SOURCE_COMPANION_APP
        )

        viewModel.importImageFromBytes(createPngBytes(120, 120, Color.BLUE))
        waitForState(viewModel) { it.hasImportedImage && !it.isSegmenting }

        viewModel.setOutlineWidthPx(10)
        viewModel.selectOutlineColor(OutlineColorPreset.YELLOW)
        viewModel.addTextLayer("Quá đỉnh!")
        viewModel.selectActiveTextFont(StudioFont.BALOO_2_EXTRABOLD)

        viewModel.createCustomPack("Meme Lớp Học")
        val withCustomPack = waitForState(viewModel) { state ->
            state.selectedPackName == "Meme Lớp Học" &&
                state.selectedPackId != StickerRepository.DEFAULT_CUSTOM_PACK_ID
        }
        val targetPackId = withCustomPack.selectedPackId
        assertThat(targetPackId).startsWith("custom_")

        viewModel.updateTagsInput("hết cứu, đi làm, meme")
        viewModel.saveSticker()

        val savedState = waitForState(viewModel) { !it.isSaving && it.savedStickerId != null }
        assertThat(savedState.saveErrorMessage).isNull()
        assertThat(savedState.closeAfterSave).isFalse()
        assertThat(savedState.savedPackName).isEqualTo("Meme Lớp Học")

        val savedId = requireNotNull(savedState.savedStickerId)
        val persisted = stickerRepository.getStickerById(savedId)
        assertThat(persisted).isNotNull()
        val entity = requireNotNull(persisted)
        assertThat(entity.packId).isEqualTo(targetPackId)
        assertThat(entity.width).isEqualTo(WebpStickerExporter.OUTPUT_SIZE_PX)
        assertThat(entity.height).isEqualTo(WebpStickerExporter.OUTPUT_SIZE_PX)
        assertThat(entity.sizeBytes).isAtMost(WebpStickerExporter.MAX_OUTPUT_BYTES.toLong())
        assertThat(entity.tagsNormalized).contains("het cuu")
        assertThat(stickerFileStore.resolveRelativeFile(entity.filePath).isFile).isTrue()

        val updatedPack = stickerRepository.getPackById(targetPackId)
        assertThat(updatedPack?.stickerCount).isEqualTo(1)
    }

    @Test
    fun saveStickerFromImeDrawerEmitsCloseAfterSaveTrue(): Unit = runBlocking {
        val viewModel = createViewModel(
            segmenterBackend = FakeSegmenterBackend { bitmap ->
                SegmenterOutput(foregroundBitmap = createSolidBitmap(bitmap.width, bitmap.height, Color.CYAN))
            },
            launchSource = StickerStudioActivity.SOURCE_IME_DRAWER
        )

        viewModel.importImageFromBytes(createPngBytes(80, 80, Color.CYAN))
        waitForState(viewModel) { it.hasImportedImage && !it.isSegmenting }

        viewModel.updateTagsInput("nhanh gọn")
        viewModel.saveSticker()

        val savedState = waitForState(viewModel) { !it.isSaving && it.savedStickerId != null }
        assertThat(savedState.closeAfterSave).isTrue()

        val persisted = stickerRepository.getStickerById(requireNotNull(savedState.savedStickerId))
        assertThat(persisted).isNotNull()
        assertThat(persisted?.packId).isEqualTo(StickerRepository.DEFAULT_CUSTOM_PACK_ID)

        val intent = StickerStudioActivity.createIntent(
            context = context,
            source = StickerStudioActivity.SOURCE_IME_DRAWER,
            packId = "custom_default"
        )
        assertThat(intent.getStringExtra(StickerStudioActivity.EXTRA_SOURCE))
            .isEqualTo(StickerStudioActivity.SOURCE_IME_DRAWER)
        assertThat(intent.getStringExtra(StickerStudioActivity.EXTRA_PACK_ID))
            .isEqualTo("custom_default")
    }

    @Test
    fun composeStudioScreenRendersManualFallbackBannerAndControls() {
        var undoClicked = false
        val preview = createSolidBitmap(64, 64, Color.BLUE)
        try {
            composeTestRule.setContent {
                KmojiTheme(darkTheme = false) {
                    StickerStudioScreenContent(
                        uiState = StickerStudioUiState(
                            currentStep = StickerStudioStep.BRUSH_MASK,
                            hasImportedImage = true,
                            isManualCutoutMode = true,
                            segmentationErrorCode = SubjectSegmenterHelper.ERROR_CODE_NO_GMS,
                            segmentationNotice = SubjectSegmenterHelper.ERROR_MESSAGE_NO_GMS,
                            canUndo = true,
                            canRedo = false,
                            undoCount = 2
                        ),
                        previewBitmap = preview,
                        outlinedPreviewBitmap = null,
                        actions = StickerStudioActions(onUndo = { undoClicked = true })
                    )
                }
            }

            composeTestRule.onNodeWithTag("studio_manual_fallback_banner").assertIsDisplayed()
            composeTestRule.onNodeWithTag("studio_magnifier_preview").assertIsDisplayed()
            composeTestRule.onNodeWithTag("studio_content_list")
                .performScrollToNode(hasTestTag("studio_brush_controls_card"))
            composeTestRule.onNodeWithTag("studio_undo_button").assertIsEnabled().performClick()
            composeTestRule.onNodeWithTag("studio_redo_button").assertIsNotEnabled()
            assertThat(undoClicked).isTrue()
        } finally {
            preview.recycle()
        }
    }

    @Test
    fun composeStudioScreenRendersOutlineFontsAndSaveSheet() {
        var selectedColor: OutlineColorPreset? = null
        var selectedFont: StudioFont? = null
        val preview = createSolidBitmap(64, 64, Color.GREEN)
        val layer = TextOverlayLayer(id = "l1", text = "Xin chào")
        try {
            composeTestRule.setContent {
                KmojiTheme(darkTheme = true) {
                    StickerStudioScreenContent(
                        uiState = StickerStudioUiState(
                            currentStep = StickerStudioStep.OUTLINE_AND_TEXT,
                            hasImportedImage = true,
                            textOverlayState = TextOverlayState(layers = listOf(layer)),
                            activeTextLayerId = layer.id
                        ),
                        previewBitmap = preview,
                        outlinedPreviewBitmap = preview,
                        actions = StickerStudioActions(
                            onSelectOutlineColor = { selectedColor = it },
                            onSelectTextFont = { selectedFont = it }
                        )
                    )
                }
            }

            composeTestRule.onNodeWithTag("studio_outline_readout").assertIsDisplayed()
            composeTestRule.onNodeWithTag("studio_border_color_yellow").performClick()
            assertThat(selectedColor).isEqualTo(OutlineColorPreset.YELLOW)

            composeTestRule.onNodeWithTag("studio_content_list")
                .performScrollToNode(hasTestTag("studio_text_overlay_card"))
            composeTestRule.onNodeWithTag("studio_font_baloo2_extrabold").performClick()
            assertThat(selectedFont).isEqualTo(StudioFont.BALOO_2_EXTRABOLD)
            composeTestRule.onNodeWithText("Chèn chữ Tiếng Việt (1/3)").assertIsDisplayed()
        } finally {
            preview.recycle()
        }
    }

    @Test
    fun importFromUriCleansUpTemporaryCameraFile(): Unit = runBlocking {
        val tempFile = tempFolder.newFile("camera_temp.png")
        tempFile.writeBytes(createPngBytes(48, 48, Color.YELLOW))
        val viewModel = createViewModel(
            segmenterBackend = FakeSegmenterBackend { bitmap ->
                SegmenterOutput(foregroundBitmap = createSolidBitmap(bitmap.width, bitmap.height, Color.YELLOW))
            }
        )

        viewModel.importImageFromUri(Uri.fromFile(tempFile), tempFileToCleanup = tempFile)
        waitForState(viewModel) { it.hasImportedImage && !it.isSegmenting }

        assertThat(tempFile.exists()).isFalse()
    }

    private fun createViewModel(
        segmenterBackend: SegmenterBackend,
        launchSource: String? = null,
        initialPackId: String? = null
    ): StickerStudioViewModel {
        return StickerStudioViewModel(
            stickerRepository = stickerRepository,
            imageImporter = DefaultStudioImageImporter(context, ImageImportHelper()),
            segmenterHelper = SubjectSegmenterHelper(backend = segmenterBackend),
            maskEngineFactory = { original, masked ->
                MaskBrushEngine(originalBitmap = original, initialMaskedBitmap = masked)
            },
            outlineRenderer = StickerOutlineRenderer,
            webpStickerExporter = WebpStickerExporter(),
            tempExportDir = tempExportDir,
            launchSource = launchSource,
            initialPackId = initialPackId,
            ioDispatcher = Dispatchers.Unconfined,
            overrideScope = testScope
        )
    }

    private suspend fun waitForState(
        viewModel: StickerStudioViewModel,
        predicate: (StickerStudioUiState) -> Boolean
    ): StickerStudioUiState = withTimeout(STATE_TIMEOUT_MS) {
        viewModel.uiState.first(predicate)
    }

    private fun createSolidBitmap(width: Int, height: Int, color: Int): Bitmap {
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            eraseColor(color)
        }
    }

    private fun createPngBytes(width: Int, height: Int, color: Int): ByteArray {
        val bmp = createSolidBitmap(width, height, color)
        return try {
            ByteArrayOutputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
        } finally {
            bmp.recycle()
        }
    }

    private class FakeSegmenterBackend(
        private val handler: suspend (Bitmap) -> SegmenterOutput
    ) : SegmenterBackend {
        override suspend fun process(bitmap: Bitmap): SegmenterOutput = handler(bitmap)
    }

    private companion object {
        const val STATE_TIMEOUT_MS = 3_000L
    }
}
