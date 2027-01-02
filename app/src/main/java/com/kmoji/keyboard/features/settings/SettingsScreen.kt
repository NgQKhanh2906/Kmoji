@file:Suppress("MatchingDeclarationName", "TooManyFunctions")

package com.kmoji.keyboard.features.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kmoji.keyboard.BuildConfig
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.ui.theme.KmojiTheme
import java.util.Locale
import kotlin.math.roundToInt

data class SettingsCallbacks(
    val onSelectThemeMode: (String) -> Unit,
    val onDrawerHeightChange: (Int) -> Unit,
    val onHorizontalMarginChange: (Int) -> Unit,
    val onAutoReturnChange: (Boolean) -> Unit,
    val onClipboardMonitorChange: (Boolean) -> Unit,
    val onClearCache: () -> Unit,
    val onOpenQuickPhraseEditor: () -> Unit,
    val onOpenOnboarding: () -> Unit
)

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenOnboarding: () -> Unit,
    onOpenQuickPhraseEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshCacheSize()
    }

    SettingsScreenContent(
        uiState = uiState,
        callbacks = SettingsCallbacks(
            onSelectThemeMode = viewModel::setThemeMode,
            onDrawerHeightChange = viewModel::setDrawerHeightDp,
            onHorizontalMarginChange = viewModel::setHorizontalMarginDp,
            onAutoReturnChange = viewModel::setAutoReturnPreviousIme,
            onClipboardMonitorChange = viewModel::setClipboardMonitorEnabled,
            onClearCache = viewModel::clearMediaCaches,
            onOpenQuickPhraseEditor = onOpenQuickPhraseEditor,
            onOpenOnboarding = onOpenOnboarding
        ),
        modifier = modifier
    )
}

@Composable
fun SettingsScreenContent(
    uiState: SettingsUiState,
    callbacks: SettingsCallbacks,
    modifier: Modifier = Modifier
) {
    var showLicenseDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KmojiTheme.colors.appBackground)
    ) {
        SettingsTopBar()
        SettingsSectionsList(
            uiState = uiState,
            callbacks = callbacks,
            onOpenLicenses = { showLicenseDialog = true }
        )
    }

    if (showLicenseDialog) {
        OpenSourceLicensesDialog(onDismiss = { showLicenseDialog = false })
    }
}

@Composable
private fun SettingsSectionsList(
    uiState: SettingsUiState,
    callbacks: SettingsCallbacks,
    onOpenLicenses: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "profile_hero") {
            SettingsProfileHeroCard(cacheBytes = uiState.totalCacheBytes)
        }
        item(key = "theme") {
            SettingsThemeCard(
                selectedThemeMode = uiState.themeMode,
                onSelectThemeMode = callbacks.onSelectThemeMode
            )
        }
        item(key = "geometry") {
            SettingsImeGeometryCard(
                drawerHeightDp = uiState.imeDrawerHeightDp,
                horizontalMarginDp = uiState.horizontalMarginDp,
                onDrawerHeightChange = callbacks.onDrawerHeightChange,
                onHorizontalMarginChange = callbacks.onHorizontalMarginChange
            )
        }
        item(key = "behavior") {
            SettingsBehaviorCard(
                autoReturnPreviousIme = uiState.autoReturnPreviousIme,
                enableClipboardMonitor = uiState.enableClipboardMonitor,
                quickPhraseCount = uiState.quickPhrases.size,
                onAutoReturnChange = callbacks.onAutoReturnChange,
                onClipboardMonitorChange = callbacks.onClipboardMonitorChange,
                onOpenQuickPhraseEditor = callbacks.onOpenQuickPhraseEditor
            )
        }
        item(key = "maintenance") {
            SettingsMaintenanceCard(
                uiState = uiState,
                onClearCache = callbacks.onClearCache,
                onOpenOnboarding = callbacks.onOpenOnboarding
            )
        }
        item(key = "licenses") {
            SettingsLicenseCard(onOpenLicenses = onOpenLicenses)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsTopBar() {
    val colors = KmojiTheme.colors
    TopAppBar(
        title = {
            Text(
                text = "Cài đặt",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag("settings_top_bar_title")
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.cardSage,
            titleContentColor = colors.appTextPrimary
        )
    )
}

@Composable
private fun SettingsProfileHeroCard(cacheBytes: Long) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.cardSage,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(16.dp),
                color = colors.appBackground
            ) {
                Text(
                    text = "K",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.appTextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Kmoji v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.appTextPrimary
                )
                Text(
                    text = "Cache tạm: ${formatCacheSize(cacheBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.appTextSecondary
                )
            }
        }
    }
}

