package com.kmoji.keyboard.ui.demo

import androidx.compose.runtime.Immutable
import com.kmoji.keyboard.ui.theme.KmojiStickerBorderColors
import com.kmoji.keyboard.ui.theme.KmojiStudioFontOption
import com.kmoji.keyboard.ui.theme.StickerBorderColorOption

internal const val MIN_BRUSH_SIZE_PX = 12
internal const val MAX_BRUSH_SIZE_PX = 80
internal const val DEFAULT_BRUSH_SIZE_PX = 32
internal const val MAX_UNDO_HISTORY = 15
internal const val MIN_OUTLINE_WIDTH_PX = 0
internal const val MAX_OUTLINE_WIDTH_PX = 24
internal const val DEFAULT_OUTLINE_WIDTH_PX = 10
internal const val MAX_TEXT_LAYERS = 3

internal enum class StudioBrushMode {
    ERASE,
    RESTORE
}

@Immutable
internal data class StudioBrushStroke(
    val mode: StudioBrushMode,
    val sizePx: Int,
    val stepNumber: Int
)

@Immutable
internal data class StudioTextLayer(
    val id: Int,
    val text: String,
    val fontOption: KmojiStudioFontOption,
    val colorIndex: Int,
    val strokeEnabled: Boolean
)

@Immutable
internal data class StudioPreviewState(
    val selectedSticker: DemoStickerItem = DemoFixtures.studioSampleStickers.first(),
    val importNotice: String? = null,
    val aiSegmented: Boolean = true,
    val manualCutEnabled: Boolean = false,
    val brushMode: StudioBrushMode = StudioBrushMode.ERASE,
    val brushSizePx: Int = DEFAULT_BRUSH_SIZE_PX,
    val magnifierEnabled: Boolean = true,
    val undoStack: List<StudioBrushStroke> = emptyList(),
    val redoStack: List<StudioBrushStroke> = emptyList(),
    val outlineWidthPx: Int = DEFAULT_OUTLINE_WIDTH_PX,
    val borderColorIndex: Int = 0,
    val textLayers: List<StudioTextLayer> = listOf(
        StudioTextLayer(
            id = 1,
            text = "Hết cứu rồi!",
            fontOption = KmojiStudioFontOption.BE_VIETNAM_PRO,
            colorIndex = 0,
            strokeEnabled = true
        )
    ),
    val activeTextLayerId: Int = 1,
    val nextTextLayerId: Int = 2,
    val customPacks: List<String> = listOf("Của tôi", "Meme lớp học"),
    val selectedPackName: String = "Của tôi",
    val tagsText: String = "cười, meme, hết cứu",
    val isSaved: Boolean = false
) {
    val activeBorderColor: StickerBorderColorOption
        get() = KmojiStickerBorderColors.getOrElse(borderColorIndex) { KmojiStickerBorderColors.first() }

    val activeTextLayer: StudioTextLayer?
        get() = textLayers.firstOrNull { it.id == activeTextLayerId } ?: textLayers.firstOrNull()

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = redoStack.isNotEmpty()
}

@Immutable
internal data class StudioControlActions(
    val onSelectSticker: (DemoStickerItem) -> Unit,
    val onPickFromGallery: () -> Unit,
    val onCaptureCamera: () -> Unit,
    val onToggleAiSegment: (Boolean) -> Unit,
    val onToggleManualCut: () -> Unit,
    val onSelectBrushMode: (StudioBrushMode) -> Unit,
    val onBrushSizeChange: (Int) -> Unit,
    val onToggleMagnifier: (Boolean) -> Unit,
    val onApplyStroke: () -> Unit,
    val onUndo: () -> Unit,
    val onRedo: () -> Unit,
    val onOutlineWidthChange: (Int) -> Unit,
    val onSelectBorderColor: (Int) -> Unit,
    val onSelectTextLayer: (Int) -> Unit,
    val onUpdateTextContent: (String) -> Unit,
    val onSelectFont: (KmojiStudioFontOption) -> Unit,
    val onSelectTextColor: (Int) -> Unit,
    val onToggleTextStroke: (Boolean) -> Unit,
    val onAddTextLayer: () -> Unit,
    val onRemoveTextLayer: (Int) -> Unit,
    val onSelectPack: (String) -> Unit,
    val onCreatePack: (String) -> Unit,
    val onTagsChange: (String) -> Unit,
    val onSaveSticker: () -> Unit
)

