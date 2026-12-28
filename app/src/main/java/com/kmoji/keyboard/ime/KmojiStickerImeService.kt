package com.kmoji.keyboard.ime

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.lifecycle.ViewModelProvider
import com.kmoji.keyboard.KmojiApplication
import com.kmoji.keyboard.MainActivity
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.data.local.KmojiPreferencesData
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.di.AppContainer
import com.kmoji.keyboard.ime.clipboard.ClipboardMonitor
import com.kmoji.keyboard.ime.drawer.ClipboardPanel
import com.kmoji.keyboard.ime.drawer.EmojiKaomojiPanel
import com.kmoji.keyboard.ime.drawer.QuickPhrasePanel
import com.kmoji.keyboard.ime.drawer.StickerDrawerCallbacks
import com.kmoji.keyboard.ime.drawer.StickerDrawerEvent
import com.kmoji.keyboard.ime.drawer.StickerDrawerScreen
import com.kmoji.keyboard.ime.drawer.StickerDrawerViewModel
import com.kmoji.keyboard.ime.drawer.UtilityPanelsUiState
import com.kmoji.keyboard.ime.drawer.UtilityPanelsViewModel
import com.kmoji.keyboard.ime.host.ImeComposeLifecycleOwner
import com.kmoji.keyboard.ime.redmi.GestureExclusionHelper
import com.kmoji.keyboard.ime.redmi.HyperOsInsetsHelper
import com.kmoji.keyboard.ime.redmi.ImeInsetsSpec
import com.kmoji.keyboard.ime.redmi.XiaomiDeviceDetector
import com.kmoji.keyboard.ui.theme.KmojiTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Companion sticker and utility IME service hosting Jetpack Compose safely through
 * [ImeComposeLifecycleOwner], with HyperOS/Redmi navigation inset and gesture exclusion support.
 */
@Suppress("TooManyFunctions")
open class KmojiStickerImeService : InputMethodService() {

    protected val composeLifecycleOwner = ImeComposeLifecycleOwner()
    protected val deviceDetector = XiaomiDeviceDetector()
    protected val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val prefsState = MutableStateFlow(KmojiPreferencesData())
    private val insetsState = MutableStateFlow(
        ImeInsetsSpec(
            bottomInsetPx = 0,
            bottomInsetDp = 0,
            horizontalPaddingPx = 0,
            horizontalPaddingDp = KmojiPreferences.DEFAULT_HORIZONTAL_MARGIN_DP
        )
    )

    private var fallbackContainer: AppContainer? = null
    private var clipboardMonitor: ClipboardMonitor? = null
    private var composeView: ComposeView? = null
    private var layoutChangeListener: View.OnLayoutChangeListener? = null

    override fun onCreate() {
        super.onCreate()
        composeLifecycleOwner.onCreate()
        val container = resolveAppContainer()
        clipboardMonitor = ClipboardMonitor(
            context = applicationContext,
            utilityRepository = container.utilityRepository,
            scope = serviceScope
        ).also { it.start() }
        serviceScope.launch {
            container.preferences.prefsFlow.collectLatest { prefs ->
                prefsState.value = prefs
                clipboardMonitor?.setMonitoringEnabled(prefs.enableClipboardMonitor)
                composeView?.let { ViewCompat.requestApplyInsets(it) }
            }
        }
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        clipboardMonitor?.updateEditorInfo(attribute)
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        clipboardMonitor?.updateEditorInfo(info)
    }

    override fun onCreateInputView(): View {
        detachInputView()
        window?.window?.decorView?.let { composeLifecycleOwner.attachToView(it) }

        val container = resolveAppContainer()
        val drawerViewModel = ViewModelProvider(
            composeLifecycleOwner,
            StickerDrawerViewModel.factory(container)
        )[StickerDrawerViewModel::class.java]
        val utilityViewModel = ViewModelProvider(
            composeLifecycleOwner,
            UtilityPanelsViewModel.factory(container)
        )[UtilityPanelsViewModel::class.java]

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            composeLifecycleOwner.attachToView(this)
            setContent {
                val prefs by prefsState.collectAsState()
                val insets by insetsState.collectAsState()
                val darkTheme = when (prefs.themeMode) {
                    "DARK" -> true
                    "LIGHT" -> false
                    else -> isSystemInDarkTheme()
                }
                KmojiTheme(darkTheme = darkTheme) {
                    ImeHostContainer(prefs = prefs, insets = insets) {
                        ImeDrawerContent(
                            drawerViewModel = drawerViewModel,
                            utilityViewModel = utilityViewModel,
                            stickerFileStore = container.stickerFileStore
                        )
                    }
                }
            }
        }

