@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.features.studio

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.theme.KmojiStudioFonts
import com.kmoji.keyboard.ui.theme.KmojiTheme
import kotlin.math.roundToInt

private const val CHECKER_TILE_DP = 14f
private const val DISABLED_ALPHA = 0.38f
private const val MAGNIFIER_ZOOM_FACTOR = 3
private const val CANVAS_HEIGHT_DP = 248
private const val TEXT_OFFSET_RANGE = 180f
private const val TEXT_SCALE_MIN = 0.5f
private const val TEXT_SCALE_MAX = 2.0f
private const val TEXT_ROTATION_RANGE = 45f
private const val EXPORT_CANVAS_PX = 512f
private const val STUDIO_STEP_ANIM_MS = 180
private const val STUDIO_SLIDE_DIVISOR = 6

@Immutable
data class StickerStudioActions(
    val onClose: () -> Unit = {},
    val onPickFromGallery: () -> Unit = {},
    val onCaptureCamera: () -> Unit = {},
    val onSelectStep: (StickerStudioStep) -> Unit = {},
    val onPreviousStep: () -> Unit = {},
    val onNextStep: () -> Unit = {},
    val onRetrySegmentation: () -> Unit = {},
    val onSwitchToManualCutout: () -> Unit = {},
    val onUseOriginalImage: () -> Unit = {},
    val onSelectBrushMode: (BrushMode) -> Unit = {},
    val onBrushSizeChange: (Float) -> Unit = {},
    val onToggleMagnifier: (Boolean) -> Unit = {},
    val onApplyBrushStroke: (List<BrushPoint>) -> Unit = {},
    val onUndo: () -> Unit = {},
    val onRedo: () -> Unit = {},
    val onOutlineWidthChange: (Int) -> Unit = {},
    val onSelectOutlineColor: (OutlineColorPreset) -> Unit = {},
    val onAddTextLayer: () -> Unit = {},
    val onSelectTextLayer: (String) -> Unit = {},
    val onRemoveTextLayer: (String) -> Unit = {},
    val onUpdateTextContent: (String) -> Unit = {},
    val onSelectTextFont: (StudioFont) -> Unit = {},
    val onSelectTextColor: (Int) -> Unit = {},
    val onToggleTextStroke: (Boolean) -> Unit = {},
    val onUpdateTextTransform: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    val onSelectPack: (String) -> Unit = {},
    val onCreatePack: (String) -> Unit = {},
    val onTagsChange: (String) -> Unit = {},
    val onSaveSticker: () -> Unit = {},
    val onResetForNewSticker: () -> Unit = {}
)

@Composable
fun StickerStudioScreen(
    viewModel: StickerStudioViewModel,
    onPickFromGallery: () -> Unit,
    onCaptureCamera: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val previewBitmap by viewModel.previewBitmap.collectAsStateWithLifecycle()
    val outlinedPreviewBitmap by viewModel.outlinedPreviewBitmap.collectAsStateWithLifecycle()

    val actions = remember(viewModel, onPickFromGallery, onCaptureCamera, onClose) {
        StickerStudioActions(
            onClose = onClose,
            onPickFromGallery = onPickFromGallery,
            onCaptureCamera = onCaptureCamera,
            onSelectStep = viewModel::goToStep,
            onPreviousStep = viewModel::previousStep,
            onNextStep = viewModel::nextStep,
            onRetrySegmentation = viewModel::retrySegmentation,
            onSwitchToManualCutout = viewModel::switchToManualCutoutMode,
            onUseOriginalImage = viewModel::useOriginalWithoutSegmentation,
            onSelectBrushMode = viewModel::setBrushMode,
            onBrushSizeChange = viewModel::setBrushSizePx,
            onToggleMagnifier = viewModel::setMagnifierEnabled,
            onApplyBrushStroke = viewModel::applyBrushStroke,
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
            onOutlineWidthChange = viewModel::setOutlineWidthPx,
            onSelectOutlineColor = viewModel::selectOutlineColor,
            onAddTextLayer = { viewModel.addTextLayer() },
            onSelectTextLayer = viewModel::selectTextLayer,
            onRemoveTextLayer = viewModel::removeTextLayer,
            onUpdateTextContent = viewModel::updateActiveTextContent,
            onSelectTextFont = viewModel::selectActiveTextFont,
            onSelectTextColor = viewModel::selectActiveTextColor,
            onToggleTextStroke = viewModel::setActiveTextStrokeEnabled,
            onUpdateTextTransform = viewModel::updateActiveTextTransform,
            onSelectPack = viewModel::selectTargetPack,
            onCreatePack = viewModel::createCustomPack,
            onTagsChange = viewModel::updateTagsInput,
            onSaveSticker = viewModel::saveSticker,
            onResetForNewSticker = viewModel::resetForNewSticker
        )
    }

    StickerStudioScreenContent(
        uiState = uiState,
        previewBitmap = previewBitmap,
        outlinedPreviewBitmap = outlinedPreviewBitmap,
        actions = actions,
        modifier = modifier
    )
}

@Composable
fun StickerStudioScreenContent(
    uiState: StickerStudioUiState,
    previewBitmap: Bitmap?,
    outlinedPreviewBitmap: Bitmap?,
    actions: StickerStudioActions,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(uiState.currentStep) {
        listState.scrollToItem(0)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = KmojiTheme.colors.appBackground,
        topBar = { StudioTopAppBar(onClose = actions.onClose) },
        bottomBar = { StudioBottomActionBar(uiState = uiState, actions = actions) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            StudioStepIndicatorBar(
                currentStep = uiState.currentStep,
                hasImportedImage = uiState.hasImportedImage,
                onSelectStep = actions.onSelectStep
            )
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("studio_content_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (uiState.currentStep != StickerStudioStep.PICK_IMAGE) {
                    item(key = "canvas_preview") {
                        StudioCanvasSection(
                            uiState = uiState,
                            previewBitmap = previewBitmap,
                            outlinedPreviewBitmap = outlinedPreviewBitmap,
                            onApplyBrushStroke = actions.onApplyBrushStroke
                        )
                    }
                }
                item(key = "studio_step_body") {
                    StudioStepTransitionHost(uiState = uiState, actions = actions)
                }
            }
        }
    }
}

