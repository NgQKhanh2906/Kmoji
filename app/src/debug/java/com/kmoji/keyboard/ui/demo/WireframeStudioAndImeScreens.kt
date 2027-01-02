package com.kmoji.keyboard.ui.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.ui.theme.KmojiTheme

enum class StudioStep {
    PICK_IMAGE,
    SEGMENT,
    BRUSH_MASK,
    OUTLINE_AND_TEXT,
    SAVE_SHEET
}

enum class ImeDrawerTab {
    STICKER,
    KAOMOJI,
    CLIPBOARD,
    QUICK_PHRASES
}

@Composable
fun WireframeStudioScreen(
    darkTheme: Boolean = false,
    onToggleTheme: (() -> Unit)? = null,
    onBackToHub: (() -> Unit)? = null
) {
    var currentStep by remember { mutableStateOf(StudioStep.PICK_IMAGE) }
    var state by remember { mutableStateOf(StudioPreviewState()) }
    val actions = remember { buildStudioActions({ state }, { state = it }) }

    KmojiTheme(darkTheme = darkTheme) {
        Scaffold(
            containerColor = KmojiTheme.colors.appBackground,
            topBar = { DemoPrototypeTopBar("Sticker Studio", onBackToHub, onToggleTheme) },
            bottomBar = { StudioBottomNavBar(currentStep, { currentStep = it }, actions.onSaveSticker) }
        ) { innerPadding ->
            StudioScreenContent(
                currentStep = currentStep,
                state = state,
                actions = actions,
                onSelectStep = { currentStep = it },
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            )
        }
    }
}

@Composable
private fun StudioScreenContent(
    currentStep: StudioStep,
    state: StudioPreviewState,
    actions: StudioControlActions,
    onSelectStep: (StudioStep) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(currentStep) { listState.scrollToItem(0) }
    Column(modifier = modifier) {
        StudioStepChipBar(currentStep = currentStep, onSelectStep = onSelectStep)
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("studio_content_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (currentStep != StudioStep.PICK_IMAGE) {
                item { StudioInteractiveCanvas(state, currentStep, actions.onApplyStroke) }
            }
            studioStepItems(currentStep = currentStep, state = state, actions = actions)
        }
    }
}

private fun LazyListScope.studioStepItems(
    currentStep: StudioStep,
    state: StudioPreviewState,
    actions: StudioControlActions
) {
    when (currentStep) {
        StudioStep.PICK_IMAGE -> {
            item {
                StudioImportActionsCard(state.importNotice, actions.onPickFromGallery, actions.onCaptureCamera)
            }
            item {
                StudioSampleStickerGridCard(
                    DemoFixtures.studioSampleStickers,
                    state.selectedSticker.id,
                    actions.onSelectSticker
                )
            }
        }
        StudioStep.SEGMENT -> item { StudioSegmentPanel(state, actions) }
        StudioStep.BRUSH_MASK -> item { StudioBrushMaskPanel(state, actions) }
        StudioStep.OUTLINE_AND_TEXT -> {
            item { StudioOutlineControlsCard(state, actions) }
            item { StudioTextOverlayCard(state, actions) }
        }
        StudioStep.SAVE_SHEET -> {
            item { StudioPackSelectorCard(state, actions) }
            item { StudioSaveActionCard(state, actions) }
            if (state.isSaved) {
                item { StudioSavedConfirmationBanner(state.selectedPackName) }
            }
        }
    }
}

