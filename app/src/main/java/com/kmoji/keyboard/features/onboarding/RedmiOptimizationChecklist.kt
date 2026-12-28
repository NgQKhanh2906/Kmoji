@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.features.onboarding

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ime.redmi.XiaomiDeviceDetector
import com.kmoji.keyboard.ui.theme.KmojiTheme

object RedmiSettingsLauncher {

    private const val ACTION_MIUI_AUTO_START = "miui.intent.action.OP_AUTO_START"
    private const val MIUI_SECURITY_CENTER_PKG = "com.miui.securitycenter"
    private const val MIUI_AUTO_START_ACTIVITY =
        "com.miui.permcenter.autostart.AutoStartManagementActivity"
    private const val MIUI_POWER_KEEPER_PKG = "com.miui.powerkeeper"
    private const val MIUI_BATTERY_ACTIVITY =
        "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
    private const val EXTRA_PACKAGE_NAME = "package_name"
    private const val EXTRA_PACKAGE_LABEL = "package_label"

    fun openAutostartSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent(ACTION_MIUI_AUTO_START).addCategory(Intent.CATEGORY_DEFAULT),
            Intent().setComponent(
                ComponentName(MIUI_SECURITY_CENTER_PKG, MIUI_AUTO_START_ACTIVITY)
            ),
            createAppDetailsIntent(context)
        )
        return launchFirstAvailable(context, candidates)
    }

    fun openBatteryOptimizationSettings(context: Context): Boolean {
        val appLabel = resolveAppLabel(context)
        val candidates = listOf(
            Intent()
                .setComponent(ComponentName(MIUI_POWER_KEEPER_PKG, MIUI_BATTERY_ACTIVITY))
                .putExtra(EXTRA_PACKAGE_NAME, context.packageName)
                .putExtra(EXTRA_PACKAGE_LABEL, appLabel),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            createAppDetailsIntent(context)
        )
        return launchFirstAvailable(context, candidates)
    }

    fun openAppDetailsSettings(context: Context): Boolean {
        return launchSafely(context, createAppDetailsIntent(context))
    }

    internal fun createAppDetailsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
    }

    internal fun launchFirstAvailable(
        context: Context,
        candidates: List<Intent>,
        launcher: (Context, Intent) -> Boolean = ::launchSafely
    ): Boolean {
        return candidates.any { intent -> launcher(context, intent) }
    }

    internal fun launchSafely(context: Context, intent: Intent): Boolean {
        val prepared = Intent(intent).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return try {
            context.startActivity(prepared)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun resolveAppLabel(context: Context): String {
        val appInfo = context.applicationInfo
        return context.packageManager
            ?.getApplicationLabel(appInfo)
            ?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: context.packageName
    }
}

data class RedmiChecklistActions(
    val onOpenAutostart: (Context) -> Boolean = RedmiSettingsLauncher::openAutostartSettings,
    val onOpenBatterySettings: (Context) -> Boolean =
        RedmiSettingsLauncher::openBatteryOptimizationSettings
)

@Composable
fun RedmiOptimizationChecklist(
    acknowledged: Boolean,
    onAcknowledgedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    deviceDetector: XiaomiDeviceDetector = remember { XiaomiDeviceDetector() },
    actions: RedmiChecklistActions = RedmiChecklistActions()
) {
    val context = LocalContext.current
    val colors = KmojiTheme.colors
    val isXiaomi = remember(deviceDetector) { deviceDetector.isXiaomiFamily() }
    val osLabel = remember(deviceDetector) { deviceDetector.osVersionLabel() }

    var expanded by rememberSaveable(isXiaomi) { mutableStateOf(isXiaomi) }
    var autostartDone by rememberSaveable { mutableStateOf(acknowledged) }
    var batteryDone by rememberSaveable { mutableStateOf(acknowledged) }
    var launchFallbackMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(acknowledged) {
        if (acknowledged) {
            autostartDone = true
            batteryDone = true
        }
    }

    val syncAcknowledged: (Boolean, Boolean) -> Unit = { nextAutostart, nextBattery ->
        autostartDone = nextAutostart
        batteryDone = nextBattery
        val allDone = nextAutostart && nextBattery
        if (allDone != acknowledged) {
            onAcknowledgedChange(allDone)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth().testTag("redmi_optimization_checklist"),
        shape = RoundedCornerShape(14.dp),
        color = colors.appSurfaceVariant,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RedmiChecklistHeader(
                osLabel = osLabel,
                isXiaomi = isXiaomi,
                acknowledged = acknowledged,
                expanded = expanded,
                onToggleExpand = { expanded = !expanded }
            )
            if (expanded) {
                RedmiChecklistExpandedBody(
                    autostartDone = autostartDone,
                    batteryDone = batteryDone,
                    fallbackMessage = launchFallbackMessage,
                    onOpenAutostart = {
                        launchFallbackMessage =
                            if (actions.onOpenAutostart(context)) null else FALLBACK_SETTINGS_HINT
                    },
                    onToggleAutostart = { syncAcknowledged(!autostartDone, batteryDone) },
                    onOpenBattery = {
                        launchFallbackMessage =
                            if (actions.onOpenBatterySettings(context)) null else FALLBACK_SETTINGS_HINT
                    },
                    onToggleBattery = { syncAcknowledged(autostartDone, !batteryDone) }
                )
            }
        }
    }
}

@Composable
private fun RedmiChecklistHeader(
    osLabel: String,
    isXiaomi: Boolean,
    acknowledged: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val colors = KmojiTheme.colors
    val subtitle = when {
        acknowledged -> "Đã xác nhận cấu hình chạy nền ổn định ($osLabel)."
        isXiaomi -> "Phát hiện thiết bị $osLabel. Khuyến nghị hoàn tất 2 bước dưới đây."
        else -> "Thiết bị $osLabel. Bạn vẫn có thể mở rộng để xem hướng dẫn tối ưu pin."
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = "Checklist HyperOS / MIUI",
                style = MaterialTheme.typography.titleMedium,
                color = colors.appTextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (acknowledged) colors.statusSuccess else colors.appTextSecondary
            )
        }
        TextButton(
            onClick = onToggleExpand,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("redmi_checklist_toggle")
        ) {
            Text(text = if (expanded) "Thu gọn" else "Mở rộng")
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun RedmiChecklistExpandedBody(
    autostartDone: Boolean,
    batteryDone: Boolean,
    fallbackMessage: String?,
    onOpenAutostart: () -> Unit,
    onToggleAutostart: () -> Unit,
    onOpenBattery: () -> Unit,
    onToggleBattery: () -> Unit
) {
    val colors = KmojiTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RedmiChecklistItemCard(
            title = "1. Tự khởi chạy (Autostart)",
            subtitle = "Cài đặt > Ứng dụng > Kmoji > Tự khởi chạy: Bật",
            actionLabel = "Mở Autostart",
            completed = autostartDone,
            actionTag = "redmi_open_autostart_button",
            toggleTag = "redmi_toggle_autostart_button",
            onOpenSettings = onOpenAutostart,
            onToggleCompleted = onToggleAutostart
        )
        RedmiChecklistItemCard(
            title = "2. Tiết kiệm pin: Không hạn chế",
            subtitle = "Thông tin ứng dụng > Tiết kiệm pin > Không hạn chế (No restrictions)",
            actionLabel = "Mở cài đặt Pin",
            completed = batteryDone,
            actionTag = "redmi_open_battery_button",
            toggleTag = "redmi_toggle_battery_button",
            onOpenSettings = onOpenBattery,
            onToggleCompleted = onToggleBattery
        )
        if (fallbackMessage != null) {
            Text(
                text = fallbackMessage,
                style = MaterialTheme.typography.bodySmall,
                color = colors.statusWarning,
                modifier = Modifier.testTag("redmi_launch_fallback_notice")
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun RedmiChecklistItemCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    completed: Boolean,
    actionTag: String,
    toggleTag: String,
    onOpenSettings: () -> Unit,
    onToggleCompleted: () -> Unit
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
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(
                        id = if (completed) {
                            R.drawable.ic_kmoji_check_circle
                        } else {
                            R.drawable.ic_kmoji_battery
                        }
                    ),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.appTextPrimary
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.appTextSecondary
            )
            RedmiChecklistItemActionsRow(
                actionLabel = actionLabel,
                completed = completed,
                accentColor = accentColor,
                actionTag = actionTag,
                toggleTag = toggleTag,
                onOpenSettings = onOpenSettings,
                onToggleCompleted = onToggleCompleted
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun RedmiChecklistItemActionsRow(
    actionLabel: String,
    completed: Boolean,
    accentColor: Color,
    actionTag: String,
    toggleTag: String,
    onOpenSettings: () -> Unit,
    onToggleCompleted: () -> Unit
) {
    val colors = KmojiTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onOpenSettings,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag(actionTag),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.imeAccent,
                contentColor = colors.imeKeyActionOn
            )
        ) {
            Text(text = actionLabel)
        }
        OutlinedButton(
            onClick = onToggleCompleted,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag(toggleTag),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, accentColor)
        ) {
            Text(
                text = if (completed) "Đã hoàn tất" else "Đánh dấu xong",
                color = accentColor
            )
        }
    }
}

private const val FALLBACK_SETTINGS_HINT =
    "Không thể mở trực tiếp trên thiết bị này. " +
        "Hãy vào Cài đặt > Ứng dụng > Kmoji để thiết lập thủ công."
