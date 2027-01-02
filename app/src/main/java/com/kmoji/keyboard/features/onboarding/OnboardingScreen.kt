@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.features.onboarding

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kmoji.keyboard.R
import com.kmoji.keyboard.features.settings.SettingsViewModel
import com.kmoji.keyboard.ime.redmi.XiaomiDeviceDetector
import com.kmoji.keyboard.ui.theme.KmojiTheme

private const val TOTAL_ONBOARDING_STEPS = 3
private const val ONBOARDING_STEP_TRANSITION_MS = 200
private const val ONBOARDING_SLIDE_DIVISOR = 5

object OnboardingImeHelper {

    fun openInputMethodSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        val opened = try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
        return opened || RedmiSettingsLauncher.openAppDetailsSettings(context)
    }

    fun showInputMethodPicker(context: Context): Boolean {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            ?: return false
        return try {
            imm.showInputMethodPicker()
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        }
    }

    fun isKmojiImeEnabled(context: Context): Boolean {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            ?: return false
        return try {
            imm.enabledInputMethodList.any { it.packageName == context.packageName }
        } catch (_: SecurityException) {
            false
        }
    }

    fun isKmojiImeSelected(context: Context): Boolean {
        return try {
            val defaultIme = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            ).orEmpty()
            defaultIme.startsWith("${context.packageName}/")
        } catch (_: SecurityException) {
            false
        }
    }
}

data class OnboardingCallbacks(
    val onOpenImeSettings: () -> Unit,
    val onShowImePicker: () -> Unit,
    val onRedmiAcknowledgedChange: (Boolean) -> Unit,
    val onCompleteOnboarding: () -> Unit,
    val onClose: () -> Unit
)

