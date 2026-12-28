package com.kmoji.keyboard.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.KmojiApplication
import com.kmoji.keyboard.MainActivity
import com.kmoji.keyboard.ui.demo.DemoHubDestination
import com.kmoji.keyboard.ui.demo.UiDemoActivity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class UiDemoNavigationTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Before
    fun setUp() {
        setOnboardingCompleted(false)
    }

    @After
    fun tearDown() {
        setOnboardingCompleted(false)
    }

    @Test
    fun hubRendersAllFourFlowCardsAndTogglesDarkAmoledTheme() {
        ActivityScenario.launch(UiDemoActivity::class.java).use {
            assertThat(DemoHubDestination.entries).hasSize(5)
            composeTestRule.onNodeWithText("Kmoji Interactive UI Demo").assertIsDisplayed()
            composeTestRule.onNodeWithText("Phase 4 - Cổng duyệt UI/UX trên thiết bị thật")
                .assertIsDisplayed()

            composeTestRule.onNodeWithTag("hub_card_companion").assertIsDisplayed()
            composeTestRule.onNodeWithTag("hub_card_studio").assertIsDisplayed()
            composeTestRule.onNodeWithTag("hub_card_ime").assertIsDisplayed()
            composeTestRule.onNodeWithTag("demo_hub_list")
                .performScrollToNode(hasTestTag("hub_card_onboarding"))
            composeTestRule.onNodeWithTag("hub_card_onboarding").assertIsDisplayed()

            composeTestRule.onNodeWithTag("demo_hub_list")
                .performScrollToNode(hasTestTag("demo_hub_theme_toggle"))
            composeTestRule.onNodeWithTag("demo_hub_theme_toggle")
                .assertIsDisplayed()
                .assertTextEquals("Sáng")
                .performClick()
            composeTestRule.onNodeWithTag("demo_hub_theme_toggle")
                .assertTextEquals("Tối AMOLED")

            composeTestRule.onNodeWithTag("hub_card_studio").performClick()
            composeTestRule.onNodeWithText("Đổi nền").assertIsDisplayed().performClick()
            composeTestRule.onNodeWithTag("demo_back_to_hub").performClick()
            composeTestRule.onNodeWithTag("demo_hub_theme_toggle")
                .assertTextEquals("Sáng")
        }
    }

    @Test
    fun hubNavigatesToAllFourFlowsAndReturnsCleanly() {
        ActivityScenario.launch(UiDemoActivity::class.java).use { scenario ->
            composeTestRule.onNodeWithTag("hub_card_companion").performClick()
            composeTestRule.onNodeWithTag("catalog_search_field").assertIsDisplayed()
            composeTestRule.onNodeWithTag("companion_back_button").performClick()
            composeTestRule.onNodeWithText("Kmoji Interactive UI Demo").assertIsDisplayed()

            composeTestRule.onNodeWithTag("hub_card_studio").performClick()
            composeTestRule.onNodeWithTag("studio_step_bar").assertIsDisplayed()
            composeTestRule.onNodeWithTag("demo_back_to_hub").performClick()
            composeTestRule.onNodeWithText("Kmoji Interactive UI Demo").assertIsDisplayed()

            composeTestRule.onNodeWithTag("hub_card_ime").performClick()
            composeTestRule.onNodeWithTag("ime_drawer_container").assertIsDisplayed()
            composeTestRule.onNodeWithTag("demo_back_to_hub").performClick()
            composeTestRule.onNodeWithText("Kmoji Interactive UI Demo").assertIsDisplayed()

            composeTestRule.onNodeWithTag("demo_hub_list")
                .performScrollToNode(hasTestTag("hub_card_onboarding"))
            composeTestRule.onNodeWithTag("hub_card_onboarding").performClick()
            composeTestRule.onNodeWithText("Bước 1 / 3").assertIsDisplayed()
            composeTestRule.onNodeWithText("Bật bàn phím Kmoji").assertIsDisplayed()
            composeTestRule.onNodeWithTag("companion_back_button").performClick()
            composeTestRule.onNodeWithText("Kmoji Interactive UI Demo").assertIsDisplayed()

            composeTestRule.onNodeWithTag("hub_card_studio").performClick()
            composeTestRule.onNodeWithTag("studio_step_bar").assertIsDisplayed()
            scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Kmoji Interactive UI Demo").assertIsDisplayed()
        }
    }

    @Test
    fun crossFlowNavigationFromCompanionFabAndImeAddOpensStudio() {
        ActivityScenario.launch(UiDemoActivity::class.java).use {
            composeTestRule.onNodeWithTag("hub_card_companion").performClick()
            composeTestRule.onNodeWithTag("companion_studio_fab")
                .assertIsDisplayed()
                .performClick()
            composeTestRule.onNodeWithTag("studio_step_bar").assertIsDisplayed()
            composeTestRule.onNodeWithTag("demo_back_to_hub").performClick()
            composeTestRule.onNodeWithText("Kmoji Interactive UI Demo").assertIsDisplayed()

            composeTestRule.onNodeWithTag("hub_card_ime").performClick()
            composeTestRule.onNodeWithTag("ime_bottom_pack_bar")
                .performScrollToNode(hasTestTag("ime_pack_add_studio"))
            composeTestRule.onNodeWithTag("ime_pack_add_studio").performClick()
            composeTestRule.onNodeWithTag("studio_step_bar").assertIsDisplayed()
            composeTestRule.onNodeWithTag("demo_back_to_hub").performClick()
            composeTestRule.onNodeWithText("Kmoji Interactive UI Demo").assertIsDisplayed()
        }
    }

    @Test
    fun debugManifestDeclaresUiDemoActivityWithExportedFalse() {
        val manifest = parseXml(resolveDebugManifest())
        val activities = manifest.getElementsByTagName("activity")
        var demoActivityElement: Element? = null

        for (index in 0 until activities.length) {
            val element = activities.item(index) as? Element ?: continue
            if (element.getAttribute("android:name") == ".ui.demo.UiDemoActivity") {
                demoActivityElement = element
            }
        }

        assertThat(demoActivityElement).isNotNull()
        assertThat(demoActivityElement?.getAttribute("android:exported")).isEqualTo("false")
        assertThat(demoActivityElement?.getAttribute("android:theme")).isEqualTo("@style/Theme.Kmoji")

        val componentTags = listOf("activity", "service", "receiver", "provider")
        for (tag in componentTags) {
            val nodes = manifest.getElementsByTagName(tag)
            for (index in 0 until nodes.length) {
                val element = nodes.item(index) as? Element ?: continue
                assertThat(element.getAttribute("android:exported")).isNotEqualTo("true")
            }
        }
    }

    @Test
    fun mainActivityDebugShowsDemoHubButtonAndLaunchesUiDemoActivity() {
        setOnboardingCompleted(true)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeTestRule.waitUntil(timeoutMillis = LAUNCH_WAIT_TIMEOUT_MS) {
                composeTestRule.onAllNodesWithTag("catalog_top_bar_title")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeTestRule.onNodeWithTag("catalog_top_bar_title").assertIsDisplayed()
            composeTestRule.onNodeWithTag("nav_tab_catalog").assertIsDisplayed()
            composeTestRule.onNodeWithTag("nav_tab_my_packs").assertIsDisplayed()
            composeTestRule.onNodeWithTag("nav_tab_settings").assertIsDisplayed()
            composeTestRule.onNodeWithTag("open_demo_hub_button")
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            scenario.onActivity { activity ->
                val startedIntent = Shadows.shadowOf(activity).nextStartedActivity
                assertThat(startedIntent).isNotNull()
                assertThat(startedIntent?.component?.className)
                    .isEqualTo(UiDemoActivity::class.java.name)
            }
        }
    }

    @Test
    fun mainActivityStartsAtOnboardingWhenNotCompleted() {
        setOnboardingCompleted(false)
        ActivityScenario.launch(MainActivity::class.java).use {
            composeTestRule.waitUntil(timeoutMillis = LAUNCH_WAIT_TIMEOUT_MS) {
                composeTestRule.onAllNodesWithTag("onboarding_step_label")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeTestRule.onNodeWithTag("onboarding_step_label")
                .assertIsDisplayed()
                .assertTextEquals("Bước 1 / 3")
            composeTestRule.onNodeWithText("Bật bàn phím phụ Kmoji").assertIsDisplayed()
            composeTestRule.onNodeWithTag("onboarding_enable_ime_button").assertIsDisplayed()
            assertThat(
                composeTestRule.onAllNodesWithTag("catalog_top_bar_title").fetchSemanticsNodes()
            ).isEmpty()
        }
    }

    private fun setOnboardingCompleted(completed: Boolean) {
        val app = requireNotNull(RuntimeEnvironment.getApplication() as? KmojiApplication) {
            "Expected KmojiApplication in Robolectric test environment"
        }
        runBlocking {
            app.appContainer.preferences.markOnboardingCompleted(completed)
        }
    }

    private fun resolveDebugManifest(): File {
        val candidates = listOf(
            File("src/debug/AndroidManifest.xml"),
            File("app/src/debug/AndroidManifest.xml")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate src/debug/AndroidManifest.xml from ${File(".").absolutePath}")
    }

    private fun parseXml(file: File): Element {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        return factory.newDocumentBuilder().parse(file).documentElement
    }

    private companion object {
        const val LAUNCH_WAIT_TIMEOUT_MS = 5_000L
    }
}
