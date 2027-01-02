@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.navigation

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import com.kmoji.keyboard.features.onboarding.OnboardingScreen
import com.kmoji.keyboard.features.packs.MyPacksScreen
import com.kmoji.keyboard.features.packs.MyPacksViewModel
import com.kmoji.keyboard.features.packs.PackEditorScreen
import com.kmoji.keyboard.features.settings.QuickPhraseEditorScreen
import com.kmoji.keyboard.features.settings.SettingsScreen
import com.kmoji.keyboard.features.settings.SettingsViewModel
import com.kmoji.keyboard.features.studio.StickerStudioActivity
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
    val onboardingContent: (@Composable (
        onFinish: () -> Unit
    ) -> Unit)? = null,
    val settingsContent: (@Composable (
        onOpenOnboarding: () -> Unit,
        onOpenQuickPhraseEditor: () -> Unit
    ) -> Unit)? = null,
    val quickPhraseEditorContent: (@Composable (
        onBack: () -> Unit
    ) -> Unit)? = null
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
private const val TAB_FADE_IN_MS = 180
private const val TAB_FADE_OUT_MS = 140
private const val DETAIL_SLIDE_MS = 220
private const val DETAIL_SLIDE_DIVISOR = 6

@Suppress("LongParameterList")
@Composable
fun KmojiNavHost(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
    startDestination: String = KmojiRoutes.CATALOG,
    navController: NavHostController = rememberNavController(),
    onOpenStudio: ((String?) -> Unit)? = null,
    onOpenDemoHub: (() -> Unit)? = null,
    slots: KmojiNavSlots = KmojiNavSlots()
) {
    val effectiveOpenStudio = rememberOpenStudioAction(onOpenStudio)
    val catalogViewModel: CatalogViewModel = viewModel(factory = CatalogViewModel.factory(appContainer))
    val myPacksViewModel: MyPacksViewModel = viewModel(factory = MyPacksViewModel.factory(appContainer))
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(appContainer))
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: startDestination

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = KmojiTheme.colors.appBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            KmojiAnimatedBottomBar(
                visible = currentRoute in TOP_LEVEL_ROUTES,
                currentRoute = currentRoute,
                onSelectTab = { route -> navigateToTopLevelTab(navController, route) }
            )
        },
        floatingActionButton = {
            KmojiAnimatedStudioFab(
                visible = currentRoute == KmojiRoutes.CATALOG || currentRoute == KmojiRoutes.MY_PACKS,
                onClick = { effectiveOpenStudio(null) }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            enterTransition = { fadeIn(animationSpec = tween(TAB_FADE_IN_MS)) },
            exitTransition = { fadeOut(animationSpec = tween(TAB_FADE_OUT_MS)) },
            popEnterTransition = { fadeIn(animationSpec = tween(TAB_FADE_IN_MS)) },
            popExitTransition = { fadeOut(animationSpec = tween(TAB_FADE_OUT_MS)) },
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            catalogDestinations(navController, catalogViewModel, onOpenDemoHub)
            myPacksDestinations(navController, myPacksViewModel, effectiveOpenStudio, slots)
            settingsAndOnboardingDestinations(navController, settingsViewModel, slots)
        }
    }
}

@Composable
private fun KmojiAnimatedBottomBar(
    visible: Boolean,
    currentRoute: String,
    onSelectTab: (String) -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(tween(TAB_FADE_IN_MS)) { it } + fadeIn(tween(TAB_FADE_IN_MS)),
        exit = slideOutVertically(tween(TAB_FADE_OUT_MS)) { it } + fadeOut(tween(TAB_FADE_OUT_MS))
    ) {
        KmojiBottomNavigationBar(
            currentRoute = currentRoute,
            onSelectTab = onSelectTab
        )
    }
}