@Composable
fun OnboardingScreen(
    viewModel: SettingsViewModel,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    deviceDetector: XiaomiDeviceDetector = remember { XiaomiDeviceDetector() }
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var imeEnabled by remember { mutableStateOf(OnboardingImeHelper.isKmojiImeEnabled(context)) }
    var imeSelected by remember { mutableStateOf(OnboardingImeHelper.isKmojiImeSelected(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                imeEnabled = OnboardingImeHelper.isKmojiImeEnabled(context)
                imeSelected = OnboardingImeHelper.isKmojiImeSelected(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    OnboardingScreenContent(
        imeEnabled = imeEnabled,
        imeSelected = imeSelected,
        redmiAcknowledged = uiState.redmiChecklistAcknowledged,
        horizontalMarginDp = uiState.horizontalMarginDp,
        deviceDetector = deviceDetector,
        callbacks = OnboardingCallbacks(
            onOpenImeSettings = { OnboardingImeHelper.openInputMethodSettings(context) },
            onShowImePicker = { OnboardingImeHelper.showInputMethodPicker(context) },
            onRedmiAcknowledgedChange = viewModel::markRedmiChecklistAcknowledged,
            onCompleteOnboarding = {
                viewModel.markOnboardingCompleted(true)
                onFinish()
            },
            onClose = onFinish
        ),
        modifier = modifier
    )
}

@Suppress("LongParameterList")
@Composable
fun OnboardingScreenContent(
    imeEnabled: Boolean,
    imeSelected: Boolean,
    redmiAcknowledged: Boolean,
    horizontalMarginDp: Int,
    callbacks: OnboardingCallbacks,
    modifier: Modifier = Modifier,
    initialStep: Int = 1,
    deviceDetector: XiaomiDeviceDetector = remember { XiaomiDeviceDetector() }
) {
    var currentStep by rememberSaveable(initialStep) {
        mutableIntStateOf(initialStep.coerceIn(1, TOTAL_ONBOARDING_STEPS))
    }
    var testInputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(currentStep) {
        listState.scrollToItem(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KmojiTheme.colors.appBackground)
            .navigationBarsPadding()
    ) {
        OnboardingTopBar(onClose = callbacks.onClose)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().testTag("onboarding_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "progress") { OnboardingProgressHeader(currentStep = currentStep) }
            item(key = "step_card") {
                OnboardingStepContent(
                    currentStep = currentStep,
                    imeEnabled = imeEnabled,
                    imeSelected = imeSelected,
                    testInputText = testInputText,
                    redmiAcknowledged = redmiAcknowledged,
                    horizontalMarginDp = horizontalMarginDp,
                    deviceDetector = deviceDetector,
                    onTestInputChange = { testInputText = it },
                    callbacks = callbacks
                )
            }
            item(key = "footer") {
                OnboardingFooterRow(
                    currentStep = currentStep,
                    onPrevious = { currentStep = (currentStep - 1).coerceAtLeast(1) },
                    onNextOrFinish = {
                        if (currentStep < TOTAL_ONBOARDING_STEPS) {
                            currentStep += 1
                        } else {
                            callbacks.onCompleteOnboarding()
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnboardingTopBar(onClose: () -> Unit) {
    val colors = KmojiTheme.colors
    TopAppBar(
        title = { Text(text = "Thiết lập Kmoji", style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
            TextButton(
                onClick = onClose,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("onboarding_close_button")
            ) {
                Text(text = "Trở về")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.appBackground,
            titleContentColor = colors.appTextPrimary
        )
    )
}

@Suppress("LongParameterList")
@Composable
private fun OnboardingStepContent(
    currentStep: Int,
    imeEnabled: Boolean,
    imeSelected: Boolean,
    testInputText: String,
    redmiAcknowledged: Boolean,
    horizontalMarginDp: Int,
    deviceDetector: XiaomiDeviceDetector,
    onTestInputChange: (String) -> Unit,
    callbacks: OnboardingCallbacks
) {
    AnimatedContent(
        targetState = currentStep,
        transitionSpec = {
            val forward = targetState >= initialState
            val enter = slideInHorizontally(tween(ONBOARDING_STEP_TRANSITION_MS)) { width ->
                if (forward) width / ONBOARDING_SLIDE_DIVISOR else -width / ONBOARDING_SLIDE_DIVISOR
            } + fadeIn(tween(ONBOARDING_STEP_TRANSITION_MS))
            val exit = slideOutHorizontally(tween(ONBOARDING_STEP_TRANSITION_MS)) { width ->
                if (forward) -width / ONBOARDING_SLIDE_DIVISOR else width / ONBOARDING_SLIDE_DIVISOR
            } + fadeOut(tween(ONBOARDING_STEP_TRANSITION_MS))
            enter.togetherWith(exit)
        },
        label = "onboarding_step_content"
    ) { step ->
        when (step) {
            1 -> OnboardingStepOneCard(
                imeEnabled = imeEnabled,
                onEnableIme = callbacks.onOpenImeSettings
            )
            2 -> OnboardingStepTwoCard(
                imeSelected = imeSelected,
                testInputText = testInputText,
                onPickIme = callbacks.onShowImePicker,
                onTestInputChange = onTestInputChange
            )
            else -> OnboardingStepThreeCard(
                redmiAcknowledged = redmiAcknowledged,
                horizontalMarginDp = horizontalMarginDp,
                deviceDetector = deviceDetector,
                onRedmiAcknowledgedChange = callbacks.onRedmiAcknowledgedChange
            )
        }
    }
}

@Composable
private fun OnboardingProgressHeader(currentStep: Int) {
    val colors = KmojiTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Bước $currentStep / $TOTAL_ONBOARDING_STEPS",
            style = MaterialTheme.typography.labelLarge,
            color = colors.imeAccent,
            modifier = Modifier.testTag("onboarding_step_label")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (step in 1..TOTAL_ONBOARDING_STEPS) {
                val activeColor by animateColorAsState(
                    targetValue = if (step <= currentStep) colors.imeAccent else colors.appOutline,
                    animationSpec = tween(ONBOARDING_STEP_TRANSITION_MS),
                    label = "onboarding_progress_$step"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(activeColor)
                )
            }
        }
    }
}

@Composable
private fun OnboardingStepOneCard(
    imeEnabled: Boolean,
    onEnableIme: () -> Unit
) {
    val colors = KmojiTheme.colors
    OnboardingCardShell(
        stepNumber = 1,
        illustrationRes = R.drawable.ill_onboarding_enable_ime,
        title = "Bật bàn phím phụ Kmoji",
        description = "Mở Cài đặt phương thức nhập và bật Kmoji để dùng Sticker, Kaomoji, " +
            "Clipboard và Mẫu câu nhanh cùng Gboard."
    ) {
        Button(
            onClick = onEnableIme,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("onboarding_enable_ime_button"),
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (imeEnabled) colors.statusSuccessBg else colors.imeAccent,
                contentColor = if (imeEnabled) colors.statusSuccess else colors.imeKeyActionOn
            )
        ) {
            Text(text = if (imeEnabled) "Đã bật bàn phím Kmoji" else "Mở cài đặt bàn phím")
        }
    }
}

@Composable
private fun OnboardingStepTwoCard(
    imeSelected: Boolean,
    testInputText: String,
    onPickIme: () -> Unit,
    onTestInputChange: (String) -> Unit
) {
    val colors = KmojiTheme.colors
    OnboardingCardShell(
        stepNumber = 2,
        illustrationRes = R.drawable.ill_onboarding_pick_default,
        title = "Chuyển sang bàn phím Kmoji",
        description = "Mở hộp thoại chọn phương thức nhập để chuyển sang Kmoji. Bạn có thể " +
            "quay lại Gboard bất kỳ lúc nào bằng nút 1 chạm trên bàn phím."
    ) {
        Button(
            onClick = onPickIme,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("onboarding_pick_ime_button"),
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (imeSelected) colors.statusSuccessBg else colors.imeAccent,
                contentColor = if (imeSelected) colors.statusSuccess else colors.imeKeyActionOn
            )
        ) {
            Text(text = if (imeSelected) "Đã chọn bàn phím Kmoji" else "Chọn bàn phím Kmoji")
        }
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = testInputText,
            onValueChange = onTestInputChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_test_input"),
            label = { Text(text = "Ô thử bàn phím") },
            placeholder = { Text(text = "Chạm vào đây để mở thử bàn phím Kmoji...") }
        )
    }
}

@Composable
private fun OnboardingStepThreeCard(
    redmiAcknowledged: Boolean,
    horizontalMarginDp: Int,
    deviceDetector: XiaomiDeviceDetector,
    onRedmiAcknowledgedChange: (Boolean) -> Unit
) {
    val colors = KmojiTheme.colors
    OnboardingCardShell(
        stepNumber = 3,
        illustrationRes = R.drawable.ill_onboarding_hyperos_power,
        title = "Tối ưu HyperOS / MIUI & Cử chỉ",
        description = "Giữ bàn phím phụ hoạt động ổn định khi chạy nền và tránh chạm nhầm " +
            "cử chỉ vuốt cạnh (lề ngang hiện tại: ${horizontalMarginDp}dp)."
    ) {
        RedmiOptimizationChecklist(
            acknowledged = redmiAcknowledged,
            onAcknowledgedChange = onRedmiAcknowledgedChange,
            deviceDetector = deviceDetector
        )
        Text(
            text = "Bạn có thể tùy chỉnh lại lề ngang và chiều cao bàn phím trong mục Cài đặt.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.appTextSecondary
        )
    }
}

@Composable
private fun OnboardingCardShell(
    stepNumber: Int,
    @DrawableRes illustrationRes: Int,
    title: String,
    description: String,
    content: @Composable () -> Unit
) {
    val colors = KmojiTheme.colors
    val bandColor = when (stepNumber) {
        1 -> colors.cardSage
        2 -> colors.cardApricot
        else -> colors.cardSand
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = illustrationRes),
                contentDescription = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(bandColor)
                    .padding(12.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.appTextPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.appTextSecondary
            )
            content()
        }
    }
}

@Composable
private fun OnboardingFooterRow(
    currentStep: Int,
    onPrevious: () -> Unit,
    onNextOrFinish: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (currentStep > 1) {
            OutlinedButton(
                onClick = onPrevious,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("onboarding_previous_button"),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(text = "Bước trước")
            }
        }
        Button(
            onClick = onNextOrFinish,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("onboarding_next_button"),
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(text = if (currentStep < TOTAL_ONBOARDING_STEPS) "Tiếp tục" else "Hoàn tất")
        }
    }
}
