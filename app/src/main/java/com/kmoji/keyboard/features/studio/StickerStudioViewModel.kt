@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.features.studio

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kmoji.keyboard.R
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import com.kmoji.keyboard.data.repository.StickerRepository
import com.kmoji.keyboard.di.AppContainer
import com.kmoji.keyboard.security.InputSanitizer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private const val SOURCE_TYPE_CUSTOM = "CUSTOM"
private const val DEFAULT_TEXT_LAYER_CONTENT = "Hết cứu rồi!"
private const val SEGMENT_SUCCESS_NOTICE =
    "Đã tách nền chủ thể tự động. Bạn có thể tinh chỉnh thêm bằng cọ."
private const val MANUAL_CUTOUT_READY_NOTICE =
    "Đang ở chế độ cắt thủ công. Dùng cọ Tẩy/Khôi phục để chỉnh vùng ảnh."

enum class StickerStudioStep {
    PICK_IMAGE,
    SEGMENT,
    BRUSH_MASK,
    OUTLINE_AND_TEXT,
    SAVE_SHEET
}

@Immutable
data class StudioPackOption(
    val packId: String,
    val name: String,
    val stickerCount: Int = 0
)

@Immutable
data class StickerStudioUiState(
    val currentStep: StickerStudioStep = StickerStudioStep.PICK_IMAGE,
    val hasImportedImage: Boolean = false,
    val isImporting: Boolean = false,
    val importNotice: String? = null,
    val importErrorMessage: String? = null,
    val isSegmenting: Boolean = false,
    val aiSegmentationSucceeded: Boolean = false,
    val isManualCutoutMode: Boolean = false,
    val segmentationNotice: String? = null,
    val segmentationErrorCode: String? = null,
    val brushMode: BrushMode = BrushMode.ERASE,
    val brushSizePx: Float = MaskBrushEngine.DEFAULT_BRUSH_SIZE_PX,
    val magnifierEnabled: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoCount: Int = 0,
    val redoCount: Int = 0,
    val previewRevision: Int = 0,
    val outlineWidthPx: Int = StickerOutlineRenderer.DEFAULT_OUTLINE_PX,
    val outlineColorPreset: OutlineColorPreset = OutlineColorPreset.WHITE,
    val textOverlayState: TextOverlayState = TextOverlayState(),
    val activeTextLayerId: String? = null,
    val customPacks: List<StudioPackOption> = listOf(DEFAULT_PACK_OPTION),
    val selectedPackId: String = StickerRepository.DEFAULT_CUSTOM_PACK_ID,
    val packCreateErrorMessage: String? = null,
    val tagsInput: String = "",
    val isSaving: Boolean = false,
    val savedStickerId: String? = null,
    val savedPackName: String? = null,
    val saveErrorMessage: String? = null,
    val closeAfterSave: Boolean = false,
    val launchSource: String? = null
) {
    val activeTextLayer: TextOverlayLayer?
        get() = textOverlayState.layers.firstOrNull { it.id == activeTextLayerId }
            ?: textOverlayState.layers.firstOrNull()

    val selectedPackName: String
        get() = customPacks.firstOrNull { it.packId == selectedPackId }?.name
            ?: StickerRepository.DEFAULT_CUSTOM_PACK_NAME

    companion object {
        val DEFAULT_PACK_OPTION = StudioPackOption(
            packId = StickerRepository.DEFAULT_CUSTOM_PACK_ID,
            name = StickerRepository.DEFAULT_CUSTOM_PACK_NAME
        )
    }
}

interface StudioImageImporter {
    fun importFromUri(uri: Uri): ImageImportResult
    fun importFromBytes(bytes: ByteArray): ImageImportResult
}

class DefaultStudioImageImporter(
    context: Context,
    private val helper: ImageImportHelper
) : StudioImageImporter {
    private val appContext: Context = context.applicationContext ?: context

    override fun importFromUri(uri: Uri): ImageImportResult = helper.importFromUri(appContext, uri)

    override fun importFromBytes(bytes: ByteArray): ImageImportResult = helper.importFromBytes(bytes)
}