@Composable
private fun StudioStepTransitionHost(
    uiState: StickerStudioUiState,
    actions: StickerStudioActions
) {
    AnimatedContent(
        targetState = uiState.currentStep,
        transitionSpec = {
            val forward = targetState.ordinal >= initialState.ordinal
            val enter = slideInHorizontally(tween(STUDIO_STEP_ANIM_MS)) { w ->
                if (forward) w / STUDIO_SLIDE_DIVISOR else -w / STUDIO_SLIDE_DIVISOR
            } + fadeIn(tween(STUDIO_STEP_ANIM_MS))
            val exit = slideOutHorizontally(tween(STUDIO_STEP_ANIM_MS)) { w ->
                if (forward) -w / STUDIO_SLIDE_DIVISOR else w / STUDIO_SLIDE_DIVISOR
            } + fadeOut(tween(STUDIO_STEP_ANIM_MS))
            enter.togetherWith(exit)
        },
        label = "studio_step_body_transition"
    ) { step ->
        StudioStepBodyContent(step = step, uiState = uiState, actions = actions)
    }
}

@Composable
private fun StudioStepBodyContent(
    step: StickerStudioStep,
    uiState: StickerStudioUiState,
    actions: StickerStudioActions
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (step) {
            StickerStudioStep.PICK_IMAGE -> {
                StudioPickImageCard(uiState = uiState, actions = actions)
                StudioImportGuideCard()
            }
            StickerStudioStep.SEGMENT -> {
                StudioSegmentationCard(uiState = uiState, actions = actions)
            }
            StickerStudioStep.BRUSH_MASK -> {
                if (uiState.isManualCutoutMode && uiState.segmentationNotice != null) {
                    StudioManualFallbackBanner(message = uiState.segmentationNotice)
                }
                StudioBrushControlsCard(uiState = uiState, actions = actions)
            }
            StickerStudioStep.OUTLINE_AND_TEXT -> {
                StudioOutlineCard(uiState = uiState, actions = actions)
                StudioTextOverlayCard(uiState = uiState, actions = actions)
            }
            StickerStudioStep.SAVE_SHEET -> {
                StudioPackSelectorCard(uiState = uiState, actions = actions)
                StudioSaveSheetCard(uiState = uiState, actions = actions)
                if (uiState.savedStickerId != null && !uiState.closeAfterSave) {
                    StudioSavedBanner(
                        packName = uiState.savedPackName ?: uiState.selectedPackName,
                        onCreateAnother = actions.onResetForNewSticker,
                        onClose = actions.onClose
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioTopAppBar(onClose: () -> Unit) {
    val colors = KmojiTheme.colors
    TopAppBar(
        title = {
            Text(
                text = "Sticker Studio",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag("studio_top_bar_title")
            )
        },
        navigationIcon = {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("studio_close_button")
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_kmoji_close),
                    contentDescription = "Đóng Studio"
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.appSurface,
            titleContentColor = colors.appTextPrimary,
            navigationIconContentColor = colors.appTextPrimary
        )
    )
}

@Composable
private fun StudioStepIndicatorBar(
    currentStep: StickerStudioStep,
    hasImportedImage: Boolean,
    onSelectStep: (StickerStudioStep) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(KmojiTheme.colors.appSurface)
            .testTag("studio_step_bar"),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(StickerStudioStep.entries, key = { _, step -> step.name }) { index, step ->
            val enabled = step == StickerStudioStep.PICK_IMAGE || hasImportedImage
            FilterChip(
                selected = step == currentStep,
                enabled = enabled,
                onClick = { onSelectStep(step) },
                label = { Text(text = "${index + 1}. ${stepLabel(step)}") },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("studio_step_${step.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun StudioBottomActionBar(
    uiState: StickerStudioUiState,
    actions: StickerStudioActions
) {
    val steps = StickerStudioStep.entries
    val currentIndex = steps.indexOf(uiState.currentStep)
    val isLastStep = currentIndex == steps.lastIndex
    val canGoNext = if (isLastStep) {
        uiState.hasImportedImage && !uiState.isSaving
    } else {
        uiState.hasImportedImage && !uiState.isImporting && !uiState.isSegmenting
    }
    val nextLabel = when {
        isLastStep && uiState.isSaving -> "Đang lưu..."
        isLastStep -> "Lưu Sticker"
        else -> "Tiếp theo"
    }

    Surface(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
        color = KmojiTheme.colors.appSurface,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = actions.onPreviousStep,
                enabled = currentIndex > 0 && !uiState.isSaving,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("studio_prev_button"),
                shape = RoundedCornerShape(999.dp)
            ) { Text(text = "Quay lại") }
            Button(
                onClick = { if (isLastStep) actions.onSaveSticker() else actions.onNextStep() },
                enabled = canGoNext,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("studio_next_button"),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KmojiTheme.colors.imeAccent,
                    contentColor = KmojiTheme.colors.imeKeyActionOn
                )
            ) { Text(text = nextLabel) }
        }
    }
}

@Composable
private fun StudioCanvasSection(
    uiState: StickerStudioUiState,
    previewBitmap: Bitmap?,
    outlinedPreviewBitmap: Bitmap?,
    onApplyBrushStroke: (List<BrushPoint>) -> Unit
) {
    val isBrushStep = uiState.currentStep == StickerStudioStep.BRUSH_MASK
    val showStyledOutput = uiState.currentStep == StickerStudioStep.OUTLINE_AND_TEXT ||
        uiState.currentStep == StickerStudioStep.SAVE_SHEET
    val activeBitmap = if (showStyledOutput) outlinedPreviewBitmap ?: previewBitmap else previewBitmap
    val imageBitmap = remember(activeBitmap, uiState.previewRevision) {
        activeBitmap?.takeIf { !it.isRecycled }?.asImageBitmap()
    }
    var liveStrokePoints by remember(uiState.currentStep) { mutableStateOf<List<Offset>>(emptyList()) }
    var activeTouchPoint by remember(uiState.currentStep) { mutableStateOf<BrushPoint?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(CANVAS_HEIGHT_DP.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, KmojiTheme.colors.appOutline, RoundedCornerShape(18.dp))
            .testTag("studio_canvas")
    ) {
        val density = LocalDensity.current
        val canvasW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val canvasH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val drawRect = remember(imageBitmap, canvasW, canvasH) {
            computeFitRect(imageBitmap?.width ?: 1, imageBitmap?.height ?: 1, canvasW, canvasH)
        }
        StudioCanvasInteractiveBody(
            imageBitmap = imageBitmap,
            isBrushStep = isBrushStep,
            brushMode = uiState.brushMode,
            brushSizePx = uiState.brushSizePx,
            drawRect = drawRect,
            liveStrokePoints = liveStrokePoints,
            onLivePointsChange = { pts, focus ->
                liveStrokePoints = pts
                activeTouchPoint = focus
            },
            onCommitStroke = { pts ->
                liveStrokePoints = emptyList()
                onApplyBrushStroke(pts)
            }
        )
        StudioCanvasOverlays(
            uiState = uiState,
            imageBitmap = imageBitmap,
            activeTouchPoint = activeTouchPoint,
            isBrushStep = isBrushStep,
            showStyledOutput = showStyledOutput,
            scaleToCanvas = minOf(canvasW, canvasH) / EXPORT_CANVAS_PX
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun StudioCanvasOverlays(
    uiState: StickerStudioUiState,
    imageBitmap: ImageBitmap?,
    activeTouchPoint: BrushPoint?,
    isBrushStep: Boolean,
    showStyledOutput: Boolean,
    scaleToCanvas: Float
) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (showStyledOutput && uiState.textOverlayState.layers.isNotEmpty()) {
            StudioTextOverlayCanvasLayer(
                layers = uiState.textOverlayState.layers,
                activeLayerId = uiState.activeTextLayer?.id,
                scaleToCanvas = scaleToCanvas,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (isBrushStep && uiState.magnifierEnabled && imageBitmap != null) {
            StudioMagnifierPreview(
                imageBitmap = imageBitmap,
                focusPoint = activeTouchPoint,
                brushSizePx = uiState.brushSizePx,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            )
        }
        StudioCanvasStatusChip(
            uiState = uiState,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        )
    }
}

private data class FitRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
)

private fun computeFitRect(srcW: Int, srcH: Int, dstW: Float, dstH: Float): FitRect {
    val safeSrcW = srcW.coerceAtLeast(1).toFloat()
    val safeSrcH = srcH.coerceAtLeast(1).toFloat()
    val scale = minOf(dstW / safeSrcW, dstH / safeSrcH)
    val drawnW = safeSrcW * scale
    val drawnH = safeSrcH * scale
    return FitRect(
        left = (dstW - drawnW) / 2f,
        top = (dstH - drawnH) / 2f,
        width = drawnW.coerceAtLeast(1f),
        height = drawnH.coerceAtLeast(1f)
    )
}

private fun screenToBitmapPoint(
    offset: Offset,
    drawRect: FitRect,
    bitmapW: Int,
    bitmapH: Int
): BrushPoint {
    val normX = ((offset.x - drawRect.left) / drawRect.width).coerceIn(0f, 1f)
    val normY = ((offset.y - drawRect.top) / drawRect.height).coerceIn(0f, 1f)
    return BrushPoint(
        x = normX * bitmapW.coerceAtLeast(1),
        y = normY * bitmapH.coerceAtLeast(1)
    )
}

@Suppress("LongParameterList")
@Composable
private fun StudioCanvasInteractiveBody(
    imageBitmap: ImageBitmap?,
    isBrushStep: Boolean,
    brushMode: BrushMode,
    brushSizePx: Float,
    drawRect: FitRect,
    liveStrokePoints: List<Offset>,
    onLivePointsChange: (List<Offset>, BrushPoint?) -> Unit,
    onCommitStroke: (List<BrushPoint>) -> Unit
) {
    val colors = KmojiTheme.colors
    val gestureModifier = if (isBrushStep && imageBitmap != null) {
        buildBrushPointerModifier(
            imageBitmap = imageBitmap,
            drawRect = drawRect,
            onLivePointsChange = onLivePointsChange,
            onCommitStroke = onCommitStroke
        )
    } else {
        Modifier
    }

    Box(modifier = Modifier.fillMaxSize().then(gestureModifier)) {
        CheckerboardBackground(
            lightCell = colors.appSurface,
            darkCell = colors.appSurfaceVariant,
            modifier = Modifier.fillMaxSize()
        )
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "Xem trước sticker",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (isBrushStep && liveStrokePoints.isNotEmpty()) {
            StudioLiveStrokeOverlay(
                points = liveStrokePoints,
                brushMode = brushMode,
                brushSizePx = brushSizePx,
                bitmapWidth = imageBitmap?.width ?: 1,
                drawWidth = drawRect.width
            )
        }
    }
}

private fun buildBrushPointerModifier(
    imageBitmap: ImageBitmap,
    drawRect: FitRect,
    onLivePointsChange: (List<Offset>, BrushPoint?) -> Unit,
    onCommitStroke: (List<BrushPoint>) -> Unit
): Modifier {
    return Modifier
        .pointerInput(imageBitmap, drawRect) {
            detectTapGestures { offset ->
                val point = screenToBitmapPoint(offset, drawRect, imageBitmap.width, imageBitmap.height)
                onLivePointsChange(emptyList(), point)
                onCommitStroke(listOf(point))
            }
        }
        .pointerInput(imageBitmap, drawRect) {
            val screenStroke = mutableListOf<Offset>()
            val bitmapStroke = mutableListOf<BrushPoint>()
            detectDragGestures(
                onDragStart = { startOffset ->
                    screenStroke.clear()
                    bitmapStroke.clear()
                    val bp = screenToBitmapPoint(startOffset, drawRect, imageBitmap.width, imageBitmap.height)
                    screenStroke.add(startOffset)
                    bitmapStroke.add(bp)
                    onLivePointsChange(screenStroke.toList(), bp)
                },
                onDrag = { change, _ ->
                    change.consume()
                    val pos = change.position
                    val bp = screenToBitmapPoint(pos, drawRect, imageBitmap.width, imageBitmap.height)
                    screenStroke.add(pos)
                    bitmapStroke.add(bp)
                    onLivePointsChange(screenStroke.toList(), bp)
                },
                onDragEnd = {
                    val committed = bitmapStroke.toList()
                    screenStroke.clear()
                    bitmapStroke.clear()
                    onCommitStroke(committed)
                },
                onDragCancel = {
                    screenStroke.clear()
                    bitmapStroke.clear()
                    onLivePointsChange(emptyList(), null)
                }
            )
        }
}

@Composable
private fun StudioLiveStrokeOverlay(
    points: List<Offset>,
    brushMode: BrushMode,
    brushSizePx: Float,
    bitmapWidth: Int,
    drawWidth: Float
) {
    val strokeColor = if (brushMode == BrushMode.ERASE) {
        KmojiTheme.colors.statusError.copy(alpha = 0.65f)
    } else {
        KmojiTheme.colors.imeAccent.copy(alpha = 0.65f)
    }
    val visualWidth = (brushSizePx * (drawWidth / bitmapWidth.coerceAtLeast(1))).coerceAtLeast(6f)
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (points.size == 1) {
            drawCircle(color = strokeColor, radius = visualWidth / 2f, center = points.first())
        } else {
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    lineTo(points[i].x, points[i].y)
                }
            }
            drawPath(
                path = path,
                color = strokeColor,
                style = Stroke(
                    width = visualWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
private fun StudioMagnifierPreview(
    imageBitmap: ImageBitmap,
    focusPoint: BrushPoint?,
    brushSizePx: Float,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Column(
        modifier = modifier.testTag("studio_magnifier_preview"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(colors.appSurface)
                .border(2.5.dp, colors.imeAccent, CircleShape)
        ) {
            val srcW = (imageBitmap.width / MAGNIFIER_ZOOM_FACTOR).coerceIn(1, imageBitmap.width)
            val srcH = (imageBitmap.height / MAGNIFIER_ZOOM_FACTOR).coerceIn(1, imageBitmap.height)
            val centerX = (focusPoint?.x ?: (imageBitmap.width / 2f)).roundToInt()
            val centerY = (focusPoint?.y ?: (imageBitmap.height / 2f)).roundToInt()
            val srcX = (centerX - srcW / 2).coerceIn(0, (imageBitmap.width - srcW).coerceAtLeast(0))
            val srcY = (centerY - srcH / 2).coerceIn(0, (imageBitmap.height - srcH).coerceAtLeast(0))
            val dstW = size.width.roundToInt().coerceAtLeast(1)
            val dstH = size.height.roundToInt().coerceAtLeast(1)
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            drawImage(
                image = imageBitmap,
                srcOffset = IntOffset(srcX, srcY),
                srcSize = IntSize(srcW, srcH),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(dstW, dstH)
            )
            val maxRadius = (size.width / 2.2f).coerceAtLeast(4f)
            val indicatorRadius = ((brushSizePx / srcW) * size.width / 2f).coerceIn(4f, maxRadius)
            drawCircle(
                color = colors.imeAccent,
                radius = indicatorRadius,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = colors.appSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, colors.appOutline)
        ) {
            Text(
                text = "Kính lúp ${brushSizePx.roundToInt()}px",
                style = MaterialTheme.typography.labelSmall,
                color = colors.appTextPrimary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun StudioTextOverlayCanvasLayer(
    layers: List<TextOverlayLayer>,
    activeLayerId: String?,
    scaleToCanvas: Float,
    modifier: Modifier = Modifier
) {
    val accent = KmojiTheme.colors.imeAccent
    Box(
        modifier = modifier.testTag("studio_text_overlay_preview"),
        contentAlignment = Alignment.Center
    ) {
        layers.forEach { layer ->
            if (layer.text.isNotBlank()) {
                val fillColor = Color(layer.colorArgb)
                val strokeColor = Color(layer.strokeColorArgb)
                val shadow = if (layer.strokeEnabled) Shadow(strokeColor, Offset(2f, 2f), 4f) else null
                val fontSp = (layer.textSizePx * scaleToCanvas * 0.42f).coerceIn(12f, 34f).sp
                Surface(
                    modifier = Modifier.graphicsLayer(
                        translationX = layer.offsetX * scaleToCanvas,
                        translationY = layer.offsetY * scaleToCanvas,
                        scaleX = layer.scale,
                        scaleY = layer.scale,
                        rotationZ = layer.rotationDegrees
                    ),
                    shape = RoundedCornerShape(8.dp),
                    color = if (layer.strokeEnabled) strokeColor.copy(alpha = 0.55f) else Color.Transparent,
                    border = if (layer.id == activeLayerId) BorderStroke(1.dp, accent) else null
                ) {
                    Text(
                        text = layer.text,
                        style = TextStyle(
                            fontFamily = layer.font.toComposeFontFamily(),
                            fontSize = fontSp,
                            color = fillColor,
                            shadow = shadow
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioCanvasStatusChip(
    uiState: StickerStudioUiState,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    val label = when (uiState.currentStep) {
        StickerStudioStep.SEGMENT -> when {
            uiState.isSegmenting -> "Đang tách nền AI..."
            uiState.aiSegmentationSucceeded -> "Tách nền AI: Xong"
            uiState.isManualCutoutMode -> "Chế độ cắt thủ công"
            else -> "Ảnh gốc"
        }
        StickerStudioStep.BRUSH_MASK ->
            "Nét cọ: ${uiState.undoCount}/${MaskBrushEngine.MAX_UNDO_STEPS}"
        StickerStudioStep.OUTLINE_AND_TEXT ->
            "Viền ${uiState.outlineWidthPx}px - ${outlineColorLabel(uiState.outlineColorPreset)}"
        StickerStudioStep.SAVE_SHEET -> "WebP 512x512"
        StickerStudioStep.PICK_IMAGE -> "Chọn ảnh"
    }
    Surface(
        modifier = modifier.testTag("studio_canvas_status_pill"),
        shape = RoundedCornerShape(10.dp),
        color = colors.appSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.appTextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun CheckerboardBackground(
    lightCell: Color,
    darkCell: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val tilePx = CHECKER_TILE_DP.dp.toPx().coerceAtLeast(8f)
        val cols = (size.width / tilePx).toInt() + 1
        val rows = (size.height / tilePx).toInt() + 1
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val color = if ((row + col) % 2 == 0) lightCell else darkCell
                drawRect(color, Offset(col * tilePx, row * tilePx), Size(tilePx, tilePx))
            }
        }
    }
}

@Composable
private fun StudioPickImageCard(
    uiState: StickerStudioUiState,
    actions: StickerStudioActions
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Chọn ảnh tạo Sticker",
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary
            )
            Text(
                text = "Chọn ảnh từ thư viện hoặc chụp mới. Ảnh được thu nhỏ tối đa 1024px và tự xoay EXIF.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.appTextSecondary
            )
            StudioPickActionButtons(
                isImporting = uiState.isImporting,
                onPickFromGallery = actions.onPickFromGallery,
                onCaptureCamera = actions.onCaptureCamera
            )
            StudioPickFeedbackSection(uiState = uiState)
        }
    }
}

@Composable
private fun StudioPickActionButtons(
    isImporting: Boolean,
    onPickFromGallery: () -> Unit,
    onCaptureCamera: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onPickFromGallery,
            enabled = !isImporting,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("studio_pick_gallery"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(text = "Chọn từ thư viện")
        }
        OutlinedButton(
            onClick = onCaptureCamera,
            enabled = !isImporting,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("studio_capture_camera"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(text = "Chụp ảnh")
        }
    }
}

@Composable
private fun StudioPickFeedbackSection(uiState: StickerStudioUiState) {
    val colors = KmojiTheme.colors
    if (uiState.isImporting) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().testTag("studio_import_progress"))
    }
    if (uiState.importNotice != null) {
        Text(
            text = uiState.importNotice,
            style = MaterialTheme.typography.labelMedium,
            color = colors.statusSuccess,
            modifier = Modifier.testTag("studio_import_notice")
        )
    }
    if (uiState.importErrorMessage != null) {
        StudioErrorBanner(
            message = uiState.importErrorMessage,
            tag = "studio_import_error"
        )
    }
}

@Composable
private fun StudioImportGuideCard() {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurfaceVariant
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Yêu cầu ảnh đầu vào",
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary
            )
            Text(
                text = "Hỗ trợ JPG, PNG, WebP (tối đa 4096px, 15 MB). Xử lý hoàn toàn ngoại tuyến trên thiết bị.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.appTextSecondary
            )
        }
    }
}

@Composable
private fun StudioSegmentationCard(
    uiState: StickerStudioUiState,
    actions: StickerStudioActions
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Tách nền chủ thể AI (ML Kit)",
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary
            )
            if (uiState.isSegmenting) {
                Row(
                    modifier = Modifier.fillMaxWidth().testTag("studio_segment_progress"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Text(
                        text = "Đang nhận diện và tách chủ thể...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.appTextSecondary
                    )
                }
            }
            if (uiState.segmentationNotice != null) {
                StudioSegmentBanner(
                    message = uiState.segmentationNotice,
                    isWarning = uiState.isManualCutoutMode
                )
            }
            StudioSegmentationButtons(isSegmenting = uiState.isSegmenting, actions = actions)
        }
    }
}

@Composable
private fun StudioSegmentationButtons(
    isSegmenting: Boolean,
    actions: StickerStudioActions
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = actions.onRetrySegmentation,
            enabled = !isSegmenting,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("studio_retry_segment_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(text = "Tách nền AI")
        }
        OutlinedButton(
            onClick = actions.onSwitchToManualCutout,
            enabled = !isSegmenting,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("studio_manual_cut_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(painterResource(R.drawable.ic_kmoji_crop), null, Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = "Cắt thủ công")
        }
    }
    OutlinedButton(
        onClick = actions.onUseOriginalImage,
        enabled = !isSegmenting,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("studio_keep_original_button"),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(text = "Giữ nguyên ảnh gốc")
    }
}

@Composable
private fun StudioSegmentBanner(message: String, isWarning: Boolean) {
    val colors = KmojiTheme.colors
    val bg = if (isWarning) colors.statusWarningBg else colors.statusSuccessBg
    val fg = if (isWarning) colors.statusWarning else colors.statusSuccess
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("studio_segment_status_banner"),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, fg)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = fg,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun StudioManualFallbackBanner(message: String) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_manual_fallback_banner"),
        shape = RoundedCornerShape(12.dp),
        color = colors.statusWarningBg,
        border = BorderStroke(1.dp, colors.statusWarning)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Chế độ cắt thủ công bằng cọ",
                style = MaterialTheme.typography.labelLarge,
                color = colors.statusWarning
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = colors.statusWarning
            )
        }
    }
}

@Composable
private fun StudioBrushControlsCard(
    uiState: StickerStudioUiState,
    actions: StickerStudioActions
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("studio_brush_controls_card"),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Chạm hoặc vuốt trên ảnh để tẩy / khôi phục vùng cắt.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.appTextSecondary
            )
            StudioBrushModeRow(
                selectedMode = uiState.brushMode,
                onSelectMode = actions.onSelectBrushMode
            )
            StudioUndoRedoBar(
                canUndo = uiState.canUndo,
                canRedo = uiState.canRedo,
                onUndo = actions.onUndo,
                onRedo = actions.onRedo
            )
            StudioBrushSizeControl(
                brushSizePx = uiState.brushSizePx,
                onSizeChange = actions.onBrushSizeChange
            )
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Kính lúp xem trước (Magnifier)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.appTextPrimary
                )
                Switch(
                    checked = uiState.magnifierEnabled,
                    onCheckedChange = actions.onToggleMagnifier,
                    modifier = Modifier.testTag("studio_magnifier_toggle")
                )
            }
        }
    }
}

