@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.navigation

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kmoji.keyboard.R
import com.kmoji.keyboard.di.AppContainer
import com.kmoji.keyboard.features.catalog.CatalogScreen
import com.kmoji.keyboard.features.catalog.CatalogViewModel
import com.kmoji.keyboard.features.catalog.PackDetailScreen
import com.kmoji.keyboard.features.packs.MyPacksScreen
import com.kmoji.keyboard.features.packs.MyPacksViewModel
import com.kmoji.keyboard.features.packs.PackEditorScreen
import com.kmoji.keyboard.ui.components.KmojiEmptyState
import com.kmoji.keyboard.ui.theme.KmojiTheme

object KmojiRoutes {
    const val CATALOG = "catalog"
    const val PACK_DETAIL_ARG_PACK_ID = "packId"
    const val PACK_DETAIL = "pack_detail/{$PACK_DETAIL_ARG_PACK_ID}"
    const val MY_PACKS = "my_packs"
    const val PACK_EDITOR_ARG_PACK_ID = "packId"
    const val PACK_EDITOR = "pack_editor/{$PACK_EDITOR_ARG_PACK_ID}"
    const val ONBOARDING = "onboarding"
    const val SETTINGS = "settings"
    const val QUICK_PHRASE_EDITOR = "quick_phrase_editor"

    fun packDetail(packId: String): String = "pack_detail/${Uri.encode(packId)}"

    fun packEditor(packId: String): String = "pack_editor/${Uri.encode(packId)}"
}

data class KmojiNavSlots(
    val myPacksContent: (@Composable (
        onOpenPackEditor: (String) -> Unit,
        onOpenStudio: (String?) -> Unit
    ) -> Unit)? = null,
    val packEditorContent: (@Composable (
        packId: String,
        onBack: () -> Unit,
        onOpenStudio: (String?) -> Unit
    ) -> Unit)? = null,
    val onboardingContent: @Composable (
        onFinish: () -> Unit
    ) -> Unit = { onFinish ->
        RoutePlaceholderScreen(
            title = "Thiết lập Kmoji",
            message = "Hướng dẫn bật bàn phím phụ và tối ưu HyperOS sẽ sẵn sàng ở bước tiếp theo.",
            onBack = onFinish
        )
    },
    val settingsContent: @Composable (
        onOpenOnboarding: () -> Unit,
        onOpenQuickPhraseEditor: () -> Unit
    ) -> Unit = { _, _ ->
        RoutePlaceholderScreen(
            title = "Cài đặt",
            message = "Tùy chỉnh giao diện, chiều cao bàn phím và bộ nhớ đệm sẽ sẵn sàng ở bước tiếp theo."
        )
    },
    val quickPhraseEditorContent: @Composable (
        onBack: () -> Unit
    ) -> Unit = { onBack ->
        RoutePlaceholderScreen(
            title = "Mẫu câu nhanh",
            message = "Trình quản lý mẫu câu nhanh sẽ được kết nối ở bước tiếp theo.",
            onBack = onBack
        )
    }
)

private data class TopLevelNavTab(
    val route: String,
    val label: String,
    @DrawableRes val iconRes: Int,
    val testTag: String
)

private val TOP_LEVEL_TABS = listOf(
    TopLevelNavTab(
        route = KmojiRoutes.CATALOG,
        label = "Kho Sticker",
        iconRes = R.drawable.ic_kmoji_sticker,
        testTag = "nav_tab_catalog"
    ),
    TopLevelNavTab(
        route = KmojiRoutes.MY_PACKS,
        label = "Bộ của tôi",
        iconRes = R.drawable.ic_kmoji_my_pack,
        testTag = "nav_tab_my_packs"
    ),
    TopLevelNavTab(
        route = KmojiRoutes.SETTINGS,
        label = "Cài đặt",
        iconRes = R.drawable.ic_kmoji_settings,
        testTag = "nav_tab_settings"
    )
)

private val TOP_LEVEL_ROUTES = TOP_LEVEL_TABS.map { it.route }.toSet()

@Suppress("LongParameterList")
@Composable
fun KmojiNavHost(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
    startDestination: String = KmojiRoutes.CATALOG,
    navController: NavHostController = rememberNavController(),
    onOpenStudio: (String?) -> Unit = {},
    onOpenDemoHub: (() -> Unit)? = null,
    slots: KmojiNavSlots = KmojiNavSlots()
) {
    val catalogViewModel: CatalogViewModel = viewModel(
        factory = CatalogViewModel.factory(appContainer)
    )
    val myPacksViewModel: MyPacksViewModel = viewModel(
        factory = MyPacksViewModel.factory(appContainer)
    )
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: startDestination
    val showBottomBar = currentRoute in TOP_LEVEL_ROUTES
    val showStudioFab = currentRoute == KmojiRoutes.CATALOG || currentRoute == KmojiRoutes.MY_PACKS

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = KmojiTheme.colors.appBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                KmojiBottomNavigationBar(
                    currentRoute = currentRoute,
                    onSelectTab = { route -> navigateToTopLevelTab(navController, route) }
                )
            }
        },
        floatingActionButton = {
            if (showStudioFab) {
                KmojiStudioFab(onClick = { onOpenStudio(null) })
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            catalogDestinations(
                navController = navController,
                catalogViewModel = catalogViewModel,
                onOpenDemoHub = onOpenDemoHub
            )
            myPacksDestinations(
                navController = navController,
                myPacksViewModel = myPacksViewModel,
                onOpenStudio = onOpenStudio,
                slots = slots
            )
            companionSlotDestinations(
                navController = navController,
                slots = slots
            )
        }
    }
}