internal fun studioStepLabel(step: StudioStep): String = when (step) {
    StudioStep.PICK_IMAGE -> "Chọn ảnh"
    StudioStep.SEGMENT -> "Tách nền"
    StudioStep.BRUSH_MASK -> "Cọ"
    StudioStep.OUTLINE_AND_TEXT -> "Viền & Chữ"
    StudioStep.SAVE_SHEET -> "Lưu"
}

internal fun studioFontDisplayName(option: KmojiStudioFontOption): String = when (option) {
    KmojiStudioFontOption.BE_VIETNAM_PRO -> "Be Vietnam Pro Bold"
    KmojiStudioFontOption.BALOO_2 -> "Baloo 2 ExtraBold"
    KmojiStudioFontOption.BANGERS -> "Bangers"
    KmojiStudioFontOption.JETBRAINS_MONO -> "JetBrains Mono Bold"
}

internal fun StudioPreviewState.withAppliedStroke(): StudioPreviewState {
    val stroke = StudioBrushStroke(
        mode = brushMode,
        sizePx = brushSizePx,
        stepNumber = undoStack.size + 1
    )
    val nextUndo = (undoStack + stroke).takeLast(MAX_UNDO_HISTORY)
    return copy(undoStack = nextUndo, redoStack = emptyList(), isSaved = false)
}

internal fun StudioPreviewState.withUndo(): StudioPreviewState {
    val last = undoStack.lastOrNull() ?: return this
    return copy(
        undoStack = undoStack.dropLast(1),
        redoStack = (redoStack + last).takeLast(MAX_UNDO_HISTORY),
        isSaved = false
    )
}

internal fun StudioPreviewState.withRedo(): StudioPreviewState {
    val restored = redoStack.lastOrNull() ?: return this
    return copy(
        undoStack = (undoStack + restored).takeLast(MAX_UNDO_HISTORY),
        redoStack = redoStack.dropLast(1),
        isSaved = false
    )
}

internal fun StudioPreviewState.withAddedTextLayer(): StudioPreviewState {
    if (textLayers.size >= MAX_TEXT_LAYERS) return this
    val layerId = nextTextLayerId
    val newLayer = StudioTextLayer(
        id = layerId,
        text = "Chữ lớp $layerId",
        fontOption = KmojiStudioFontOption.BALOO_2,
        colorIndex = 2,
        strokeEnabled = true
    )
    return copy(
        textLayers = textLayers + newLayer,
        activeTextLayerId = layerId,
        nextTextLayerId = layerId + 1,
        isSaved = false
    )
}

internal fun StudioPreviewState.withRemovedTextLayer(layerId: Int): StudioPreviewState {
    val remaining = textLayers.filterNot { it.id == layerId }
    val nextActive = if (activeTextLayerId == layerId) {
        remaining.firstOrNull()?.id ?: 0
    } else {
        activeTextLayerId
    }
    return copy(textLayers = remaining, activeTextLayerId = nextActive, isSaved = false)
}

internal fun StudioPreviewState.withUpdatedActiveTextLayer(
    transform: (StudioTextLayer) -> StudioTextLayer
): StudioPreviewState {
    val currentId = activeTextLayer?.id ?: return this
    val updated = textLayers.map { layer ->
        if (layer.id == currentId) transform(layer) else layer
    }
    return copy(textLayers = updated, isSaved = false)
}