@Composable
private fun StudioBrushModeRow(
    selectedMode: BrushMode,
    onSelectMode: (BrushMode) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = selectedMode == BrushMode.ERASE,
            onClick = { onSelectMode(BrushMode.ERASE) },
            label = { Text(text = "Tẩy") },
            leadingIcon = {
                Icon(painterResource(R.drawable.ic_kmoji_brush_erase), null, Modifier.size(18.dp))
            },
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("studio_brush_erase")
        )
        FilterChip(
            selected = selectedMode == BrushMode.RESTORE,
            onClick = { onSelectMode(BrushMode.RESTORE) },
            label = { Text(text = "Khôi phục") },
            leadingIcon = {
                Icon(painterResource(R.drawable.ic_kmoji_brush_restore), null, Modifier.size(18.dp))
            },
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("studio_brush_restore")
        )
    }
}

@Composable
private fun StudioUndoRedoBar(
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onUndo,
            enabled = canUndo,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .alpha(if (canUndo) 1f else DISABLED_ALPHA)
                .testTag("studio_undo_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(painterResource(R.drawable.ic_kmoji_undo), "Hoàn tác", Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "Undo")
        }
        OutlinedButton(
            onClick = onRedo,
            enabled = canRedo,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .alpha(if (canRedo) 1f else DISABLED_ALPHA)
                .testTag("studio_redo_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(painterResource(R.drawable.ic_kmoji_redo), "Làm lại", Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "Redo")
        }
    }
}

