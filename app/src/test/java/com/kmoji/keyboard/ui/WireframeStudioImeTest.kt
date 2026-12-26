package com.kmoji.keyboard.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.ui.demo.ImeDrawerTab
import com.kmoji.keyboard.ui.demo.StudioStep
import com.kmoji.keyboard.ui.demo.WireframeImePreviewScreen
import com.kmoji.keyboard.ui.demo.WireframeStudioScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class WireframeStudioImeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun studioNavigatesAllFiveStepsAndSavesStickerWithConfirmation() {
        composeTestRule.setContent {
            WireframeStudioScreen()
        }

        assertThat(StudioStep.entries).hasSize(5)
        composeTestRule.onNodeWithTag("studio_pick_gallery").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("studio_import_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_next_button").performClick()

        composeTestRule.onNodeWithTag("studio_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_ai_segment_switch").performClick()
        composeTestRule.onNodeWithText("Ảnh gốc: Chưa tách").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_manual_cut_button").performClick()
        composeTestRule.onNodeWithTag("studio_manual_crop_frame").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_next_button").performClick()

        composeTestRule.onNodeWithTag("studio_brush_erase").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_next_button").performClick()

        composeTestRule.onNodeWithTag("studio_outline_readout").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_next_button").performClick()

        composeTestRule.onNodeWithTag("studio_content_list")
            .performScrollToNode(hasTestTag("studio_save_button"))
        composeTestRule.onNodeWithText("Static WebP 512x512, <= 150 KB").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_save_button").performClick()
        composeTestRule.onNodeWithTag("studio_content_list")
            .performScrollToNode(hasTestTag("studio_saved_banner"))
        composeTestRule.onNodeWithTag("studio_saved_banner").assertIsDisplayed()
    }

    @Test
    fun studioBrushUndoRedoAndOutlineFontSelectionUpdatePreview() {
        composeTestRule.setContent {
            WireframeStudioScreen()
        }

        composeTestRule.onNodeWithTag("studio_step_brush_mask").performClick()
        composeTestRule.onNodeWithTag("studio_magnifier_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_undo_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("studio_redo_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("studio_apply_stroke_button").performClick()
        composeTestRule.onNodeWithTag("studio_undo_button").assertIsEnabled().performClick()
        composeTestRule.onNodeWithTag("studio_undo_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("studio_redo_button").assertIsEnabled().performClick()
        composeTestRule.onNodeWithTag("studio_undo_button").assertIsEnabled()

        composeTestRule.onNodeWithTag("studio_step_bar")
            .performScrollToNode(hasTestTag("studio_step_outline_and_text"))
        composeTestRule.onNodeWithTag("studio_step_outline_and_text").performClick()

        composeTestRule.onNodeWithTag("studio_border_color_2").performClick()
        composeTestRule.onNodeWithText("Bo viền Sticker: 10px (Vàng chanh)").assertIsDisplayed()

        composeTestRule.onNodeWithTag("studio_content_list")
            .performScrollToNode(hasTestTag("studio_font_selector"))
        composeTestRule.onNodeWithTag("studio_font_selector")
            .performScrollToNode(hasTestTag("studio_font_baloo2_extrabold"))
        composeTestRule.onNodeWithTag("studio_font_baloo2_extrabold").performClick()
        composeTestRule.onNodeWithTag("studio_add_text_layer").performClick()
        composeTestRule.onNodeWithText("Chèn chữ Tiếng Việt (2/3)").assertIsDisplayed()
    }

    @Test
    fun imePreviewSwitchesAllFourTabsCleanly() {
        composeTestRule.setContent {
            WireframeImePreviewScreen()
        }

        assertThat(ImeDrawerTab.entries).hasSize(4)
        composeTestRule.onNodeWithTag("ime_sticker_grid").assertIsDisplayed()

        composeTestRule.onNodeWithTag("ime_tab_kaomoji").performClick()
        composeTestRule.onNodeWithTag("ime_kaomoji_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ime_kaomoji_item_0").performClick()

        composeTestRule.onNodeWithTag("ime_tab_clipboard").performClick()
        composeTestRule.onNodeWithTag("ime_clipboard_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ime_clipboard_clear_unpinned").performClick()
        composeTestRule.onNodeWithText("Clipboard (2 mục)").assertIsDisplayed()

        composeTestRule.onNodeWithTag("ime_tab_quick_phrases").performClick()
        composeTestRule.onNodeWithTag("ime_quick_phrases_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ime_quick_phrase_qp_1").performClick()

        composeTestRule.onNodeWithTag("ime_tab_sticker").performClick()
        composeTestRule.onNodeWithTag("ime_sticker_grid").assertIsDisplayed()
    }

    @Test
    fun imePreviewTriggersBackToGboardSearchPackSwitchAndOpenStudio() {
        var openStudioCount = 0

        composeTestRule.setContent {
            WireframeImePreviewScreen(onOpenStudio = { openStudioCount += 1 })
        }

        composeTestRule.onNodeWithTag("ime_back_to_gboard_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("Đã gọi switchToPreviousInputMethod() quay lại Gboard")
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("ime_search_field").performTextInput("het cuu")
        composeTestRule.onNodeWithTag("ime_sticker_tile_custom_02").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("ime_search_clear").performClick()

        composeTestRule.onNodeWithTag("ime_pack_recent").performClick()
        composeTestRule.onNodeWithTag("ime_sticker_tile_custom_02").assertIsDisplayed()

        composeTestRule.onNodeWithTag("ime_bottom_pack_bar")
            .performScrollToNode(hasTestTag("ime_pack_add_studio"))
        composeTestRule.onNodeWithTag("ime_pack_add_studio").performClick()
        assertThat(openStudioCount).isEqualTo(1)
    }

    @Test
    fun imePreviewFallbackBannerToggleShowsAndHidesQuickSend() {
        composeTestRule.setContent {
            WireframeImePreviewScreen()
        }

        composeTestRule.onNodeWithText("Gửi nhanh").assertDoesNotExist()
        composeTestRule.onNodeWithTag("ime_upper_viewport")
            .performScrollToNode(hasTestTag("ime_fallback_toggle"))
        composeTestRule.onNodeWithTag("ime_fallback_toggle").performClick()

        composeTestRule.onNodeWithTag("ime_fallback_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Gửi nhanh").assertIsDisplayed().performClick()

        composeTestRule.onNodeWithTag("ime_fallback_toggle").performClick()
        composeTestRule.onNodeWithText("Gửi nhanh").assertDoesNotExist()
        composeTestRule.onNodeWithTag("ime_back_to_gboard_button").assertIsDisplayed()
    }

    @Test
    fun darkAmoledModeRendersStudioCleanly() {
        composeTestRule.setContent {
            WireframeStudioScreen(darkTheme = true)
        }

        composeTestRule.onNodeWithTag("studio_step_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_pick_gallery").assertIsDisplayed()
    }

    @Test
    fun darkAmoledModeRendersImePreviewCleanly() {
        composeTestRule.setContent {
            WireframeImePreviewScreen(darkTheme = true)
        }

        composeTestRule.onNodeWithTag("ime_drawer_container").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ime_back_to_gboard_button").assertIsDisplayed()
    }
}