@Suppress("LongParameterList")
class StickerStudioViewModel(
    private val stickerRepository: StickerRepository,
    private val imageImporter: StudioImageImporter,
    private val segmenterHelper: SubjectSegmenterHelper,
    private val maskEngineFactory: (Bitmap, Bitmap) -> MaskBrushEngine,
    private val outlineRenderer: StickerOutlineRenderer,
    private val webpStickerExporter: WebpStickerExporter,
    private val tempExportDir: File,
    private val typefaceProvider: (StudioFont) -> Typeface = { Typeface.DEFAULT_BOLD },
    private val launchSource: String? = null,
    initialPackId: String? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val overrideScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope
        get() = overrideScope ?: viewModelScope

    private val sanitizedInitialPackId: String? = initialPackId
        ?.takeIf { InputSanitizer.validatePackId(it) }

    private val _uiState = MutableStateFlow(
        StickerStudioUiState(
            selectedPackId = sanitizedInitialPackId ?: StickerRepository.DEFAULT_CUSTOM_PACK_ID,
            launchSource = launchSource
        )
    )
    val uiState: StateFlow<StickerStudioUiState> = _uiState.asStateFlow()

    private val _previewBitmap = MutableStateFlow<Bitmap?>(null)
    val previewBitmap: StateFlow<Bitmap?> = _previewBitmap.asStateFlow()

    private val _outlinedPreviewBitmap = MutableStateFlow<Bitmap?>(null)
    val outlinedPreviewBitmap: StateFlow<Bitmap?> = _outlinedPreviewBitmap.asStateFlow()

    private var originalBitmap: Bitmap? = null
    private var segmentedBitmap: Bitmap? = null
    private var maskBrushEngine: MaskBrushEngine? = null
    private var nextLayerNumber: Int = 1

    private var importJob: Job? = null
    private var segmentationJob: Job? = null
    private var outlinePreviewJob: Job? = null
    private var saveJob: Job? = null

    init {
        observeCustomPacks()
    }

    fun importImageFromUri(uri: Uri, tempFileToCleanup: File? = null) {
        startImageImport {
            try {
                imageImporter.importFromUri(uri)
            } finally {
                tempFileToCleanup?.delete()
            }
        }
    }

    fun importImageFromBytes(bytes: ByteArray) {
        startImageImport { imageImporter.importFromBytes(bytes) }
    }

    fun retrySegmentation() {
        val source = originalBitmap ?: return
        if (!source.isRecycled) runAutoSegmentation(source)
    }

    fun useOriginalWithoutSegmentation() {
        val source = originalBitmap ?: return
        if (source.isRecycled) return
        segmentationJob?.cancel()
        replaceMaskEngine(original = source, initialMasked = source)
        _uiState.update { state ->
            state.copy(
                isSegmenting = false,
                aiSegmentationSucceeded = false,
                isManualCutoutMode = false,
                segmentationErrorCode = null,
                segmentationNotice = "Đang dùng ảnh gốc chưa tách nền.",
                savedStickerId = null,
                saveErrorMessage = null
            )
        }
    }

    fun switchToManualCutoutMode() {
        val source = originalBitmap ?: return
        if (source.isRecycled) return
        segmentationJob?.cancel()
        if (maskBrushEngine == null) replaceMaskEngine(original = source, initialMasked = source)
        _uiState.update { state ->
            state.copy(
                currentStep = StickerStudioStep.BRUSH_MASK,
                isSegmenting = false,
                isManualCutoutMode = true,
                segmentationNotice = state.segmentationNotice ?: MANUAL_CUTOUT_READY_NOTICE,
                savedStickerId = null,
                saveErrorMessage = null
            )
        }
    }

    fun goToStep(step: StickerStudioStep) {
        val current = _uiState.value
        val lockedWithoutImage = step != StickerStudioStep.PICK_IMAGE && !current.hasImportedImage
        if (lockedWithoutImage || current.isImporting || current.isSaving) {
            return
        }
        _uiState.update { it.copy(currentStep = step, saveErrorMessage = null) }
        if (step == StickerStudioStep.OUTLINE_AND_TEXT || step == StickerStudioStep.SAVE_SHEET) {
            refreshOutlinedPreview()
        }
    }

    fun nextStep() {
        val current = _uiState.value
        val isBusy = current.isImporting || current.isSegmenting || current.isSaving
        if (isBusy || (current.currentStep == StickerStudioStep.PICK_IMAGE && !current.hasImportedImage)) {
            return
        }
        val steps = StickerStudioStep.entries
        val nextIndex = steps.indexOf(current.currentStep) + 1
        if (nextIndex in steps.indices) goToStep(steps[nextIndex])
    }

    fun previousStep() {
        val current = _uiState.value
        if (current.isImporting || current.isSaving) return
        val steps = StickerStudioStep.entries
        val prevIndex = steps.indexOf(current.currentStep) - 1
        if (prevIndex >= 0) goToStep(steps[prevIndex])
    }

    fun setBrushMode(mode: BrushMode) = _uiState.update { it.copy(brushMode = mode) }

    fun setBrushSizePx(rawSizePx: Float) =
        _uiState.update { it.copy(brushSizePx = MaskBrushEngine.clampBrushSize(rawSizePx)) }

    fun setMagnifierEnabled(enabled: Boolean) = _uiState.update { it.copy(magnifierEnabled = enabled) }

    fun applyBrushStroke(points: List<BrushPoint>) {
        val engine = maskBrushEngine ?: return
        if (points.isEmpty()) return
        val current = _uiState.value
        val clamped = engine.applyStroke(points, current.brushMode, current.brushSizePx)
        publishMaskSnapshot(engine = engine, clampedBrushSize = clamped)
    }

    fun undo() {
        val engine = maskBrushEngine ?: return
        if (engine.undo()) publishMaskSnapshot(engine = engine)
    }

    fun redo() {
        val engine = maskBrushEngine ?: return
        if (engine.redo()) publishMaskSnapshot(engine = engine)
    }

    fun setOutlineWidthPx(widthPx: Int) {
        val clamped = StickerOutlineRenderer.clampWidth(widthPx)
        _uiState.update { it.copy(outlineWidthPx = clamped, savedStickerId = null, saveErrorMessage = null) }
        refreshOutlinedPreview()
    }

    fun selectOutlineColor(preset: OutlineColorPreset) {
        _uiState.update { it.copy(outlineColorPreset = preset, savedStickerId = null, saveErrorMessage = null) }
        refreshOutlinedPreview()
    }

    fun addTextLayer(initialText: String = DEFAULT_TEXT_LAYER_CONTENT) {
        val current = _uiState.value
        if (current.textOverlayState.layers.size >= TextOverlayState.MAX_LAYERS) return
        val layerId = "text_layer_$nextLayerNumber"
        nextLayerNumber += 1
        val newLayer = TextOverlayLayer(
            id = layerId,
            text = initialText,
            font = StudioFont.BE_VIETNAM_PRO_BOLD,
            colorArgb = OutlineColorPreset.WHITE.colorArgb,
            strokeEnabled = true
        )
        current.textOverlayState.addLayer(newLayer).onSuccess { updatedOverlay ->
            _uiState.update {
                it.copy(
                    textOverlayState = updatedOverlay,
                    activeTextLayerId = layerId,
                    savedStickerId = null,
                    saveErrorMessage = null
                )
            }
        }
    }

    fun selectTextLayer(layerId: String) {
        if (_uiState.value.textOverlayState.layers.any { it.id == layerId }) {
            _uiState.update { it.copy(activeTextLayerId = layerId) }
        }
    }

    fun removeTextLayer(layerId: String) {
        _uiState.update { state ->
            val updated = state.textOverlayState.removeLayer(layerId)
            val nextActive = if (state.activeTextLayerId == layerId) {
                updated.layers.firstOrNull()?.id
            } else {
                state.activeTextLayerId
            }
            state.copy(
                textOverlayState = updated,
                activeTextLayerId = nextActive,
                savedStickerId = null,
                saveErrorMessage = null
            )
        }
    }

    fun updateActiveTextContent(text: String) = updateActiveLayer { it.copy(text = text) }

    fun selectActiveTextFont(font: StudioFont) = updateActiveLayer { it.copy(font = font) }

    fun selectActiveTextColor(colorArgb: Int) {
        val strokeColor = if (colorArgb == OutlineColorPreset.BLACK.colorArgb) {
            OutlineColorPreset.WHITE.colorArgb
        } else {
            OutlineColorPreset.BLACK.colorArgb
        }
        updateActiveLayer { it.copy(colorArgb = colorArgb, strokeColorArgb = strokeColor) }
    }

    fun setActiveTextStrokeEnabled(enabled: Boolean) = updateActiveLayer { it.copy(strokeEnabled = enabled) }

    fun updateActiveTextTransform(
        offsetX: Float,
        offsetY: Float,
        scale: Float,
        rotationDegrees: Float
    ) {
        val activeId = _uiState.value.activeTextLayer?.id ?: return
        _uiState.update { state ->
            val updated = state.textOverlayState.updateTransform(
                layerId = activeId,
                offsetX = offsetX,
                offsetY = offsetY,
                scale = scale,
                rotationDegrees = rotationDegrees
            )
            state.copy(textOverlayState = updated, savedStickerId = null, saveErrorMessage = null)
        }
    }

    fun selectTargetPack(packId: String) {
        if (!InputSanitizer.validatePackId(packId)) return
        _uiState.update { it.copy(selectedPackId = packId, savedStickerId = null, saveErrorMessage = null) }
    }

    fun createCustomPack(rawName: String) {
        scope.launch {
            stickerRepository.createCustomPack(rawName)
                .onSuccess { created ->
                    _uiState.update { state ->
                        state.copy(
                            customPacks = ensurePackPresent(state.customPacks, created),
                            selectedPackId = created.packId,
                            packCreateErrorMessage = null,
                            saveErrorMessage = null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(packCreateErrorMessage = mapPackCreateError(error)) }
                }
        }
    }

    fun updateTagsInput(tags: String) =
        _uiState.update { it.copy(tagsInput = tags, savedStickerId = null, saveErrorMessage = null) }

    fun saveSticker() {
        val engine = maskBrushEngine
        val snapshotState = _uiState.value
        if (engine == null || snapshotState.isSaving) return
        val sourceCopy = safeCopyBitmap(engine.currentBitmap()) ?: return

        saveJob?.cancel()
        saveJob = scope.launch {
            _uiState.update { it.copy(isSaving = true, saveErrorMessage = null) }
            val result = withContext(ioDispatcher) { exportAndPersistSticker(sourceCopy, snapshotState) }
            if (!sourceCopy.isRecycled) sourceCopy.recycle()
            result.onSuccess { savedEntity ->
                val shouldClose = launchSource == StickerStudioActivity.SOURCE_IME_DRAWER
                _uiState.update { state ->
                    state.copy(
                        isSaving = false,
                        savedStickerId = savedEntity.stickerId,
                        savedPackName = state.selectedPackName,
                        saveErrorMessage = null,
                        closeAfterSave = shouldClose
                    )
                }
            }.onFailure { error ->
                _uiState.update { it.copy(isSaving = false, saveErrorMessage = mapSaveErrorMessage(error)) }
            }
        }
    }

    fun resetForNewSticker() {
        cancelRunningJobs()
        releaseSessionBitmaps()
        _previewBitmap.value = null
        _outlinedPreviewBitmap.value = null
        nextLayerNumber = 1
        _uiState.update { current ->
            StickerStudioUiState(
                customPacks = current.customPacks,
                selectedPackId = current.selectedPackId,
                launchSource = current.launchSource
            )
        }
    }

    fun dismissError() {
        _uiState.update {
            it.copy(importErrorMessage = null, packCreateErrorMessage = null, saveErrorMessage = null)
        }
    }

    override fun onCleared() {
        cancelRunningJobs()
        releaseSessionBitmaps()
        segmenterHelper.close()
        super.onCleared()
    }

    private fun cancelRunningJobs() {
        importJob?.cancel()
        segmentationJob?.cancel()
        outlinePreviewJob?.cancel()
        saveJob?.cancel()
    }

    private fun observeCustomPacks() {
        scope.launch {
            stickerRepository.observeAllPacks().collect { allPacks ->
                val options = buildCustomPackOptions(allPacks)
                _uiState.update { state ->
                    val resolved = if (options.any { it.packId == state.selectedPackId }) {
                        state.selectedPackId
                    } else {
                        StickerRepository.DEFAULT_CUSTOM_PACK_ID
                    }
                    state.copy(customPacks = options, selectedPackId = resolved)
                }
            }
        }
    }

    private fun startImageImport(importBlock: () -> ImageImportResult) {
        importJob?.cancel()
        segmentationJob?.cancel()
        outlinePreviewJob?.cancel()
        importJob = scope.launch {
            _uiState.update {
                it.copy(isImporting = true, importErrorMessage = null, saveErrorMessage = null, savedStickerId = null)
            }
            when (val result = withContext(ioDispatcher) { importBlock() }) {
                is ImageImportResult.Error -> _uiState.update {
                    it.copy(isImporting = false, importErrorMessage = result.userMessage)
                }
                is ImageImportResult.Success -> applyImportedBitmap(result.bitmap)
            }
        }
    }

    private fun applyImportedBitmap(imported: Bitmap) {
        releaseSessionBitmaps()
        originalBitmap = imported
        replaceMaskEngine(original = imported, initialMasked = imported)
        _uiState.update { state ->
            state.copy(
                currentStep = StickerStudioStep.SEGMENT,
                hasImportedImage = true,
                isImporting = false,
                importNotice = "Đã nạp ảnh (${imported.width}x${imported.height}px).",
                importErrorMessage = null,
                isSegmenting = false,
                aiSegmentationSucceeded = false,
                isManualCutoutMode = false,
                segmentationNotice = null,
                segmentationErrorCode = null,
                savedStickerId = null,
                saveErrorMessage = null,
                closeAfterSave = false
            )
        }
        runAutoSegmentation(imported)
    }

    private fun runAutoSegmentation(source: Bitmap) {
        segmentationJob?.cancel()
        segmentationJob = scope.launch {
            _uiState.update { it.copy(isSegmenting = true, segmentationNotice = null, segmentationErrorCode = null) }
            val result = withContext(ioDispatcher) { segmenterHelper.segment(source) }
            if (originalBitmap !== source || source.isRecycled) return@launch
            when (result) {
                is SegmentationResult.Success -> applySegmentationSuccess(source, result.foregroundBitmap)
                is SegmentationResult.FallbackToManual -> applySegmentationFallback(source, result)
            }
        }
    }

    private fun applySegmentationSuccess(source: Bitmap, foreground: Bitmap) {
        val aligned = alignForegroundDimensions(source, foreground)
        recyclePreviousSegmented(aligned)
        segmentedBitmap = aligned
        replaceMaskEngine(original = source, initialMasked = aligned)
        _uiState.update {
            it.copy(
                isSegmenting = false,
                aiSegmentationSucceeded = true,
                isManualCutoutMode = false,
                segmentationErrorCode = null,
                segmentationNotice = SEGMENT_SUCCESS_NOTICE
            )
        }
    }

    private fun applySegmentationFallback(
        source: Bitmap,
        fallback: SegmentationResult.FallbackToManual
    ) {
        replaceMaskEngine(original = source, initialMasked = source)
        val shouldEnterManualBrush = fallback.errorCode == SubjectSegmenterHelper.ERROR_CODE_NO_GMS
        _uiState.update { state ->
            state.copy(
                currentStep = if (shouldEnterManualBrush) StickerStudioStep.BRUSH_MASK else state.currentStep,
                isSegmenting = false,
                aiSegmentationSucceeded = false,
                isManualCutoutMode = true,
                segmentationErrorCode = fallback.errorCode,
                segmentationNotice = fallback.userMessage
            )
        }
    }

    private fun replaceMaskEngine(original: Bitmap, initialMasked: Bitmap) {
        maskBrushEngine?.dispose()
        val created = maskEngineFactory(original, initialMasked)
        maskBrushEngine = created
        publishMaskSnapshot(engine = created)
    }

    private fun publishMaskSnapshot(engine: MaskBrushEngine, clampedBrushSize: Float? = null) {
        _previewBitmap.value = safeCopyBitmap(engine.currentBitmap())
        _uiState.update { state ->
            state.copy(
                brushSizePx = clampedBrushSize ?: state.brushSizePx,
                canUndo = engine.canUndo,
                canRedo = engine.canRedo,
                undoCount = engine.undoCount,
                redoCount = engine.redoCount,
                previewRevision = state.previewRevision + 1,
                savedStickerId = null,
                saveErrorMessage = null
            )
        }
        val step = _uiState.value.currentStep
        if (step == StickerStudioStep.OUTLINE_AND_TEXT || step == StickerStudioStep.SAVE_SHEET) {
            refreshOutlinedPreview()
        }
    }

    private fun refreshOutlinedPreview() {
        val base = _previewBitmap.value ?: return
        val widthPx = _uiState.value.outlineWidthPx
        val colorArgb = _uiState.value.outlineColorPreset.colorArgb
        outlinePreviewJob?.cancel()
        if (widthPx <= 0) {
            _outlinedPreviewBitmap.value = base
            return
        }
        val baseCopy = safeCopyBitmap(base) ?: return
        outlinePreviewJob = scope.launch {
            val rendered = withContext(ioDispatcher) {
                try {
                    outlineRenderer.renderOutline(baseCopy, widthPx, colorArgb)
                } finally {
                    if (!baseCopy.isRecycled) baseCopy.recycle()
                }
            }
            _outlinedPreviewBitmap.value = rendered
        }
    }

    private fun updateActiveLayer(transform: (TextOverlayLayer) -> TextOverlayLayer) {
        val activeId = _uiState.value.activeTextLayer?.id ?: return
        _uiState.update { state ->
            state.copy(
                textOverlayState = state.textOverlayState.updateLayer(activeId, transform),
                savedStickerId = null,
                saveErrorMessage = null
            )
        }
    }

    private suspend fun exportAndPersistSticker(
        sourceBitmap: Bitmap,
        snapshotState: StickerStudioUiState
    ): Result<StickerEntity> {
        if (!tempExportDir.exists()) tempExportDir.mkdirs()
        val tempFile = File(tempExportDir, "studio_export_${UUID.randomUUID().toString().replace("-", "")}.webp")
        return try {
            val exportResult = webpStickerExporter.export(
                ExportRequest(
                    source = sourceBitmap,
                    outputFile = tempFile,
                    outlineWidthPx = snapshotState.outlineWidthPx,
                    outlineColorArgb = snapshotState.outlineColorPreset.colorArgb,
                    textOverlay = snapshotState.textOverlayState,
                    typefaceProvider = typefaceProvider
                )
            )
            val exported = exportResult.getOrElse { return Result.failure(it) }
            stickerRepository.saveCustomSticker(
                packId = snapshotState.selectedPackId,
                sourceWebpFile = exported.file,
                tagsRaw = snapshotState.tagsInput,
                width = exported.width,
                height = exported.height
            )
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    private fun releaseSessionBitmaps() {
        maskBrushEngine?.dispose()
        maskBrushEngine = null
        val prevSegmented = segmentedBitmap
        val prevOriginal = originalBitmap
        segmentedBitmap = null
        originalBitmap = null
        if (prevSegmented != null && prevSegmented !== prevOriginal && !prevSegmented.isRecycled) {
            prevSegmented.recycle()
        }
        if (prevOriginal != null && !prevOriginal.isRecycled) prevOriginal.recycle()
    }

    private fun recyclePreviousSegmented(next: Bitmap) {
        val prev = segmentedBitmap ?: return
        val isDistinct = prev !== next && prev !== originalBitmap
        if (isDistinct && !prev.isRecycled) {
            prev.recycle()
        }
    }

    companion object {
        fun factory(
            appContainer: AppContainer,
            launchSource: String? = null,
            initialPackId: String? = null
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = appContainer.applicationContext
                StickerStudioViewModel(
                    stickerRepository = appContainer.stickerRepository,
                    imageImporter = DefaultStudioImageImporter(appContext, appContainer.createImageImportHelper()),
                    segmenterHelper = appContainer.createSubjectSegmenterHelper(),
                    maskEngineFactory = { orig, masked -> appContainer.createMaskBrushEngine(orig, masked) },
                    outlineRenderer = appContainer.createStickerOutlineRenderer(),
                    webpStickerExporter = appContainer.createWebpStickerExporter(),
                    tempExportDir = File(appContext.cacheDir, "studio_export"),
                    typefaceProvider = { font -> resolveStudioTypeface(appContext, font) },
                    launchSource = launchSource,
                    initialPackId = initialPackId
                )
            }
        }
    }
}

private fun buildCustomPackOptions(allPacks: List<StickerPackEntity>): List<StudioPackOption> {
    val mapped = allPacks
        .filter { it.sourceType == SOURCE_TYPE_CUSTOM }
        .map { StudioPackOption(packId = it.packId, name = it.name, stickerCount = it.stickerCount) }
    val hasDefault = mapped.any { it.packId == StickerRepository.DEFAULT_CUSTOM_PACK_ID }
    return if (hasDefault) mapped else listOf(StickerStudioUiState.DEFAULT_PACK_OPTION) + mapped
}

private fun ensurePackPresent(
    existing: List<StudioPackOption>,
    created: StickerPackEntity
): List<StudioPackOption> {
    if (existing.any { it.packId == created.packId }) return existing
    return existing + StudioPackOption(created.packId, created.name, created.stickerCount)
}

private fun alignForegroundDimensions(source: Bitmap, foreground: Bitmap): Bitmap {
    if (foreground.width == source.width && foreground.height == source.height) return foreground
    val scaled = Bitmap.createScaledBitmap(foreground, source.width, source.height, true)
    if (scaled !== foreground && !foreground.isRecycled) foreground.recycle()
    return scaled
}

private fun safeCopyBitmap(source: Bitmap): Bitmap? {
    if (source.isRecycled) return null
    return source.copy(Bitmap.Config.ARGB_8888, false)
}

private fun mapPackCreateError(error: Throwable): String {
    val message = error.message.orEmpty()
    return when {
        message.contains("blank", ignoreCase = true) -> "Tên bộ sticker không được để trống."
        message.contains("exceeds", ignoreCase = true) ->
            "Tên bộ sticker tối đa ${StickerRepository.MAX_PACK_NAME_LENGTH} ký tự."
        else -> "Không thể tạo bộ sticker mới. Vui lòng thử lại."
    }
}

private fun mapSaveErrorMessage(error: Throwable): String {
    return when {
        error.message == StickerRepository.ERROR_STORAGE_LOW ->
            "Bộ nhớ máy gần đầy (cần tối thiểu 50 MB trống) nên không thể lưu sticker."
        error.message?.contains("exceeds limit", ignoreCase = true) == true ->
            "Ảnh sau khi xuất vượt quá 150 KB. Hãy giảm độ dày viền hoặc nội dung chữ."
        else -> "Không thể lưu sticker lúc này. Vui lòng thử lại."
    }
}

internal fun resolveStudioTypeface(context: Context, font: StudioFont): Typeface {
    return try {
        ResourcesCompat.getFont(context, font.toFontResId()) ?: Typeface.DEFAULT_BOLD
    } catch (_: Resources.NotFoundException) {
        Typeface.DEFAULT_BOLD
    }
}

internal fun StudioFont.toFontResId(): Int = when (this) {
    StudioFont.BE_VIETNAM_PRO_BOLD -> R.font.be_vietnam_pro_bold
    StudioFont.BALOO_2_EXTRABOLD -> R.font.baloo2_extrabold
    StudioFont.BANGERS_REGULAR -> R.font.bangers_regular
    StudioFont.JETBRAINS_MONO_BOLD -> R.font.jetbrains_mono_bold
}