@Composable
private fun SettingsThemeCard(
    selectedThemeMode: String,
    onSelectThemeMode: (String) -> Unit
) {
    SettingsSectionCard(title = "Giao diện") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeModeOption.entries.forEach { option ->
                val isSelected = selectedThemeMode.equals(option.storageValue, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectThemeMode(option.storageValue) },
                    label = { Text(text = option.label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_theme_${option.storageValue.lowercase(Locale.ROOT)}")
                )
            }
        }
    }
}

@Composable
private fun SettingsImeGeometryCard(
    drawerHeightDp: Int,
    horizontalMarginDp: Int,
    onDrawerHeightChange: (Int) -> Unit,
    onHorizontalMarginChange: (Int) -> Unit
) {
    val colors = KmojiTheme.colors
    val minHeight = KmojiPreferences.MIN_DRAWER_HEIGHT_DP
    val maxHeight = KmojiPreferences.MAX_DRAWER_HEIGHT_DP
    val minMargin = KmojiPreferences.MIN_HORIZONTAL_MARGIN_DP
    val maxMargin = KmojiPreferences.MAX_HORIZONTAL_MARGIN_DP

    SettingsSectionCard(title = "Kích thước và lề bàn phím") {
        Text(
            text = "Chiều cao ngăn IME: ${drawerHeightDp}dp ($minHeight-${maxHeight}dp)",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.appTextPrimary,
            modifier = Modifier.testTag("settings_height_label")
        )
        Slider(
            value = drawerHeightDp.toFloat(),
            onValueChange = { value ->
                onDrawerHeightChange(value.roundToInt().coerceIn(minHeight, maxHeight))
            },
            valueRange = minHeight.toFloat()..maxHeight.toFloat(),
            steps = 7,
            modifier = Modifier.testTag("settings_height_slider")
        )
        Text(
            text = "Lề ngang chống cử chỉ HyperOS: ${horizontalMarginDp}dp " +
                "($minMargin-${maxMargin}dp)",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.appTextPrimary,
            modifier = Modifier.testTag("settings_margin_label")
        )
        Slider(
            value = horizontalMarginDp.toFloat(),
            onValueChange = { value ->
                onHorizontalMarginChange(value.roundToInt().coerceIn(minMargin, maxMargin))
            },
            valueRange = minMargin.toFloat()..maxMargin.toFloat(),
            steps = 11,
            modifier = Modifier.testTag("settings_margin_slider")
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SettingsBehaviorCard(
    autoReturnPreviousIme: Boolean,
    enableClipboardMonitor: Boolean,
    quickPhraseCount: Int,
    onAutoReturnChange: (Boolean) -> Unit,
    onClipboardMonitorChange: (Boolean) -> Unit,
    onOpenQuickPhraseEditor: () -> Unit
) {
    SettingsSectionCard(title = "Hành vi và tiện ích") {
        SettingsSwitchRow(
            title = "Tự quay lại bàn phím trước",
            subtitle = "Tự chuyển về Gboard ngay sau khi gửi sticker",
            checked = autoReturnPreviousIme,
            switchTag = "settings_auto_return_switch",
            onCheckedChange = onAutoReturnChange
        )
        SettingsSwitchRow(
            title = "Lưu lịch sử Clipboard",
            subtitle = "Ghi nhớ nội dung sao chép, tự bỏ qua mật khẩu và OTP nhạy cảm",
            checked = enableClipboardMonitor,
            switchTag = "settings_clipboard_switch",
            onCheckedChange = onClipboardMonitorChange
        )
        OutlinedButton(
            onClick = onOpenQuickPhraseEditor,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_open_quick_phrases"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(text = "Quản lý mẫu câu nhanh ($quickPhraseCount)")
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    switchTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = KmojiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.appTextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.appTextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTag)
        )
    }
}

private const val SETTINGS_NOTICE_ANIM_MS = 180

@Composable
private fun SettingsMaintenanceCard(
    uiState: SettingsUiState,
    onClearCache: () -> Unit,
    onOpenOnboarding: () -> Unit
) {
    val colors = KmojiTheme.colors
    SettingsSectionCard(title = "Bộ nhớ đệm và thiết lập thiết bị") {
        Text(
            text = "Dung lượng cache tạm (GIF + PNG): ${formatCacheSize(uiState.totalCacheBytes)}",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.appTextPrimary,
            modifier = Modifier.testTag("settings_cache_size")
        )
        Text(
            text = "GIF: ${formatCacheSize(uiState.gifCacheBytes)} | " +
                "PNG: ${formatCacheSize(uiState.pngCacheBytes)}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.appTextSecondary
        )
        AnimatedVisibility(
            visible = uiState.cacheClearedNotice,
            enter = fadeIn(tween(SETTINGS_NOTICE_ANIM_MS)) +
                expandVertically(tween(SETTINGS_NOTICE_ANIM_MS)),
            exit = fadeOut(tween(SETTINGS_NOTICE_ANIM_MS)) +
                shrinkVertically(tween(SETTINGS_NOTICE_ANIM_MS))
        ) {
            Text(
                text = "Đã xóa sạch bộ nhớ đệm GIF và PNG.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.statusSuccess,
                modifier = Modifier.testTag("settings_cache_cleared_notice")
            )
        }
        OutlinedButton(
            onClick = onClearCache,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .testTag("settings_clear_cache_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(text = "Xóa cache GIF/PNG")
        }
        Text(
            text = resolveOnboardingStatusLabel(uiState),
            style = MaterialTheme.typography.bodySmall,
            color = colors.appTextSecondary
        )
        OutlinedButton(
            onClick = onOpenOnboarding,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .testTag("settings_open_onboarding"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(text = "Mở Onboarding & Redmi Checklist")
        }
    }
}

private fun resolveOnboardingStatusLabel(uiState: SettingsUiState): String {
    return when {
        uiState.onboardingCompleted && uiState.redmiChecklistAcknowledged ->
            "Đã hoàn tất Onboarding và Redmi Checklist."
        uiState.onboardingCompleted ->
            "Đã hoàn tất thiết lập bàn phím. Có thể xem lại Redmi Checklist."
        else ->
            "Chưa hoàn tất hướng dẫn bật bàn phím và tối ưu thiết bị."
    }
}

@Composable
private fun SettingsLicenseCard(onOpenLicenses: () -> Unit) {
    val colors = KmojiTheme.colors
    SettingsSectionCard(title = "Thông tin và giấy phép mã nguồn mở") {
        Text(
            text = "Kmoji v${BuildConfig.VERSION_NAME} — Phát hành theo giấy phép MIT.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.appTextPrimary
        )
        Text(
            text = "Chỉ sử dụng thư viện, font chữ và bộ sticker mã nguồn mở hợp lệ.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.appTextSecondary
        )
        OutlinedButton(
            onClick = onOpenLicenses,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_open_licenses"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(text = "Xem giấy phép mã nguồn mở")
        }
    }
}

@Composable
private fun OpenSourceLicensesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Giấy phép mã nguồn mở") },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .testTag("licenses_dialog_content"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = KMOJI_MIT_NOTICE,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = THIRD_PARTY_NOTICES_TEXT,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("licenses_dialog_close")
            ) {
                Text(text = "Đóng")
            }
        }
    )
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary
            )
            content()
        }
    }
}

private val KMOJI_MIT_NOTICE = """
    Kmoji (com.kmoji.keyboard) — MIT License
    Copyright (c) 2026 Kmoji Project

    Permission is hereby granted, free of charge, to any person obtaining a copy of this
    software and associated documentation files (the "Software"), to deal in the Software
    without restriction, including without limitation the rights to use, copy, modify,
    merge, publish, distribute, sublicense, and/or sell copies of the Software, subject
    to the MIT License notice.
""".trimIndent()

private val THIRD_PARTY_NOTICES_TEXT = """
    Third-Party Notices:
    - Google Material Symbols Rounded — Apache License 2.0
    - Microsoft Fluent Emoji 3D — MIT License
    - Google Noto Emoji — Apache License 2.0
    - OpenMoji — CC-BY-SA 4.0
    - Kmoji Original Packs — CC0 1.0 Universal
    - Studio Fonts (Be Vietnam Pro, Baloo 2, Bangers, JetBrains Mono) — SIL OFL 1.1
    - AndroidX, Jetpack Compose, Room, Coil 3, OkHttp, Kotlinx Serialization,
      WorkManager — Apache License 2.0
""".trimIndent()