@Composable
private fun StudioBrushSizeControl(
    brushSizePx: Float,
    onSizeChange: (Float) -> Unit
) {
    val minPx = MaskBrushEngine.MIN_BRUSH_SIZE_PX
    val maxPx = MaskBrushEngine.MAX_BRUSH_SIZE_PX
    Column {
        Text(
            text = "Cỡ cọ: ${brushSizePx.roundToInt()}px (${minPx.toInt()}-${maxPx.toInt()}px)",
            style = MaterialTheme.typography.bodyMedium,
            color = KmojiTheme.colors.appTextPrimary
        )
        Slider(
            value = brushSizePx.coerceIn(minPx, maxPx),
            onValueChange = onSizeChange,
            valueRange = minPx..maxPx,
            modifier = Modifier.testTag("studio_brush_size_slider")
        )
    }
}

@Composable
private fun StudioOutlineCard(
    uiState: StickerStudioUiState,
    actions: StickerStudioActions
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_kmoji_border),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = colors.imeAccent
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Bo viền Sticker: ${uiState.outlineWidthPx}px " +
                        "(${outlineColorLabel(uiState.outlineColorPreset)})",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.appTextPrimary,
                    modifier = Modifier.testTag("studio_outline_readout")
                )
            }
            Slider(
                value = uiState.outlineWidthPx.toFloat(),
                onValueChange = { raw -> actions.onOutlineWidthChange(raw.roundToInt()) },
                valueRange = StickerOutlineRenderer.MIN_OUTLINE_PX.toFloat()..
                    StickerOutlineRenderer.MAX_OUTLINE_PX.toFloat(),
                steps = StickerOutlineRenderer.MAX_OUTLINE_PX - 1,
                modifier = Modifier.testTag("studio_outline_slider")
            )
            StudioOutlineColorPalette(
                selectedPreset = uiState.outlineColorPreset,
                onSelectPreset = actions.onSelectOutlineColor
            )
        }
    }
}

