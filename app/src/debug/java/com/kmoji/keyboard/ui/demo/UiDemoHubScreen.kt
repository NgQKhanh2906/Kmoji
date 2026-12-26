package com.kmoji.keyboard.ui.demo

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.theme.KmojiTheme

enum class DemoHubDestination {
    HUB,
    COMPANION,
    STUDIO,
    IME_PREVIEW,
    ONBOARDING
}

@Immutable
internal data class DemoHubFlowSpec(
    @DrawableRes val iconRes: Int,
    val testTag: String,
    val title: String,
    val subtitle: String,
    val destination: DemoHubDestination
)

@Composable
fun UiDemoHubApp(
    initialDestination: DemoHubDestination = DemoHubDestination.HUB,
    initialDarkTheme: Boolean = false
) {
    var destination by rememberSaveable(initialDestination) { mutableStateOf(initialDestination) }
    var darkTheme by rememberSaveable(initialDarkTheme) { mutableStateOf(initialDarkTheme) }

    val toggleTheme = { darkTheme = !darkTheme }
    val returnToHub = { destination = DemoHubDestination.HUB }
    val openStudio = { destination = DemoHubDestination.STUDIO }

    BackHandler(enabled = destination != DemoHubDestination.HUB) {
        destination = DemoHubDestination.HUB
    }

    KmojiTheme(darkTheme = darkTheme) {
        when (destination) {
            DemoHubDestination.HUB -> DemoHubHomeScreen(
                darkTheme = darkTheme,
                onToggleTheme = toggleTheme,
                onSelectDestination = { destination = it }
            )
            DemoHubDestination.COMPANION -> WireframeCompanionApp(
                initialRoute = CompanionRoute.CATALOG,
                darkTheme = darkTheme,
                onToggleTheme = toggleTheme,
                onOpenStudio = openStudio,
                onBackToHub = returnToHub
            )
            DemoHubDestination.STUDIO -> WireframeStudioScreen(
                darkTheme = darkTheme,
                onToggleTheme = toggleTheme,
                onBackToHub = returnToHub
            )
            DemoHubDestination.IME_PREVIEW -> WireframeImePreviewScreen(
                darkTheme = darkTheme,
                onToggleTheme = toggleTheme,
                onOpenStudio = openStudio,
                onBackToHub = returnToHub
            )
            DemoHubDestination.ONBOARDING -> WireframeCompanionApp(
                initialRoute = CompanionRoute.ONBOARDING,
                darkTheme = darkTheme,
                onToggleTheme = toggleTheme,
                onOpenStudio = openStudio,
                onBackToHub = returnToHub
            )
        }
    }
}

@Composable
private fun DemoHubHomeScreen(
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSelectDestination: (DemoHubDestination) -> Unit
) {
    val flowSpecs = demoHubFlowSpecs()

    Scaffold(
        containerColor = KmojiTheme.colors.appBackground
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("demo_hub_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DemoHubHeaderCard(
                    darkTheme = darkTheme,
                    onToggleTheme = onToggleTheme
                )
            }
            items(flowSpecs, key = { it.testTag }) { spec ->
                DemoHubFlowCard(
                    spec = spec,
                    onClick = { onSelectDestination(spec.destination) }
                )
            }
            item {
                DemoHubFooterCard()
            }
        }
    }
}

@Composable
private fun DemoHubHeaderCard(
    darkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Kmoji Interactive UI Demo",
                style = MaterialTheme.typography.titleLarge,
                color = colors.appTextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Phase 4 - Cổng duyệt UI/UX trên thiết bị thật",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.appTextSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))
            DemoHubThemeToggleRow(
                darkTheme = darkTheme,
                onToggleTheme = onToggleTheme
            )
        }
    }
}

@Composable
private fun DemoHubThemeToggleRow(
    darkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val colors = KmojiTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Chế độ hiển thị",
            style = MaterialTheme.typography.bodySmall,
            color = colors.appTextSecondary
        )
        OutlinedButton(
            onClick = onToggleTheme,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("demo_hub_theme_toggle"),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.imeAccent),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = colors.imeAccentContainer,
                contentColor = colors.imeAccent
            )
        ) {
            Text(
                text = if (darkTheme) "Tối AMOLED" else "Sáng",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun DemoHubFlowCard(
    spec: DemoHubFlowSpec,
    onClick: () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .testTag(spec.testTag),
        shape = RoundedCornerShape(16.dp),
        color = colors.appSurface,
        border = BorderStroke(1.dp, colors.appOutline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DemoHubFlowIconBadge(iconRes = spec.iconRes)
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.appTextPrimary
                )
                Text(
                    text = spec.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.appTextSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Mở",
                style = MaterialTheme.typography.labelLarge,
                color = colors.imeAccent
            )
        }
    }
}

@Composable
private fun DemoHubFlowIconBadge(@DrawableRes iconRes: Int) {
    val colors = KmojiTheme.colors
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.imeAccentContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = colors.imeAccent,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun DemoHubFooterCard() {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.appSurfaceVariant
    ) {
        Text(
            text = "Bản Demo Debug dùng dữ liệu giả tĩnh, tự loại bỏ hoàn toàn khi đóng gói Release.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.appTextSecondary,
            modifier = Modifier.padding(12.dp)
        )
    }
}

private fun demoHubFlowSpecs(): List<DemoHubFlowSpec> = listOf(
    DemoHubFlowSpec(
        iconRes = R.drawable.ic_kmoji_sticker,
        testTag = "hub_card_companion",
        title = "Companion App",
        subtitle = "Kho Sticker, Chi tiết, Bộ của tôi, Cài đặt",
        destination = DemoHubDestination.COMPANION
    ),
    DemoHubFlowSpec(
        iconRes = R.drawable.ic_kmoji_border,
        testTag = "hub_card_studio",
        title = "Sticker Studio (5 bước)",
        subtitle = "Chọn ảnh, Tách nền, Cọ & Kính lúp, Viền 8 màu & 4 Font, Lưu",
        destination = DemoHubDestination.STUDIO
    ),
    DemoHubFlowSpec(
        iconRes = R.drawable.ic_kmoji_abc,
        testTag = "hub_card_ime",
        title = "Mô phỏng Bàn phím Phụ",
        subtitle = "Ngăn 300dp, Quay lại Gboard, Lề HyperOS, FallbackBanner",
        destination = DemoHubDestination.IME_PREVIEW
    ),
    DemoHubFlowSpec(
        iconRes = R.drawable.ic_kmoji_battery,
        testTag = "hub_card_onboarding",
        title = "Onboarding & Redmi HyperOS",
        subtitle = "Luồng 3 bước + Checklist Autostart & Tiết kiệm pin",
        destination = DemoHubDestination.ONBOARDING
    )
)