@Composable
private fun KmojiAnimatedStudioFab(
    visible: Boolean,
    onClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(tween(TAB_FADE_IN_MS)) + fadeIn(tween(TAB_FADE_IN_MS)),
        exit = scaleOut(tween(TAB_FADE_OUT_MS)) + fadeOut(tween(TAB_FADE_OUT_MS))
    ) {
        KmojiStudioFab(onClick = onClick)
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
            onOpenDemoHub = onOpenDemoHub,
            onOpenOnboarding = { navController.navigate(KmojiRoutes.ONBOARDING) }
        )
    }
    composable(
        route = KmojiRoutes.PACK_DETAIL,
        arguments = listOf(
            navArgument(KmojiRoutes.PACK_DETAIL_ARG_PACK_ID) {
                type = NavType.StringType
            }
        ),
        enterTransition = {
            slideInHorizontally(tween(DETAIL_SLIDE_MS)) { it / DETAIL_SLIDE_DIVISOR } +
                fadeIn(tween(DETAIL_SLIDE_MS))
        },
        popExitTransition = {
            slideOutHorizontally(tween(DETAIL_SLIDE_MS)) { it / DETAIL_SLIDE_DIVISOR } +
                fadeOut(tween(DETAIL_SLIDE_MS))
        }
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
        ),
        enterTransition = {
            slideInHorizontally(tween(DETAIL_SLIDE_MS)) { it / DETAIL_SLIDE_DIVISOR } +
                fadeIn(tween(DETAIL_SLIDE_MS))
        },
        popExitTransition = {
            slideOutHorizontally(tween(DETAIL_SLIDE_MS)) { it / DETAIL_SLIDE_DIVISOR } +
                fadeOut(tween(DETAIL_SLIDE_MS))
        }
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

private fun NavGraphBuilder.settingsAndOnboardingDestinations(
    navController: NavHostController,
    settingsViewModel: SettingsViewModel,
    slots: KmojiNavSlots
) {
    composable(KmojiRoutes.ONBOARDING) {
        val customOnboarding = slots.onboardingContent
        if (customOnboarding != null) {
            customOnboarding { finishOnboarding(navController) }
        } else {
            OnboardingScreen(
                viewModel = settingsViewModel,
                onFinish = { finishOnboarding(navController) }
            )
        }
    }
    composable(KmojiRoutes.SETTINGS) {
        val customSettings = slots.settingsContent
        if (customSettings != null) {
            customSettings(
                { navController.navigate(KmojiRoutes.ONBOARDING) },
                { navController.navigate(KmojiRoutes.QUICK_PHRASE_EDITOR) }
            )
        } else {
            SettingsScreen(
                viewModel = settingsViewModel,
                onOpenOnboarding = { navController.navigate(KmojiRoutes.ONBOARDING) },
                onOpenQuickPhraseEditor = { navController.navigate(KmojiRoutes.QUICK_PHRASE_EDITOR) }
            )
        }
    }
    composable(
        route = KmojiRoutes.QUICK_PHRASE_EDITOR,
        enterTransition = {
            slideInHorizontally(tween(DETAIL_SLIDE_MS)) { it / DETAIL_SLIDE_DIVISOR } +
                fadeIn(tween(DETAIL_SLIDE_MS))
        },
        popExitTransition = {
            slideOutHorizontally(tween(DETAIL_SLIDE_MS)) { it / DETAIL_SLIDE_DIVISOR } +
                fadeOut(tween(DETAIL_SLIDE_MS))
        }
    ) {
        val customQuickPhrase = slots.quickPhraseEditorContent
        if (customQuickPhrase != null) {
            customQuickPhrase { navController.popBackStack() }
        } else {
            QuickPhraseEditorScreen(
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun rememberOpenStudioAction(onOpenStudio: ((String?) -> Unit)?): (String?) -> Unit {
    val context = LocalContext.current
    return onOpenStudio ?: { packId ->
        val intent = StickerStudioActivity.createIntent(
            context = context,
            source = StickerStudioActivity.SOURCE_COMPANION_APP,
            packId = packId
        )
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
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
    val colors = KmojiTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            shape = RoundedCornerShape(28.dp),
            color = colors.appSurface,
            border = BorderStroke(1.dp, colors.appOutline),
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TOP_LEVEL_TABS.forEach { tab ->
                    FloatingNavItem(
                        tab = tab,
                        isSelected = currentRoute == tab.route,
                        onClick = { onSelectTab(tab.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingNavItem(
    tab: TopLevelNavTab,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KmojiTheme.colors
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .semantics { selected = isSelected }
            .testTag(tab.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AnimatedContent(
            targetState = isSelected,
            transitionSpec = {
                (fadeIn(tween(TAB_FADE_IN_MS)) + scaleIn(tween(TAB_FADE_IN_MS), initialScale = 0.88f))
                    .togetherWith(fadeOut(tween(TAB_FADE_OUT_MS)))
            },
            label = "floating_nav_item_${tab.route}"
        ) { selectedState ->
            if (selectedState) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.imeAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = tab.iconRes),
                        contentDescription = tab.label,
                        tint = colors.imeKeyActionOn,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        painter = painterResource(id = tab.iconRes),
                        contentDescription = tab.label,
                        tint = colors.appTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.appTextSecondary,
                        maxLines = 1
                    )
                }
            }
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
        shape = RoundedCornerShape(999.dp),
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
