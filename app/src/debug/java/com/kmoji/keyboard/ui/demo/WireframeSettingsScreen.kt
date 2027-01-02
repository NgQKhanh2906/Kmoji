package com.kmoji.keyboard.ui.demo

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.ui.theme.KmojiTheme
import kotlin.math.roundToInt

@Composable
internal fun WireframeSettingsScreen(
    state: DemoSettingsState,
    callbacks: SettingsScreenCallbacks,
    modifier: Modifier = Modifier
) {
    var showLicenseDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(KmojiTheme.colors.appBackground)
            .testTag("settings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SettingsThemeCard(
                selectedTheme = state.themeMode,
                onSelectTheme = callbacks.onSelectThemeMode
            )
        }
        item {
            SettingsImeGeometryCard(
                drawerHeightDp = state.imeDrawerHeightDp,
                marginDp = state.hyperOsMarginDp,
                onHeightChange = callbacks.onImeHeightChange,
                onMarginChange = callbacks.onMarginChange
            )
        }
        item {
            SettingsBehaviorCard(
                autoReturn = state.autoReturnToGboard,
                clipboardEnabled = state.clipboardManagerEnabled,
                onAutoReturnChange = callbacks.onAutoReturnChange,
                onClipboardChange = callbacks.onClipboardToggle
            )
        }
        item {
            SettingsMaintenanceCard(
                cacheSizeLabel = state.cacheSizeLabel,
                cacheClearedNotice = state.cacheClearedNotice,
                onClearCache = callbacks.onClearCache,
                onOpenOnboarding = callbacks.onOpenOnboarding
            )
        }
        item {
            SettingsLicenseCard(onOpenLicenses = { showLicenseDialog = true })
        }
    }

    if (showLicenseDialog) {
        OpenLicenseDialog(onDismiss = { showLicenseDialog = false })
    }
}

@Composable
private fun SettingsThemeCard(
    selectedTheme: String,
    onSelectTheme: (String) -> Unit
) {
    val options = listOf("Hệ thống", "Sáng", "Tối AMOLED")
    SettingsSectionCard(title = "Giao diện") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                FilterChip(
                    selected = selectedTheme == option,
                    onClick = { onSelectTheme(option) },
                    label = { Text(text = option) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsImeGeometryCard(
    drawerHeightDp: Int,
    marginDp: Int,
    onHeightChange: (Int) -> Unit,
    onMarginChange: (Int) -> Unit
) {
    val colors = KmojiTheme.colors
    SettingsSectionCard(title = "Kích thước và lề bàn phím") {
        Text(
            text = "Chiều cao ngăn IME: ${drawerHeightDp}dp " +
                "($MIN_IME_DRAWER_HEIGHT_DP-${MAX_IME_DRAWER_HEIGHT_DP}dp)",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.appTextPrimary
        )
        Slider(
            value = drawerHeightDp.toFloat(),
            onValueChange = { value ->
                onHeightChange(value.roundToInt().coerceIn(MIN_IME_DRAWER_HEIGHT_DP, MAX_IME_DRAWER_HEIGHT_DP))
            },
            valueRange = MIN_IME_DRAWER_HEIGHT_DP.toFloat()..MAX_IME_DRAWER_HEIGHT_DP.toFloat(),
            steps = 7
        )
        Text(
            text = "Lề ngang HyperOS: ${marginDp}dp (${MIN_HYPEROS_MARGIN_DP}-${MAX_HYPEROS_MARGIN_DP}dp)",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.appTextPrimary
        )
        Slider(
            value = marginDp.toFloat(),
            onValueChange = { value ->
                onMarginChange(value.roundToInt().coerceIn(MIN_HYPEROS_MARGIN_DP, MAX_HYPEROS_MARGIN_DP))
            },
            valueRange = MIN_HYPEROS_MARGIN_DP.toFloat()..MAX_HYPEROS_MARGIN_DP.toFloat(),
            steps = 11
        )
    }
}

@Composable
private fun SettingsBehaviorCard(
    autoReturn: Boolean,
    clipboardEnabled: Boolean,
    onAutoReturnChange: (Boolean) -> Unit,
    onClipboardChange: (Boolean) -> Unit
) {
    SettingsSectionCard(title = "Tiện ích bàn phím") {
        SettingsSwitchRow(
            title = "Tự quay lại Gboard",
            subtitle = "Tự chuyển về bàn phím chữ ngay sau khi gửi sticker",
            checked = autoReturn,
            onCheckedChange = onAutoReturnChange
        )
        SettingsSwitchRow(
            title = "Clipboard Manager",
            subtitle = "Lưu lịch sử sao chép và bỏ qua mật khẩu/OTP nhạy cảm",
            checked = clipboardEnabled,
            onCheckedChange = onClipboardChange
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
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
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = colors.appTextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.appTextSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsMaintenanceCard(
    cacheSizeLabel: String,
    cacheClearedNotice: Boolean,
    onClearCache: () -> Unit,
    onOpenOnboarding: () -> Unit
) {
    val colors = KmojiTheme.colors
    SettingsSectionCard(title = "Bộ nhớ đệm và hướng dẫn") {
        Text(
            text = "Dung lượng cache GIF/PNG tạm: $cacheSizeLabel",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.appTextPrimary
        )
        if (cacheClearedNotice) {
            Text(
                text = "Đã xóa sạch bộ nhớ đệm GIF/PNG tạm.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.statusSuccess
            )
        }
        OutlinedButton(
            onClick = onClearCache,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(text = "Xóa cache GIF/PNG")
        }
        OutlinedButton(
            onClick = onOpenOnboarding,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_open_onboarding")
        ) {
            Text(text = "Xem lại Onboarding & Redmi Checklist")
        }
    }
}

@Composable
private fun SettingsLicenseCard(onOpenLicenses: () -> Unit) {
    val colors = KmojiTheme.colors
    SettingsSectionCard(title = "Thông tin giấy phép mở") {
        Text(
            text = "Mã nguồn Kmoji dùng giấy phép MIT; sticker mở tuân thủ MIT, Apache 2.0 và CC0.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.appTextSecondary
        )
        OutlinedButton(
            onClick = onOpenLicenses,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(text = "Xem chi tiết giấy phép mở")
        }
    }
}

@Composable
private fun OpenLicenseDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Thông tin giấy phép mở") },
        text = {
            Text(
                text = "Kmoji: MIT License\n" +
                    "Microsoft Fluent Emoji: MIT License\n" +
                    "OpenMoji / Noto Assets: CC-BY-SA / Apache 2.0\n" +
                    "Kmoji Original Packs: CC0 1.0 Universal"
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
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
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.appTextPrimary)
            content()
        }
    }
}
