package com.kmoji.keyboard.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.ui.demo.CompanionRoute
import com.kmoji.keyboard.ui.demo.DemoFixtures
import com.kmoji.keyboard.ui.demo.WireframeCompanionApp
import com.kmoji.keyboard.ui.demo.WireframeOnboardingScreen
import com.kmoji.keyboard.ui.theme.KmojiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class WireframeCompanionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun bottomNavigationSwitchesTabsAndFabTriggersOpenStudio() {
        var studioOpenCount = 0

        composeTestRule.setContent {
            WireframeCompanionApp(
                initialRoute = CompanionRoute.CATALOG,
                onOpenStudio = { studioOpenCount += 1 }
            )
        }

        composeTestRule.onNodeWithTag("catalog_search_field").assertIsDisplayed()
        composeTestRule.onNodeWithTag("companion_studio_fab").assertIsDisplayed().performClick()
        assertThat(studioOpenCount).isEqualTo(1)

        composeTestRule.onNodeWithTag("nav_tab_my_packs").performClick()
        composeTestRule.onNodeWithTag("create_custom_pack_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("companion_studio_fab").assertIsDisplayed().performClick()
        assertThat(studioOpenCount).isEqualTo(2)

        composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
        composeTestRule.onNodeWithText("Giao diện").assertIsDisplayed()
        composeTestRule.onNodeWithTag("companion_studio_fab").assertDoesNotExist()

        composeTestRule.onNodeWithTag("nav_tab_catalog").performClick()
        composeTestRule.onNodeWithTag("catalog_search_field").assertIsDisplayed()
    }

    @Test
    fun catalogDrillDownToPackDetailAndBackReturnsToCatalog() {
        composeTestRule.setContent {
            WireframeCompanionApp(initialRoute = CompanionRoute.CATALOG)
        }

        composeTestRule.onNodeWithTag("catalog_list")
            .performScrollToNode(hasText("Biểu cảm 3D Fluent"))
        composeTestRule.onNodeWithText("Biểu cảm 3D Fluent").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("Chi tiết bộ sticker").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pack_detail_list")
            .performScrollToNode(hasText("Xem trước sticker (16)"))
        composeTestRule.onNodeWithText("Xem trước sticker (16)").assertIsDisplayed()

        composeTestRule.onNodeWithTag("companion_back_button").performClick()
        composeTestRule.onNodeWithTag("catalog_search_field").assertIsDisplayed()
    }

    @Test
    fun myPacksDrillDownToPackEditorAndBackReturnsToMyPacks() {
        composeTestRule.setContent {
            WireframeCompanionApp(initialRoute = CompanionRoute.MY_PACKS)
        }

        composeTestRule.onNodeWithText("Của tôi").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("Chỉnh sửa bộ").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pack_name_input").assertIsDisplayed()

        composeTestRule.onNodeWithTag("companion_back_button").performClick()
        composeTestRule.onNodeWithTag("create_custom_pack_button").assertIsDisplayed()
    }

    @Test
    fun settingsOpensOnboardingWizardThroughRedmiChecklistAndReturns() {
        composeTestRule.setContent {
            WireframeCompanionApp(initialRoute = CompanionRoute.SETTINGS)
        }

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_open_onboarding"))
        composeTestRule.onNodeWithTag("settings_open_onboarding").performClick()

        composeTestRule.onNodeWithText("Bước 1 / 3").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bật bàn phím Kmoji").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_list")
            .performScrollToNode(hasTestTag("onboarding_next_button"))
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()

        composeTestRule.onNodeWithText("Bước 2 / 3").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_test_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_list")
            .performScrollToNode(hasTestTag("onboarding_next_button"))
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()

        composeTestRule.onNodeWithText("Bước 3 / 3").assertIsDisplayed()
        composeTestRule.onNodeWithText("Checklist tối ưu Redmi / HyperOS").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_list")
            .performScrollToNode(hasText("Tự khởi chạy (Autostart)"))
        composeTestRule.onNodeWithText("Tự khởi chạy (Autostart)").assertIsDisplayed()

        composeTestRule.onNodeWithTag("companion_back_button").performClick()
        composeTestRule.onNodeWithText("Giao diện").assertIsDisplayed()
    }

    @Test
    fun simulatedScreenStatesRenderAllFourStateViewsAndRetryRestoresContent() {
        composeTestRule.setContent {
            WireframeCompanionApp(initialRoute = CompanionRoute.CATALOG)
        }

        composeTestRule.onNodeWithTag("demo_state_loading").performClick()
        composeTestRule.onNodeWithTag("kmoji_loading_state").assertIsDisplayed()

        composeTestRule.onNodeWithTag("demo_state_empty").performClick()
        composeTestRule.onNodeWithText("Không có bộ sticker phù hợp").assertIsDisplayed()

        composeTestRule.onNodeWithTag("demo_state_bar")
            .performScrollToNode(hasTestTag("demo_state_error"))
        composeTestRule.onNodeWithTag("demo_state_error").performClick()
        composeTestRule.onNodeWithText("Không tải được kho sticker").assertIsDisplayed()
        composeTestRule.onNodeWithText("Thử lại").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("catalog_search_field").assertIsDisplayed()

        composeTestRule.onNodeWithTag("demo_state_bar")
            .performScrollToNode(hasTestTag("demo_state_offline"))
        composeTestRule.onNodeWithTag("demo_state_offline").performClick()
        composeTestRule.onNodeWithText("Đang xem ngoại tuyến").assertIsDisplayed()
        composeTestRule.onNodeWithTag("catalog_state_list")
            .performScrollToNode(hasText("Không có kết nối mạng"))
        composeTestRule.onNodeWithText("Không có kết nối mạng").assertIsDisplayed()
    }

    @Test
    fun darkAmoledModeRendersCatalogCleanly() {
        composeTestRule.setContent {
            WireframeCompanionApp(
                initialRoute = CompanionRoute.CATALOG,
                darkTheme = true
            )
        }

        composeTestRule.onNodeWithTag("catalog_list")
            .performScrollToNode(hasText("Biểu cảm 3D Fluent"))
        composeTestRule.onNodeWithText("Biểu cảm 3D Fluent").assertIsDisplayed()
    }

    @Test
    fun demoFixturesProvideBundledAssetsAndStandaloneOnboardingFinishes() {
        assertThat(DemoFixtures.catalogCategories).hasSize(5)
        assertThat(DemoFixtures.catalogPacks.size).isAtLeast(4)
        assertThat(DemoFixtures.myPacks).hasSize(3)
        assertThat(DemoFixtures.kaomojiGroups).hasSize(5)
        assertThat(DemoFixtures.clipboardEntries).hasSize(4)
        assertThat(DemoFixtures.quickPhrases).hasSize(8)
        assertThat(DemoFixtures.studioSampleStickers).isNotEmpty()
        DemoFixtures.studioSampleStickers.forEach { sticker ->
            assertThat(sticker.assetUri).startsWith("file:///android_asset/bundled_packs/")
            assertThat(sticker.assetUri).endsWith(".webp")
        }

        var finishedCount = 0
        composeTestRule.setContent {
            KmojiTheme(darkTheme = true) {
                WireframeOnboardingScreen(initialStep = 3, onFinish = { finishedCount += 1 })
            }
        }
        composeTestRule.onNodeWithTag("onboarding_list")
            .performScrollToNode(hasTestTag("onboarding_next_button"))
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        assertThat(finishedCount).isEqualTo(1)
    }
}
