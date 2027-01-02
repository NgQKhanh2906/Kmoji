package com.kmoji.keyboard.ime.redmi

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.kmoji.keyboard.data.local.KmojiPreferences
import kotlin.math.max
import kotlin.math.roundToInt

data class ImeInsetsSpec(
    val bottomInsetPx: Int,
    val bottomInsetDp: Int,
    val horizontalPaddingPx: Int,
    val horizontalPaddingDp: Int
)

/**
 * Computes dynamic bottom navigation-bar insets and horizontal padding safe across API 24..35,
 * covering both HyperOS gesture navigation and 3-button navigation bars.
 */
object HyperOsInsetsHelper {

    fun calculateInsets(
        navigationBarBottomPx: Int,
        horizontalMarginDp: Int,
        density: Float,
        navigationBarHorizontalPx: Int = 0
    ): ImeInsetsSpec {
        val safeDensity = density.takeIf { it > 0f } ?: 1f
        val safeBottomPx = navigationBarBottomPx.coerceAtLeast(0)
        val clampedMarginDp = horizontalMarginDp.coerceIn(
            KmojiPreferences.MIN_HORIZONTAL_MARGIN_DP,
            KmojiPreferences.MAX_HORIZONTAL_MARGIN_DP
        )
        val configuredHorizontalPx = dpToPx(clampedMarginDp, safeDensity)
        val resolvedHorizontalPx = max(configuredHorizontalPx, navigationBarHorizontalPx.coerceAtLeast(0))

        return ImeInsetsSpec(
            bottomInsetPx = safeBottomPx,
            bottomInsetDp = pxToDp(safeBottomPx, safeDensity),
            horizontalPaddingPx = resolvedHorizontalPx,
            horizontalPaddingDp = pxToDp(resolvedHorizontalPx, safeDensity)
        )
    }

    fun extractInsets(
        insets: WindowInsetsCompat,
        horizontalMarginDp: Int,
        density: Float
    ): ImeInsetsSpec {
        val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
        return calculateInsets(
            navigationBarBottomPx = navBars.bottom,
            horizontalMarginDp = horizontalMarginDp,
            density = density,
            navigationBarHorizontalPx = max(navBars.left, navBars.right)
        )
    }

    fun attachInsetsListener(
        view: View,
        horizontalMarginDpProvider: () -> Int,
        onInsetsChanged: (ImeInsetsSpec) -> Unit
    ) {
        ViewCompat.setOnApplyWindowInsetsListener(view) { targetView, windowInsets ->
            val density = targetView.resources.displayMetrics.density
            val spec = extractInsets(
                insets = windowInsets,
                horizontalMarginDp = horizontalMarginDpProvider(),
                density = density
            )
            onInsetsChanged(spec)
            windowInsets
        }
        ViewCompat.requestApplyInsets(view)
    }

    fun detachInsetsListener(view: View) {
        ViewCompat.setOnApplyWindowInsetsListener(view, null)
    }

    fun dpToPx(dp: Int, density: Float): Int {
        val safeDensity = density.takeIf { it > 0f } ?: 1f
        return (dp * safeDensity).roundToInt().coerceAtLeast(0)
    }

    fun pxToDp(px: Int, density: Float): Int {
        val safeDensity = density.takeIf { it > 0f } ?: 1f
        return (px.coerceAtLeast(0) / safeDensity).roundToInt()
    }
}
