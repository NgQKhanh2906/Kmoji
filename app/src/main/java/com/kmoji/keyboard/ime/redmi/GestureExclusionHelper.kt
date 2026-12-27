package com.kmoji.keyboard.ime.redmi

import android.graphics.Rect
import android.os.Build
import android.view.View
import androidx.core.view.ViewCompat
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Applies left/right edge system gesture exclusion rectangles on API 29+ (`Build.VERSION_CODES.Q`)
 * while strictly respecting Android's 200dp per-edge height cap.
 */
object GestureExclusionHelper {

    const val MAX_EXCLUSION_HEIGHT_DP = 200
    const val DEFAULT_EDGE_WIDTH_DP = 24

    fun computeExclusionRects(
        viewWidthPx: Int,
        viewHeightPx: Int,
        density: Float,
        edgeWidthDp: Int = DEFAULT_EDGE_WIDTH_DP,
        maxHeightDp: Int = MAX_EXCLUSION_HEIGHT_DP
    ): List<Rect> {
        if (viewWidthPx <= 0 || viewHeightPx <= 0) {
            return emptyList()
        }
        val safeDensity = density.takeIf { it > 0f } ?: 1f
        val clampedMaxHeightDp = maxHeightDp.coerceIn(0, MAX_EXCLUSION_HEIGHT_DP)
        val clampedHeightPx = min(
            viewHeightPx,
            (clampedMaxHeightDp * safeDensity).roundToInt()
        ).coerceAtLeast(0)
        val edgeWidthPx = min(
            viewWidthPx / 2,
            (edgeWidthDp.coerceAtLeast(0) * safeDensity).roundToInt()
        ).coerceAtLeast(0)

        if (clampedHeightPx == 0 || edgeWidthPx == 0) {
            return emptyList()
        }

        val topPx = (viewHeightPx - clampedHeightPx) / 2
        val bottomPx = topPx + clampedHeightPx
        val leftRect = Rect(0, topPx, edgeWidthPx, bottomPx)
        val rightRect = Rect(viewWidthPx - edgeWidthPx, topPx, viewWidthPx, bottomPx)
        return listOf(leftRect, rightRect)
    }

    fun applyToView(
        view: View,
        edgeWidthDp: Int = DEFAULT_EDGE_WIDTH_DP,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): List<Rect> {
        if (sdkInt < Build.VERSION_CODES.Q) {
            return emptyList()
        }
        val density = view.resources.displayMetrics.density
        val rects = computeExclusionRects(
            viewWidthPx = view.width,
            viewHeightPx = view.height,
            density = density,
            edgeWidthDp = edgeWidthDp
        )
        ViewCompat.setSystemGestureExclusionRects(view, rects)
        return rects
    }

    fun clearFromView(
        view: View,
        sdkInt: Int = Build.VERSION.SDK_INT
    ) {
        if (sdkInt < Build.VERSION_CODES.Q) {
            return
        }
        ViewCompat.setSystemGestureExclusionRects(view, emptyList())
    }
}