@Composable
private fun StudioOutlineColorPalette(
    selectedPreset: OutlineColorPreset,
    onSelectPreset: (OutlineColorPreset) -> Unit
) {
    val colors = KmojiTheme.colors
    LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("studio_border_swatches"),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(OutlineColorPreset.entries, key = { it.name }) { preset ->
            val isSelected = preset == selectedPreset
            val colorName = outlineColorLabel(preset)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onSelectPreset(preset) }
                    .semantics { contentDescription = "Màu viền $colorName" }
                    .testTag("studio_border_color_${preset.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) colors.imeAccent else colors.appOutline,
                            shape = CircleShape
                        )
                        .padding(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(preset.colorArgb))
                            .border(1.dp, colors.appOutline, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioTextOverlayCard(
    uiState: StickerStudioUiState,
    actions: StickerStudioActions
) {
    val colors = KmojiTheme.colors
    val layers = uiState.textOverlayState.layers
    val activeLayer = uiState.activeTextLayer

    Surface(
        modifier = Modifier.fillMaxWidth().testTag("studio_text_overlay_card"),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Chèn chữ Tiếng Việt (${layers.size}/${TextOverlayState.MAX_LAYERS})",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.appTextPrimary
                )
                OutlinedButton(
                    onClick = actions.onAddTextLayer,
                    enabled = layers.size < TextOverlayState.MAX_LAYERS,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("studio_add_text_layer"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(text = "Thêm lớp")
                }
            }
            StudioTextLayerSelectorRow(
                layers = layers,
                activeLayerId = activeLayer?.id,
                onSelect = actions.onSelectTextLayer,
                onRemove = actions.onRemoveTextLayer
            )
            if (activeLayer != null) {
                StudioActiveTextEditor(layer = activeLayer, actions = actions)
            }
        }
    }
}