        val listener = View.OnLayoutChangeListener { targetView, _, _, _, _, _, _, _, _ ->
            GestureExclusionHelper.applyToView(targetView)
        }
        view.addOnLayoutChangeListener(listener)
        HyperOsInsetsHelper.attachInsetsListener(
            view = view,
            horizontalMarginDpProvider = { prefsState.value.horizontalMarginDp },
            onInsetsChanged = { spec -> insetsState.value = spec }
        )

        composeView = view
        layoutChangeListener = listener
        return view
    }

    override fun onWindowShown() {
        super.onWindowShown()
        window?.window?.decorView?.let { composeLifecycleOwner.attachToView(it) }
        composeLifecycleOwner.onWindowShown()
        composeView?.let { GestureExclusionHelper.applyToView(it) }
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        composeLifecycleOwner.onWindowHidden()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onDestroy() {
        clipboardMonitor?.stop()
        clipboardMonitor = null
        serviceScope.cancel()
        composeLifecycleOwner.onDestroy()
        detachInputView()
        window?.window?.decorView?.let { composeLifecycleOwner.detachFromView(it) }
        super.onDestroy()
    }

    fun switchToPreviousIme(): Boolean {
        val switched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                switchToPreviousInputMethod()
            } catch (_: IllegalStateException) {
                false
            }
        } else {
            false
        }
        if (!switched) {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        }
        return switched
    }

    fun launchStickerStudio(): Boolean {
        val studioIntent = Intent()
            .setClassName(packageName, STUDIO_ACTIVITY_CLASS_NAME)
            .putExtra(EXTRA_SOURCE, SOURCE_IME_DRAWER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            startActivity(studioIntent)
            true
        } catch (_: ActivityNotFoundException) {
            val fallbackIntent = Intent(this, MainActivity::class.java)
                .putExtra(EXTRA_SOURCE, SOURCE_IME_DRAWER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                startActivity(fallbackIntent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        } catch (_: SecurityException) {
            false
        }
    }

    fun commitUtilityText(text: String): Boolean {
        if (text.isEmpty()) {
            return false
        }
        val connection = currentInputConnection ?: return false
        return connection.commitText(text, 1)
    }

    fun openCompanionApp(): Boolean {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    @Composable
    protected open fun ImeDrawerContent(
        drawerViewModel: StickerDrawerViewModel,
        utilityViewModel: UtilityPanelsViewModel,
        stickerFileStore: StickerFileStore
    ) {
        val uiState by drawerViewModel.uiState.collectAsState()
        val utilityState by utilityViewModel.uiState.collectAsState()
        LaunchedEffect(drawerViewModel) {
            drawerViewModel.events.collect { event ->
                if (event is StickerDrawerEvent.ReturnToPreviousIme) {
                    switchToPreviousIme()
                }
            }
        }
        val callbacks = remember(drawerViewModel) {
            buildStickerDrawerCallbacks(drawerViewModel)
        }
        StickerDrawerScreen(
            uiState = uiState,
            callbacks = callbacks,
            stickerModelResolver = { relativePath ->
                resolveStickerModel(stickerFileStore, relativePath)
            },
            kaomojiContent = { KaomojiDrawerSlot(utilityViewModel, utilityState) },
            clipboardContent = { ClipboardDrawerSlot(utilityViewModel, utilityState) },
            quickPhraseContent = { QuickPhraseDrawerSlot(utilityViewModel, utilityState) }
        )
    }

    private fun buildStickerDrawerCallbacks(
        drawerViewModel: StickerDrawerViewModel
    ): StickerDrawerCallbacks = StickerDrawerCallbacks(
        onBackToGboard = { switchToPreviousIme() },
        onOpenStudio = { launchStickerStudio() },
        onSelectTab = drawerViewModel::selectTab,
        onSearchQueryChange = drawerViewModel::onSearchQueryChange,
        onSelectPack = drawerViewModel::selectPack,
        onStickerClick = { sticker ->
            drawerViewModel.onStickerClicked(
                sticker = sticker,
                editorInfo = currentInputEditorInfo,
                inputConnection = currentInputConnection
            )
        },
        onQuickShare = drawerViewModel::triggerQuickShare,
        onDismissFallbackBanner = drawerViewModel::dismissFallbackBanner,
        onDismissError = drawerViewModel::dismissError
    )

    @Composable
    protected open fun KaomojiDrawerSlot(
        utilityViewModel: UtilityPanelsViewModel,
        utilityState: UtilityPanelsUiState
    ) {
        EmojiKaomojiPanel(
            uiState = utilityState,
            onSelectCategory = utilityViewModel::selectKaomojiCategory,
            onSelectItem = { text, category ->
                utilityViewModel.onKaomojiSelected(text, category, ::commitUtilityText)
            }
        )
    }

    @Composable
    protected open fun ClipboardDrawerSlot(
        utilityViewModel: UtilityPanelsViewModel,
        utilityState: UtilityPanelsUiState
    ) {
        ClipboardPanel(
            items = utilityState.clipboardItems,
            monitoringEnabled = utilityState.clipboardMonitoringEnabled,
            errorMessage = utilityState.clipboardErrorMessage,
            onPaste = { item -> utilityViewModel.onClipboardItemClick(item, ::commitUtilityText) },
            onTogglePin = utilityViewModel::toggleClipboardPin,
            onDelete = utilityViewModel::deleteClipboardItem,
            onClearUnpinned = utilityViewModel::clearUnpinnedClipboard,
            onDismissError = utilityViewModel::dismissClipboardError
        )
    }

    @Composable
    protected open fun QuickPhraseDrawerSlot(
        utilityViewModel: UtilityPanelsViewModel,
        utilityState: UtilityPanelsUiState
    ) {
        QuickPhrasePanel(
            phrases = utilityState.quickPhrases,
            onSelectPhrase = { phrase ->
                utilityViewModel.onQuickPhraseClick(phrase, ::commitUtilityText)
            },
            onOpenPhraseSettings = { openCompanionApp() }
        )
    }

    protected fun resolveAppContainer(): AppContainer {
        val app = applicationContext as? KmojiApplication
        return app?.appContainer ?: fallbackContainer ?: AppContainer(applicationContext).also {
            fallbackContainer = it
        }
    }

    private fun resolveStickerModel(
        stickerFileStore: StickerFileStore,
        relativePath: String
    ): Any? {
        if (relativePath.isBlank()) {
            return null
        }
        return try {
            stickerFileStore.resolveRelativeFile(relativePath).takeIf { it.isFile }
        } catch (_: SecurityException) {
            null
        }
    }

    private fun detachInputView() {
        val existingView = composeView ?: return
        layoutChangeListener?.let { existingView.removeOnLayoutChangeListener(it) }
        HyperOsInsetsHelper.detachInsetsListener(existingView)
        GestureExclusionHelper.clearFromView(existingView)
        composeLifecycleOwner.detachFromView(existingView)
        composeView = null
        layoutChangeListener = null
    }

    companion object {
        const val STUDIO_ACTIVITY_CLASS_NAME =
            "com.kmoji.keyboard.features.studio.StickerStudioActivity"
        const val EXTRA_SOURCE = "extra_source"
        const val SOURCE_IME_DRAWER = "IME_DRAWER"
    }
}

@Composable
private fun ImeHostContainer(
    prefs: KmojiPreferencesData,
    insets: ImeInsetsSpec,
    bodyContent: @Composable () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(modifier = Modifier.fillMaxWidth(), color = colors.imeBackground) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = insets.horizontalPaddingDp.dp,
                    end = insets.horizontalPaddingDp.dp,
                    bottom = insets.bottomInsetDp.dp
                )
                .height(prefs.imeDrawerHeightDp.dp)
        ) {
            HorizontalDivider(thickness = 1.dp, color = colors.imeToolbarDivider)
            Box(modifier = Modifier.fillMaxSize()) {
                bodyContent()
            }
        }
    }
}
