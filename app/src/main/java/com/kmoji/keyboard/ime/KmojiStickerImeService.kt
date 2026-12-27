package com.kmoji.keyboard.ime

import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import com.kmoji.keyboard.KmojiApplication
import com.kmoji.keyboard.MainActivity
import com.kmoji.keyboard.R
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.data.local.KmojiPreferencesData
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

    private var composeView: ComposeView? = null
    private var layoutChangeListener: View.OnLayoutChangeListener? = null

    override fun onCreate() {
        super.onCreate()
        composeLifecycleOwner.onCreate()
        val preferences = (applicationContext as? KmojiApplication)?.appContainer?.preferences
            ?: KmojiPreferences.create(applicationContext)
        serviceScope.launch {
            preferences.prefsFlow.collectLatest { prefs ->
                prefsState.value = prefs
                composeView?.let { ViewCompat.requestApplyInsets(it) }
            }
        }
    }

    override fun onCreateInputView(): View {
        detachInputView()
        window?.window?.decorView?.let { composeLifecycleOwner.attachToView(it) }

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
                    ImeHostContainer(
                        prefs = prefs,
                        insets = insets,
                        onSwitchPreviousIme = { switchToPreviousIme() },
                        onOpenCompanion = {
                            val intent = Intent(this@KmojiStickerImeService, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            startActivity(intent)
                        },
                        bodyContent = { ImeDrawerContent(prefs = prefs) }
                    )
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

    @Composable
    protected open fun ImeDrawerContent(prefs: KmojiPreferencesData) {
        val colors = KmojiTheme.colors
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Ngăn Sticker Kmoji (${deviceDetector.osVersionLabel()} - ${prefs.imeDrawerHeightDp}dp)",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.imeTextSecondary
            )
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
}

@Composable
private fun ImeHostContainer(
    prefs: KmojiPreferencesData,
    insets: ImeInsetsSpec,
    onSwitchPreviousIme: () -> Unit,
    onOpenCompanion: () -> Unit,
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .background(colors.imeToolbarSurface)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onSwitchPreviousIme,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(text = "ABC", style = MaterialTheme.typography.labelLarge, color = colors.imeAccent)
                }
                Text(text = "Kmoji", style = MaterialTheme.typography.titleSmall, color = colors.imeTextPrimary)
                IconButton(onClick = onOpenCompanion, modifier = Modifier.size(48.dp)) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_kmoji_settings),
                        contentDescription = "Cài đặt Kmoji",
                        tint = colors.imeTextSecondary
                    )
                }
            }
            HorizontalDivider(color = colors.imeToolbarDivider)
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                bodyContent()
            }
        }
    }
}