@Composable
private fun StudioTextLayerSelectorRow(
    layers: List<TextOverlayLayer>,
    activeLayerId: String?,
    onSelect: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    if (layers.isEmpty()) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(layers, key = { _, layer -> layer.id }) { index, layer ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = layer.id == activeLayerId,
                    onClick = { onSelect(layer.id) },
                    label = { Text(text = "Lớp ${index + 1}") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("studio_text_layer_chip_$index")
                )
                OutlinedButton(
                    onClick = { onRemove(layer.id) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("studio_remove_text_layer_$index"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(text = "Xóa")
                }
            }
        }
    }
}

@Composable
private fun StudioActiveTextEditor(
    layer: TextOverlayLayer,
    actions: StickerStudioActions
) {
    val colors = KmojiTheme.colors
    OutlinedTextField(
        value = layer.text,
        onValueChange = actions.onUpdateTextContent,
        modifier = Modifier.fillMaxWidth().testTag("studio_text_input"),
        label = { Text(text = "Nội dung chữ") },
        maxLines = 2
    )
    StudioFontPickerRow(
        selectedFont = layer.font,
        onSelectFont = actions.onSelectTextFont
    )
    StudioTextColorPalette(
        selectedColorArgb = layer.colorArgb,
        onSelectColor = actions.onSelectTextColor
    )
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Viền chữ tương phản (Stroke)",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.appTextPrimary
        )
        Switch(
            checked = layer.strokeEnabled,
            onCheckedChange = actions.onToggleTextStroke,
            modifier = Modifier.testTag("studio_text_stroke_switch")
        )
    }
    StudioTextTransformSliders(
        layer = layer,
        onUpdateTransform = actions.onUpdateTextTransform
    )
}