@Composable
fun WireframeImePreviewScreen(
    darkTheme: Boolean = false,
    onToggleTheme: (() -> Unit)? = null,
    onOpenStudio: () -> Unit = {},
    onBackToHub: (() -> Unit)? = null
) {
    var state by remember { mutableStateOf(ImePreviewState()) }
    val callbacks = remember(onOpenStudio) {
        buildImeCallbacks({ state }, { state = it }, onOpenStudio)
    }

    KmojiTheme(darkTheme = darkTheme) {
        Scaffold(
            containerColor = KmojiTheme.colors.appBackground,
            topBar = { DemoPrototypeTopBar("Bàn phím phụ IME", onBackToHub, onToggleTheme) }
        ) { innerPadding ->
            Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("ime_upper_viewport"),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item { ImeMockChatCard(state.chatMessages, state.statusNote) }
                    item { ImeGeometrySlidersCard(state, callbacks) }
                    item { ImeFallbackAndInsetCard(state, callbacks) }
                }
                ImeDrawerContainer(state = state, callbacks = callbacks)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DemoPrototypeTopBar(
    title: String,
    onBackToHub: (() -> Unit)?,
    onToggleTheme: (() -> Unit)?
) {
    val colors = KmojiTheme.colors
    TopAppBar(
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
            if (onBackToHub != null) {
                TextButton(
                    onClick = onBackToHub,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("demo_back_to_hub")
                ) {
                    Text(text = "Trở về")
                }
            }
        },
        actions = {
            if (onToggleTheme != null) {
                TextButton(onClick = onToggleTheme, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(text = "Đổi nền")
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.appSurface,
            titleContentColor = colors.appTextPrimary
        )
    )
}

@Composable
private fun StudioStepChipBar(
    currentStep: StudioStep,
    onSelectStep: (StudioStep) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(KmojiTheme.colors.appSurface)
            .testTag("studio_step_bar"),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(StudioStep.entries, key = { it.name }) { step ->
            FilterChip(
                selected = step == currentStep,
                onClick = { onSelectStep(step) },
                label = { Text(text = studioStepLabel(step)) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("studio_step_${step.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun StudioBottomNavBar(
    currentStep: StudioStep,
    onStepChange: (StudioStep) -> Unit,
    onSave: () -> Unit
) {
    val steps = StudioStep.entries
    val currentIndex = steps.indexOf(currentStep)
    Surface(modifier = Modifier.fillMaxWidth(), color = KmojiTheme.colors.appSurface, shadowElevation = 2.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { if (currentIndex > 0) onStepChange(steps[currentIndex - 1]) },
                enabled = currentIndex > 0,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("studio_prev_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(text = "Quay lại")
            }
            Button(
                onClick = {
                    if (currentIndex < steps.lastIndex) onStepChange(steps[currentIndex + 1]) else onSave()
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("studio_next_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(text = if (currentIndex < steps.lastIndex) "Tiếp theo" else "Hoàn tất")
            }
        }
    }
}

private fun buildStudioActions(
    getState: () -> StudioPreviewState,
    setState: (StudioPreviewState) -> Unit
): StudioControlActions = StudioControlActions(
    onSelectSticker = { s -> setState(getState().copy(selectedSticker = s, isSaved = false)) },
    onPickFromGallery = {
        val sample = DemoFixtures.studioSampleStickers.first()
        val notice = "Đã chọn ảnh từ thư viện (1024px)."
        setState(getState().copy(selectedSticker = sample, importNotice = notice, isSaved = false))
    },
    onCaptureCamera = {
        val sample = DemoFixtures.studioSampleStickers.last()
        val notice = "Đã chụp ảnh tạm từ Camera (1024px)."
        setState(getState().copy(selectedSticker = sample, importNotice = notice, isSaved = false))
    },
    onToggleAiSegment = { on -> setState(getState().copy(aiSegmented = on, isSaved = false)) },
    onToggleManualCut = {
        val cur = getState()
        setState(cur.copy(manualCutEnabled = !cur.manualCutEnabled, isSaved = false))
    },
    onSelectBrushMode = { m -> setState(getState().copy(brushMode = m)) },
    onBrushSizeChange = { sz -> setState(getState().copy(brushSizePx = sz)) },
    onToggleMagnifier = { on -> setState(getState().copy(magnifierEnabled = on)) },
    onApplyStroke = { setState(getState().withAppliedStroke()) },
    onUndo = { setState(getState().withUndo()) },
    onRedo = { setState(getState().withRedo()) },
    onOutlineWidthChange = { w -> setState(getState().copy(outlineWidthPx = w, isSaved = false)) },
    onSelectBorderColor = { i -> setState(getState().copy(borderColorIndex = i, isSaved = false)) },
    onSelectTextLayer = { id -> setState(getState().copy(activeTextLayerId = id)) },
    onUpdateTextContent = { t -> setState(getState().withUpdatedActiveTextLayer { it.copy(text = t) }) },
    onSelectFont = { f -> setState(getState().withUpdatedActiveTextLayer { it.copy(fontOption = f) }) },
    onSelectTextColor = { c -> setState(getState().withUpdatedActiveTextLayer { it.copy(colorIndex = c) }) },
    onToggleTextStroke = { on -> setState(getState().withUpdatedActiveTextLayer { it.copy(strokeEnabled = on) }) },
    onAddTextLayer = { setState(getState().withAddedTextLayer()) },
    onRemoveTextLayer = { id -> setState(getState().withRemovedTextLayer(id)) },
    onSelectPack = { p -> setState(getState().copy(selectedPackName = p, isSaved = false)) },
    onCreatePack = { name ->
        val cur = getState()
        setState(cur.copy(customPacks = (cur.customPacks + name).distinct(), selectedPackName = name, isSaved = false))
    },
    onTagsChange = { tags -> setState(getState().copy(tagsText = tags, isSaved = false)) },
    onSaveSticker = { setState(getState().copy(isSaved = true)) }
)

private fun buildImeCallbacks(
    getState: () -> ImePreviewState,
    setState: (ImePreviewState) -> Unit,
    onOpenStudio: () -> Unit
): ImePreviewCallbacks = ImePreviewCallbacks(
    onHeightChange = { h -> setState(getState().copy(drawerHeightDp = h)) },
    onMarginChange = { m -> setState(getState().copy(horizontalMarginDp = m)) },
    onToggleFallbackBanner = { on -> setState(getState().copy(showFallbackBanner = on)) },
    onSelectNavInset = { mode -> setState(getState().copy(navInsetMode = mode)) },
    onSelectTab = { tab -> setState(getState().copy(activeTab = tab)) },
    onSearchQueryChange = { q -> setState(getState().copy(searchQuery = q)) },
    onSelectPack = { id -> setState(getState().copy(selectedPackId = id, searchQuery = "")) },
    onBackToGboard = {
        setState(getState().copy(statusNote = "Đã gọi switchToPreviousInputMethod() quay lại Gboard"))
    },
    onQuickSendFallback = {
        val msg = "[Share Intent] Gửi ảnh PNG qua ứng dụng chat đích"
        setState(getState().withSentText(msg, "Đã chạy Tầng 4: ACTION_SEND image/png"))
    },
    onSendSticker = { s -> setState(getState().withSentSticker(s)) },
    onOpenStudio = onOpenStudio,
    onSelectKaomojiGroup = { idx -> setState(getState().copy(selectedKaomojiGroupIndex = idx)) },
    onInsertKaomoji = { k -> setState(getState().withSentText(k, "Đã chèn Kaomoji: $k")) },
    onPasteClipboard = { e -> setState(getState().withSentText(e.text, "Đã dán từ Clipboard")) },
    onTogglePinClipboard = { id -> setState(getState().withToggledClipboardPin(id)) },
    onDeleteClipboard = { id ->
        val cur = getState()
        setState(cur.copy(clipboardEntries = cur.clipboardEntries.filterNot { it.id == id }))
    },
    onClearUnpinnedClipboard = {
        val cur = getState()
        val pinned = cur.clipboardEntries.filter { it.isPinned }
        setState(cur.copy(clipboardEntries = pinned, statusNote = "Đã xóa mục chưa ghim"))
    },
    onInsertQuickPhrase = { p -> setState(getState().withSentText(p.content, "Đã chèn mẫu câu: ${p.title}")) }
)
