package com.kmoji.keyboard.ui.demo

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.theme.KmojiTheme

private const val TOTAL_ONBOARDING_STEPS = 3

@Composable
fun WireframeOnboardingScreen(
    initialStep: Int = 1,
    onFinish: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var state by remember(initialStep) {
        mutableStateOf(DemoOnboardingState(currentStep = initialStep.coerceIn(1, TOTAL_ONBOARDING_STEPS)))
    }
    val listState = rememberLazyListState()
    LaunchedEffect(state.currentStep) {
        listState.scrollToItem(0)
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(KmojiTheme.colors.appBackground)
            .testTag("onboarding_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OnboardingProgressHeader(currentStep = state.currentStep)
        }
        item {
            when (state.currentStep) {
                1 -> OnboardingStepOneCard(
                    imeEnabled = state.imeEnabled,
                    onEnableIme = { state = state.copy(imeEnabled = true) }
                )
                2 -> OnboardingStepTwoCard(
                    defaultPicked = state.defaultImePicked,
                    testInputText = state.testInputText,
                    onPickDefault = { state = state.copy(defaultImePicked = true) },
                    onTestInputChange = { state = state.copy(testInputText = it) }
                )
                else -> OnboardingStepThreeRedmiCard(
                    state = state,
                    onStateChange = { state = it }
                )
            }
        }
        item {
            OnboardingFooterRow(
                currentStep = state.currentStep,
                onPrevious = {
                    state = state.copy(currentStep = (state.currentStep - 1).coerceAtLeast(1))
                },
                onNextOrFinish = {
                    if (state.currentStep < TOTAL_ONBOARDING_STEPS) {
                        state = state.copy(currentStep = state.currentStep + 1)
                    } else {
                        onFinish()
                    }
                }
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
                val activeColor = if (step <= currentStep) colors.imeAccent else colors.appOutline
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
        illustrationRes = R.drawable.ill_onboarding_enable_ime,
        title = "Bật bàn phím Kmoji",
        description = "Mở Cài đặt bàn phím và bật Kmoji để dùng Sticker, Kaomoji và Clipboard."
    ) {
        Button(
            onClick = onEnableIme,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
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
    defaultPicked: Boolean,
    testInputText: String,
    onPickDefault: () -> Unit,
    onTestInputChange: (String) -> Unit
) {
    val colors = KmojiTheme.colors
    OnboardingCardShell(
        illustrationRes = R.drawable.ill_onboarding_pick_default,
        title = "Chọn Kmoji làm mặc định",
        description = "Chọn Kmoji trong hộp thoại chuyển bàn phím rồi gõ thử tiếng Việt bên dưới."
    ) {
        Button(
            onClick = onPickDefault,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (defaultPicked) colors.statusSuccessBg else colors.imeAccent,
                contentColor = if (defaultPicked) colors.statusSuccess else colors.imeKeyActionOn
            )
        ) {
            Text(
                text = if (defaultPicked) "Đã chọn mặc định" else "Chọn bàn phím mặc định"
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = testInputText,
            onValueChange = onTestInputChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_test_input"),
            label = { Text(text = "Ô gõ thử bàn phím") },
            placeholder = { Text(text = "Gõ thử Telex hoặc dán sticker tại đây...") }
        )
    }
}

@Composable
private fun OnboardingStepThreeRedmiCard(
    state: DemoOnboardingState,
    onStateChange: (DemoOnboardingState) -> Unit
) {
    OnboardingCardShell(
        illustrationRes = R.drawable.ill_onboarding_hyperos_power,
        title = "Checklist tối ưu Redmi / HyperOS",
        description = "Hoàn tất 3 mục sau để HyperOS không tự tắt bàn phím Kmoji khi chạy nền."
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RedmiChecklistItemCard(
                title = "Tự khởi chạy (Autostart)",
                subtitle = "Cài đặt > Ứng dụng > Kmoji > Tự khởi chạy: Bật",
                completed = state.autostartCompleted,
                onToggle = {
                    onStateChange(state.copy(autostartCompleted = !state.autostartCompleted))
                }
            )
            RedmiChecklistItemCard(
                title = "Tiết kiệm pin: Không hạn chế",
                subtitle = "Thông tin ứng dụng > Tiết kiệm pin > Không hạn chế",
                completed = state.batteryUnrestricted,
                onToggle = {
                    onStateChange(state.copy(batteryUnrestricted = !state.batteryUnrestricted))
                }
            )
            RedmiChecklistItemCard(
                title = "Lề ngang chống cử chỉ Back",
                subtitle = "Bật lề ngang 3dp - 12dp tránh chạm nhầm vuốt cạnh HyperOS",
                completed = state.edgeMarginChecked,
                onToggle = {
                    onStateChange(state.copy(edgeMarginChecked = !state.edgeMarginChecked))
                }
            )
        }
    }
}

@Composable
private fun RedmiChecklistItemCard(
    title: String,
    subtitle: String,
    completed: Boolean,
    onToggle: () -> Unit
) {
    val colors = KmojiTheme.colors
    val containerColor = if (completed) colors.statusSuccessBg else colors.statusWarningBg
    val accentColor = if (completed) colors.statusSuccess else colors.statusWarning

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(
                        id = if (completed) R.drawable.ic_kmoji_check_circle else R.drawable.ic_kmoji_battery
                    ),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.appTextPrimary)
            }
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.appTextSecondary)
            OutlinedButton(
                onClick = onToggle,
                modifier = Modifier.heightIn(min = 48.dp),
                border = BorderStroke(1.dp, accentColor)
            ) {
                Text(
                    text = if (completed) "Đã hoàn tất" else "Đánh dấu hoàn tất",
                    color = accentColor
                )
            }
        }
    }
}

@Composable
private fun OnboardingCardShell(
    @DrawableRes illustrationRes: Int,
    title: String,
    description: String,
    content: @Composable () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(
                painter = painterResource(id = illustrationRes),
                contentDescription = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.appSurfaceVariant)
                    .padding(12.dp)
            )
            Text(text = title, style = MaterialTheme.typography.titleLarge, color = colors.appTextPrimary)
            Text(text = description, style = MaterialTheme.typography.bodyMedium, color = colors.appTextSecondary)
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
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (currentStep > 1) {
            OutlinedButton(
                onClick = onPrevious,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp)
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
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(text = if (currentStep < TOTAL_ONBOARDING_STEPS) "Tiếp tục" else "Hoàn tất")
        }
    }
}