@Composable
private fun StudioFontPickerRow(
    selectedFont: StudioFont,
    onSelectFont: (StudioFont) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("studio_font_selector"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(StudioFont.entries, key = { it.fontResourceName }) { font ->
            FilterChip(
                selected = font == selectedFont,
                onClick = { onSelectFont(font) },
                label = {
                    Text(
                        text = font.displayName,
                        fontFamily = font.toComposeFontFamily()
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("studio_font_${font.fontResourceName}")
            )
        }
    }
}

@Composable
private fun StudioTextColorPalette(
    selectedColorArgb: Int,
    onSelectColor: (Int) -> Unit
) {
    val colors = KmojiTheme.colors
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(OutlineColorPreset.entries, key = { "text_${it.name}" }) { preset ->
            val isSelected = preset.colorArgb == selectedColorArgb
            val label = outlineColorLabel(preset)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onSelectColor(preset.colorArgb) }
                    .semantics { contentDescription = "Màu chữ $label" }
                    .testTag("studio_text_color_${preset.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(preset.colorArgb))
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) colors.imeAccent else colors.appOutline,
                            shape = CircleShape
                        )
                )
            }
        }
    }
}

@Composable
private fun StudioTextTransformSliders(
    layer: TextOverlayLayer,
    onUpdateTransform: (Float, Float, Float, Float) -> Unit
) {
    val textColor = KmojiTheme.colors.appTextSecondary
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Vị trí dọc: ${layer.offsetY.roundToInt()}px",
            style = MaterialTheme.typography.bodySmall,
            color = textColor
        )
        Slider(
            value = layer.offsetY.coerceIn(-TEXT_OFFSET_RANGE, TEXT_OFFSET_RANGE),
            onValueChange = { nextY ->
                onUpdateTransform(layer.offsetX, nextY, layer.scale, layer.rotationDegrees)
            },
            valueRange = -TEXT_OFFSET_RANGE..TEXT_OFFSET_RANGE
        )
        val scalePercent = (layer.scale * 100f).roundToInt()
        val rotDeg = layer.rotationDegrees.roundToInt()
        Text(
            text = "Cỡ chữ: $scalePercent%  |  Xoay: $rotDeg°",
            style = MaterialTheme.typography.bodySmall,
            color = textColor
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Slider(
                value = layer.scale.coerceIn(TEXT_SCALE_MIN, TEXT_SCALE_MAX),
                onValueChange = { nextScale ->
                    onUpdateTransform(layer.offsetX, layer.offsetY, nextScale, layer.rotationDegrees)
                },
                valueRange = TEXT_SCALE_MIN..TEXT_SCALE_MAX,
                modifier = Modifier.weight(1f)
            )
            Slider(
                value = layer.rotationDegrees.coerceIn(-TEXT_ROTATION_RANGE, TEXT_ROTATION_RANGE),
                onValueChange = { nextDeg ->
                    onUpdateTransform(layer.offsetX, layer.offsetY, layer.scale, nextDeg)
                },
                valueRange = -TEXT_ROTATION_RANGE..TEXT_ROTATION_RANGE,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StudioPackSelectorCard(
    uiState: StickerStudioUiState,
    actions: StickerStudioActions
) {
    val colors = KmojiTheme.colors
    var newPackName by remember { mutableStateOf("") }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Bộ sticker cá nhân đích",
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.customPacks, key = { it.packId }) { pack ->
                    FilterChip(
                        selected = pack.packId == uiState.selectedPackId,
                        onClick = { actions.onSelectPack(pack.packId) },
                        label = { Text(text = pack.name) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("studio_pack_${pack.packId}")
                    )
                }
            }
            StudioQuickCreatePackRow(
                newPackName = newPackName,
                onNameChange = { newPackName = it },
                onCreate = {
                    actions.onCreatePack(newPackName)
                    newPackName = ""
                }
            )
            if (uiState.packCreateErrorMessage != null) {
                StudioErrorBanner(message = uiState.packCreateErrorMessage, tag = "studio_pack_create_error")
            }
        }
    }
}