private fun NavGraphBuilder.catalogDestinations(
    navController: NavHostController,
    catalogViewModel: CatalogViewModel,
    onOpenDemoHub: (() -> Unit)?
) {
    composable(KmojiRoutes.CATALOG) {
        CatalogScreen(
            viewModel = catalogViewModel,
            onOpenPackDetail = { packId ->
                navController.navigate(KmojiRoutes.packDetail(packId))
            },
            onOpenDemoHub = onOpenDemoHub
        )
    }
    composable(
        route = KmojiRoutes.PACK_DETAIL,
        arguments = listOf(
            navArgument(KmojiRoutes.PACK_DETAIL_ARG_PACK_ID) {
                type = NavType.StringType
            }
        )
    ) { backStackEntry ->
        val packId = backStackEntry.arguments
            ?.getString(KmojiRoutes.PACK_DETAIL_ARG_PACK_ID)
            .orEmpty()
        PackDetailScreen(
            packId = packId,
            viewModel = catalogViewModel,
            onBack = { navController.popBackStack() }
        )
    }
}

private fun NavGraphBuilder.myPacksDestinations(
    navController: NavHostController,
    myPacksViewModel: MyPacksViewModel,
    onOpenStudio: (String?) -> Unit,
    slots: KmojiNavSlots
) {
    composable(KmojiRoutes.MY_PACKS) {
        val customContent = slots.myPacksContent
        if (customContent != null) {
            customContent(
                { packId -> navController.navigate(KmojiRoutes.packEditor(packId)) },
                onOpenStudio
            )
        } else {
            MyPacksScreen(
                viewModel = myPacksViewModel,
                onOpenPackEditor = { packId ->
                    navController.navigate(KmojiRoutes.packEditor(packId))
                },
                onOpenStudio = onOpenStudio
            )
        }
    }
    composable(
        route = KmojiRoutes.PACK_EDITOR,
        arguments = listOf(
            navArgument(KmojiRoutes.PACK_EDITOR_ARG_PACK_ID) {
                type = NavType.StringType
            }
        )
    ) { backStackEntry ->
        val packId = backStackEntry.arguments
            ?.getString(KmojiRoutes.PACK_EDITOR_ARG_PACK_ID)
            .orEmpty()
        val customContent = slots.packEditorContent
        if (customContent != null) {
            customContent(packId, { navController.popBackStack() }, onOpenStudio)
        } else {
            PackEditorScreen(
                packId = packId,
                viewModel = myPacksViewModel,
                onBack = { navController.popBackStack() },
                onOpenStudio = onOpenStudio
            )
        }
    }
}

private fun NavGraphBuilder.companionSlotDestinations(
    navController: NavHostController,
    slots: KmojiNavSlots
) {
    composable(KmojiRoutes.ONBOARDING) {
        slots.onboardingContent { finishOnboarding(navController) }
    }
    composable(KmojiRoutes.SETTINGS) {
        slots.settingsContent(
            { navController.navigate(KmojiRoutes.ONBOARDING) },
            { navController.navigate(KmojiRoutes.QUICK_PHRASE_EDITOR) }
        )
    }
    composable(KmojiRoutes.QUICK_PHRASE_EDITOR) {
        slots.quickPhraseEditorContent { navController.popBackStack() }
    }
}

private fun finishOnboarding(navController: NavHostController) {
    val popped = navController.popBackStack()
    if (!popped) {
        navController.navigate(KmojiRoutes.CATALOG) {
            popUpTo(KmojiRoutes.ONBOARDING) { inclusive = true }
        }
    }
}

@Composable
private fun KmojiBottomNavigationBar(
    currentRoute: String,
    onSelectTab: (String) -> Unit
) {
    NavigationBar(containerColor = KmojiTheme.colors.appSurface) {
        TOP_LEVEL_TABS.forEach { tab ->
            NavigationBarItem(
                selected = currentRoute == tab.route,
                onClick = { onSelectTab(tab.route) },
                icon = {
                    Icon(
                        painter = painterResource(id = tab.iconRes),
                        contentDescription = tab.label,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = { Text(text = tab.label) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(tab.testTag)
            )
        }
    }
}

@Composable
private fun KmojiStudioFab(onClick: () -> Unit) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoutePlaceholderScreen(
    title: String,
    message: String,
    onBack: (() -> Unit)? = null
) {
    val colors = KmojiTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.appBackground)
            .let { base -> if (onBack != null) base.navigationBarsPadding() else base }
    ) {
        TopAppBar(
            title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                if (onBack != null) {
                    TextButton(
                        onClick = onBack,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(text = "Trở về")
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = colors.appSurface,
                titleContentColor = colors.appTextPrimary
            )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            KmojiEmptyState(
                title = title,
                message = message
            )
        }
    }
}

private fun navigateToTopLevelTab(
    navController: NavHostController,
    route: String
) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
