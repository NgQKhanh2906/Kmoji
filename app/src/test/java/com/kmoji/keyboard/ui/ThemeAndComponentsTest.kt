package com.kmoji.keyboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.components.CatalogPackCard
import com.kmoji.keyboard.ui.components.CatalogPackUiModel
import com.kmoji.keyboard.ui.components.KmojiEmptyState
import com.kmoji.keyboard.ui.components.KmojiErrorState
import com.kmoji.keyboard.ui.components.KmojiImageLoaderFactory
import com.kmoji.keyboard.ui.components.KmojiLoadingState
import com.kmoji.keyboard.ui.components.KmojiOfflineBanner
import com.kmoji.keyboard.ui.components.KmojiOfflineState
import com.kmoji.keyboard.ui.components.PackDownloadUiState
import com.kmoji.keyboard.ui.components.StickerAsyncImage
import com.kmoji.keyboard.ui.theme.DarkKmojiExtendedColors
import com.kmoji.keyboard.ui.theme.KmojiExtendedColors
import com.kmoji.keyboard.ui.theme.KmojiStickerBorderColors
import com.kmoji.keyboard.ui.theme.KmojiStudioFonts
import com.kmoji.keyboard.ui.theme.KmojiTheme
import com.kmoji.keyboard.ui.theme.LightKmojiExtendedColors
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemeAndComponentsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun lightAndDarkAmoledTokensBorderColorsAndStudioFontsMatchDesignSystem() {
        assertThat(LightKmojiExtendedColors.imeBackground).isEqualTo(Color(0xFFEFE9DF))
        assertThat(LightKmojiExtendedColors.imeKeyAction).isEqualTo(Color(0xFF3D241C))
        assertThat(LightKmojiExtendedColors.appBackground).isEqualTo(Color(0xFFFAF7F2))
        assertThat(LightKmojiExtendedColors.appSurface).isEqualTo(Color(0xFFFFFFFF))
        assertThat(LightKmojiExtendedColors.statusSuccess).isEqualTo(Color(0xFF3B5E2B))
        assertThat(LightKmojiExtendedColors.statusWarning).isEqualTo(Color(0xFF8C4B12))
        assertThat(LightKmojiExtendedColors.statusError).isEqualTo(Color(0xFF9E3828))
        assertThat(LightKmojiExtendedColors.cardApricot).isEqualTo(Color(0xFFF8CA88))
        assertThat(LightKmojiExtendedColors.cardSage).isEqualTo(Color(0xFFB8D293))
        assertThat(LightKmojiExtendedColors.cardSand).isEqualTo(Color(0xFFEFE6D8))
        assertThat(LightKmojiExtendedColors.heroTaupe).isEqualTo(Color(0xFF6C5D53))
        assertThat(LightKmojiExtendedColors.caramelAccent).isEqualTo(Color(0xFF9A511D))

        assertThat(DarkKmojiExtendedColors.imeBackground).isEqualTo(Color(0xFF161311))
        assertThat(DarkKmojiExtendedColors.imeKeyAction).isEqualTo(Color(0xFFF5BC70))
        assertThat(DarkKmojiExtendedColors.appBackground).isEqualTo(Color(0xFF141110))
        assertThat(DarkKmojiExtendedColors.appSurface).isEqualTo(Color(0xFF1F1A18))
        assertThat(DarkKmojiExtendedColors.statusSuccess).isEqualTo(Color(0xFFB5D18E))
        assertThat(DarkKmojiExtendedColors.statusWarning).isEqualTo(Color(0xFFF7C983))
        assertThat(DarkKmojiExtendedColors.statusError).isEqualTo(Color(0xFFF29C89))
        assertThat(DarkKmojiExtendedColors.cardApricot).isEqualTo(Color(0xFF362819))
        assertThat(DarkKmojiExtendedColors.cardSage).isEqualTo(Color(0xFF212C1B))
        assertThat(DarkKmojiExtendedColors.cardSand).isEqualTo(Color(0xFF2B241F))
        assertThat(DarkKmojiExtendedColors.heroTaupe).isEqualTo(Color(0xFF2D2623))
        assertThat(DarkKmojiExtendedColors.caramelAccent).isEqualTo(Color(0xFFF5BC70))

        assertThat(KmojiStickerBorderColors).hasSize(8)
        assertThat(KmojiStickerBorderColors.map { it.hex }).containsExactly(
            "#FFFFFF",
            "#111317",
            "#FFD43B",
            "#FF7597",
            "#3B82F6",
            "#22C55E",
            "#F97316",
            "#A855F7"
        ).inOrder()
        assertThat(KmojiStickerBorderColors.map { it.name }).containsExactly(
            "Trắng",
            "Đen",
            "Vàng chanh",
            "Hồng phấn",
            "Xanh dương",
            "Xanh lá",
            "Cam",
            "Tím"
        ).inOrder()

        assertThat(KmojiStudioFonts.options).hasSize(4)
        assertThat(KmojiStudioFonts.options.map { it.fontResId }).containsExactly(
            R.font.be_vietnam_pro_bold,
            R.font.baloo2_extrabold,
            R.font.bangers_regular,
            R.font.jetbrains_mono_bold
        ).inOrder()
    }

    @Test
    fun kmojiThemeProvidesDarkAndLightExtendedColors() {
        var resolvedLight: KmojiExtendedColors? = null
        var resolvedDark: KmojiExtendedColors? = null

        composeTestRule.setContent {
            KmojiTheme(darkTheme = false) {
                resolvedLight = KmojiTheme.colors
            }
            KmojiTheme(darkTheme = true) {
                resolvedDark = KmojiTheme.colors
            }
        }

        composeTestRule.waitForIdle()
        assertThat(resolvedLight).isEqualTo(LightKmojiExtendedColors)
        assertThat(resolvedDark).isEqualTo(DarkKmojiExtendedColors)
    }

    @Test
    fun loadingStateRendersFourPlaceholderCards() {
        composeTestRule.setContent {
            KmojiTheme(darkTheme = false) {
                KmojiLoadingState(cardCount = 4)
            }
        }

        composeTestRule.onNodeWithTag("kmoji_loading_state").assertIsDisplayed()
        for (index in 0 until 4) {
            composeTestRule.onNodeWithTag("kmoji_loading_card_$index").assertIsDisplayed()
        }
    }

    @Test
    fun emptyStateRendersMessageAndTriggersAction() {
        var actionCount = 0

        composeTestRule.setContent {
            KmojiTheme(darkTheme = false) {
                KmojiEmptyState(
                    title = "Không có bộ sticker phù hợp",
                    message = "Thử đổi từ khóa hoặc xóa bộ lọc hiện tại.",
                    actionLabel = "Xóa bộ lọc",
                    onAction = { actionCount += 1 }
                )
            }
        }

        composeTestRule.onNodeWithText("Không có bộ sticker phù hợp").assertIsDisplayed()
        composeTestRule.onNodeWithText("Xóa bộ lọc").assertIsDisplayed().performClick()
        assertThat(actionCount).isEqualTo(1)
    }

    @Test
    fun errorStateRendersAndRetryButtonTriggersCallback() {
        var retryCount = 0

        composeTestRule.setContent {
            KmojiTheme(darkTheme = true) {
                KmojiErrorState(
                    title = "Không tải được kho sticker",
                    message = "Máy chủ phản hồi lỗi tạm thời.",
                    onRetry = { retryCount += 1 }
                )
            }
        }

        composeTestRule.onNodeWithText("Không tải được kho sticker").assertIsDisplayed()
        composeTestRule.onNodeWithText("Thử lại").assertIsDisplayed().performClick()
        assertThat(retryCount).isEqualTo(1)
    }

    @Test
    fun offlineStateAndBannerRenderAndTriggerRetry() {
        var bannerRetryCount = 0
        var fullRetryCount = 0

        composeTestRule.setContent {
            KmojiTheme(darkTheme = true) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    KmojiOfflineBanner(onRetry = { bannerRetryCount += 1 })
                    KmojiOfflineState(
                        message = "Kiểm tra Wi-Fi hoặc dữ liệu di động để tải thêm bộ mới.",
                        retryLabel = "Kết nối lại",
                        onRetry = { fullRetryCount += 1 }
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Đang xem ngoại tuyến").assertIsDisplayed()
        composeTestRule.onNodeWithText("Thử lại").assertIsDisplayed().performClick()
        assertThat(bannerRetryCount).isEqualTo(1)

        composeTestRule.onNodeWithText("Không có kết nối mạng").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kết nối lại").assertIsDisplayed().performClick()
        assertThat(fullRetryCount).isEqualTo(1)
    }

    @Test
    fun catalogPackCardRendersMetadataStatesAndCallbacks() {
        var cardClicks = 0
        var actionClicks = 0
        val basePack = CatalogPackUiModel(
            packId = "kmoji_vn_daily",
            title = "Biểu Cảm Hằng Ngày",
            category = "Đời sống",
            author = "Kmoji Team",
            license = "CC-BY-4.0",
            stickerCount = 16,
            sizeText = "1.2 MB",
            previewModels = listOf(null, null, null, null),
            downloadState = PackDownloadUiState.NotDownloaded
        )

        composeTestRule.setContent {
            KmojiTheme(darkTheme = false) {
                CatalogPackCard(
                    pack = basePack,
                    onCardClick = { cardClicks += 1 },
                    onActionClick = { actionClicks += 1 }
                )
            }
        }

        composeTestRule.onNodeWithText("Biểu Cảm Hằng Ngày").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("16 sticker - 1.2 MB").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tải về").assertIsDisplayed().performClick()
        assertThat(cardClicks).isEqualTo(1)
        assertThat(actionClicks).isEqualTo(1)
    }

    @Test
    fun catalogPackCardRendersDownloadingDownloadedAndUpdateLabels() {
        val basePack = CatalogPackUiModel(
            packId = "kmoji_fluent",
            title = "Fluent Reactions",
            category = "Biểu cảm",
            author = "Microsoft Fluent",
            license = "MIT",
            stickerCount = 14,
            sizeText = "0.9 MB",
            previewModels = emptyList()
        )
        var currentState: PackDownloadUiState by mutableStateOf(
            PackDownloadUiState.Downloading(45)
        )

        composeTestRule.setContent {
            KmojiTheme(darkTheme = true) {
                CatalogPackCard(
                    pack = basePack.copy(downloadState = currentState),
                    onCardClick = { },
                    onActionClick = { }
                )
            }
        }

        composeTestRule.onNodeWithText("Đang tải 45%").assertIsDisplayed()

        composeTestRule.runOnIdle {
            currentState = PackDownloadUiState.Downloaded
        }
        composeTestRule.onNodeWithText("Đã tải").assertIsDisplayed()

        composeTestRule.runOnIdle {
            currentState = PackDownloadUiState.UpdateAvailable
        }
        composeTestRule.onNodeWithText("Cập nhật").assertIsDisplayed()
    }

    @Test
    fun imageLoaderFactoryCreatesConfiguredLoaderAndNullStickerRendersSafely() {
        val context = RuntimeEnvironment.getApplication()
        val loader = KmojiImageLoaderFactory.create(context)
        try {
            assertThat(loader.memoryCache).isNotNull()
            assertThat(loader.diskCache).isNotNull()
            assertThat(loader.diskCache?.maxSize)
                .isEqualTo(KmojiImageLoaderFactory.DISK_CACHE_MAX_BYTES)
        } finally {
            loader.shutdown()
        }

        composeTestRule.setContent {
            KmojiTheme(darkTheme = false) {
                StickerAsyncImage(
                    model = null,
                    contentDescription = "Sticker trống"
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Sticker trống").assertIsDisplayed()
    }
}