@Composable
private fun StudioQuickCreatePackRow(
    newPackName: String,
    onNameChange: (String) -> Unit,
    onCreate: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = newPackName,
            onValueChange = onNameChange,
            modifier = Modifier.weight(1f).testTag("studio_new_pack_input"),
            label = { Text(text = "Tạo bộ mới") },
            singleLine = true
        )
        OutlinedButton(
            onClick = onCreate,
            modifier = Modifier.heightIn(min = 48.dp).testTag("studio_quick_create_pack"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(text = "Tạo bộ")
        }
    }
}

@Composable
private fun StudioSaveSheetCard(
    uiState: StickerStudioUiState,
    actions: StickerStudioActions
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = uiState.tagsInput,
                onValueChange = actions.onTagsChange,
                modifier = Modifier.fillMaxWidth().testTag("studio_tags_input"),
                label = { Text(text = "Từ khóa gợi ý (tags)") },
                placeholder = { Text(text = "cười, meme, hết cứu") },
                singleLine = true
            )
            StudioExportSpecsBox()
            if (uiState.saveErrorMessage != null) {
                StudioErrorBanner(
                    message = uiState.saveErrorMessage,
                    tag = "studio_save_error"
                )
            }
            Button(
                onClick = actions.onSaveSticker,
                enabled = uiState.hasImportedImage && !uiState.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("studio_save_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(colors.imeAccent, colors.imeKeyActionOn)
            ) {
                Text(text = if (uiState.isSaving) "Đang xuất và lưu..." else "Lưu Sticker")
            }
        }
    }
}

@Composable
private fun StudioExportSpecsBox() {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.appSurfaceVariant
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Thông số xuất chuẩn",
                style = MaterialTheme.typography.labelLarge,
                color = colors.appTextPrimary
            )
            Text(
                text = "Static WebP 512x512, <= 150 KB",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.appTextPrimary
            )
            Text(
                text = "Đồng bộ Room WAL + FTS4 lên bàn phím trong dưới 1 giây.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.appTextSecondary
            )
        }
    }
}

@Composable
private fun StudioSavedBanner(
    packName: String,
    onCreateAnother: () -> Unit,
    onClose: () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("studio_saved_banner"),
        shape = RoundedCornerShape(12.dp),
        color = colors.statusSuccessBg,
        border = BorderStroke(1.dp, colors.statusSuccess)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_kmoji_check_circle),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = colors.statusSuccess
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Đã lưu Sticker vào bộ \"$packName\" - Sẵn sàng trên bàn phím.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.statusSuccess
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCreateAnother,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(text = "Tạo sticker mới")
                }
                Button(
                    onClick = onClose,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(text = "Đóng Studio")
                }
            }
        }
    }
}

@Composable
private fun StudioErrorBanner(message: String, tag: String) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth().testTag(tag),
        shape = RoundedCornerShape(12.dp),
        color = colors.statusErrorBg,
        border = BorderStroke(1.dp, colors.statusError)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.statusError,
            modifier = Modifier.padding(12.dp)
        )
    }
}

private fun stepLabel(step: StickerStudioStep): String = when (step) {
    StickerStudioStep.PICK_IMAGE -> "Chọn ảnh"
    StickerStudioStep.SEGMENT -> "Tách nền"
    StickerStudioStep.BRUSH_MASK -> "Cọ"
    StickerStudioStep.OUTLINE_AND_TEXT -> "Viền & Chữ"
    StickerStudioStep.SAVE_SHEET -> "Lưu"
}

private fun outlineColorLabel(preset: OutlineColorPreset): String = when (preset) {
    OutlineColorPreset.WHITE -> "Trắng"
    OutlineColorPreset.BLACK -> "Đen"
    OutlineColorPreset.YELLOW -> "Vàng"
    OutlineColorPreset.PINK -> "Hồng"
    OutlineColorPreset.BLUE -> "Xanh dương"
    OutlineColorPreset.GREEN -> "Xanh lá"
    OutlineColorPreset.ORANGE -> "Cam"
    OutlineColorPreset.PURPLE -> "Tím"
}

internal fun StudioFont.toComposeFontFamily(): FontFamily = when (this) {
    StudioFont.BE_VIETNAM_PRO_BOLD -> KmojiStudioFonts.BeVietnamProBold
    StudioFont.BALOO_2_EXTRABOLD -> KmojiStudioFonts.Baloo2ExtraBold
    StudioFont.BANGERS_REGULAR -> KmojiStudioFonts.BangersRegular
    StudioFont.JETBRAINS_MONO_BOLD -> KmojiStudioFonts.JetBrainsMonoBold
}
