package com.kmoji.keyboard.ui.demo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.theme.KmojiTheme

enum class CompanionRoute {
    CATALOG,
    PACK_DETAIL,
    MY_PACKS,
    PACK_EDITOR,
    ONBOARDING,
    SETTINGS
}

enum class DemoScreenState {
    CONTENT,
    LOADING,
    EMPTY,
    ERROR,
    OFFLINE
}

@Composable
fun WireframeCompanionApp(
    initialRoute: CompanionRoute = CompanionRoute.CATALOG,
    darkTheme: Boolean = false,
    onToggleTheme: (() -> Unit)? = null,
    onOpenStudio: () -> Unit = {},
    onBackToHub: (() -> Unit)? = null
) {
    val controller = remember(initialRoute) {
        CompanionAppController(
            initialRoute = initialRoute,
            darkTheme = darkTheme,
            onToggleTheme = onToggleTheme,
            onBackToHub = onBackToHub
        )
    }
    controller.syncDarkTheme(darkTheme)

    KmojiTheme(darkTheme = darkTheme) {
        CompanionAppScaffold(
            controller = controller,
            hasHubBack = onBackToHub != null,
            onToggleTheme = onToggleTheme,
            onOpenStudio = onOpenStudio
        )
    }
}

@Composable
private fun CompanionAppScaffold(
    controller: CompanionAppController,
    hasHubBack: Boolean,
    onToggleTheme: (() -> Unit)?,
    onOpenStudio: () -> Unit
) {
    Scaffold(
        containerColor = KmojiTheme.colors.appBackground,
        topBar = {
            CompanionTopBar(
                route = controller.route,
                showBack = !controller.isTopLevelTab || hasHubBack,
                onBack = controller::navigateBack,
                onToggleTheme = onToggleTheme
            )
        },
        bottomBar = {
            if (controller.isTopLevelTab) {
                CompanionBottomBar(
                    currentRoute = controller.route,
                    onSelectRoute = { controller.route = it }
                )
            }
        },
        floatingActionButton = {
            if (controller.showStudioFab) {
                CompanionStudioFab(onClick = onOpenStudio)
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            CompanionRouteHost(controller = controller)
        }
    }
}

@Composable
private fun CompanionRouteHost(controller: CompanionAppController) {
    when (controller.route) {
        CompanionRoute.CATALOG -> WireframeCatalogScreen(
            state = controller.catalogState(),
            callbacks = controller.catalogCallbacks()
        )
        CompanionRoute.PACK_DETAIL -> WireframePackDetailScreen(
            packDetail = controller.currentCatalogPack,
            onToggleDownload = { id ->
                controller.catalogPacks = togglePackDownloadState(controller.catalogPacks, id)
            },
            onDeletePack = { id ->
                controller.catalogPacks = deletePackDownloadState(controller.catalogPacks, id)
            }
        )
        CompanionRoute.MY_PACKS -> WireframeMyPacksScreen(
            packs = controller.myPacks,
            callbacks = controller.myPacksCallbacks()
        )
        CompanionRoute.PACK_EDITOR -> WireframePackEditorScreen(
            packDetail = controller.currentMyPack,
            hasOtherPacks = controller.myPacks.size > 1,
            callbacks = controller.packEditorCallbacks()
        )
        CompanionRoute.ONBOARDING -> WireframeOnboardingScreen(
            onFinish = controller::navigateBack
        )
        CompanionRoute.SETTINGS -> WireframeSettingsScreen(
            state = controller.settingsState,
            callbacks = controller.settingsCallbacks()
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompanionTopBar(
    route: CompanionRoute,
    showBack: Boolean,
    onBack: () -> Unit,
    onToggleTheme: (() -> Unit)?
) {
    val colors = KmojiTheme.colors
    val title = when (route) {
        CompanionRoute.CATALOG -> "Kho Sticker"
        CompanionRoute.PACK_DETAIL -> "Chi tiết bộ sticker"
        CompanionRoute.MY_PACKS -> "Bộ của tôi"
        CompanionRoute.PACK_EDITOR -> "Chỉnh sửa bộ"
        CompanionRoute.ONBOARDING -> "Thiết lập Kmoji"
        CompanionRoute.SETTINGS -> "Cài đặt"
    }
    TopAppBar(
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
            if (showBack) {
                TextButton(
                    onClick = onBack,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("companion_back_button")
                ) {
                    Text(text = "Trở về")
                }
            }
        },
        actions = {
            if (onToggleTheme != null) {
                TextButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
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
private fun CompanionBottomBar(
    currentRoute: CompanionRoute,
    onSelectRoute: (CompanionRoute) -> Unit
) {
    val tabs = listOf(
        Triple(CompanionRoute.CATALOG, "Kho Sticker", R.drawable.ic_kmoji_sticker),
        Triple(CompanionRoute.MY_PACKS, "Bộ của tôi", R.drawable.ic_kmoji_my_pack),
        Triple(CompanionRoute.SETTINGS, "Cài đặt", R.drawable.ic_kmoji_settings)
    )
    NavigationBar(containerColor = KmojiTheme.colors.appSurface) {
        tabs.forEach { (tabRoute, label, iconRes) ->
            NavigationBarItem(
                selected = currentRoute == tabRoute,
                onClick = { onSelectRoute(tabRoute) },
                icon = {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = label,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = { Text(text = label) },
                modifier = Modifier.testTag("nav_tab_${tabRoute.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun CompanionStudioFab(onClick: () -> Unit) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("companion_studio_fab"),
        containerColor = KmojiTheme.colors.imeAccent,
        contentColor = KmojiTheme.colors.imeKeyActionOn,
        icon = {
            Icon(
                painter = painterResource(id = R.drawable.ic_kmoji_add),
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        },
        text = { Text(text = "Tạo Sticker") }
    )
}
