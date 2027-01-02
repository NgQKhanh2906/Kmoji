package com.kmoji.keyboard.features.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color

enum class OutlineColorPreset(val label: String, val colorArgb: Int) {
    WHITE("White", 0xFFFFFFFF.toInt()),
    BLACK("Black", 0xFF111111.toInt()),
    YELLOW("Yellow", 0xFFFFD600.toInt()),
    PINK("Pink", 0xFFFF4D8D.toInt()),
    BLUE("Blue", 0xFF2979FF.toInt()),
    GREEN("Green", 0xFF00C853.toInt()),
    ORANGE("Orange", 0xFFFF6D00.toInt()),
    PURPLE("Purple", 0xFF9C27B0.toInt())
}

object StickerOutlineRenderer {
    const val MIN_OUTLINE_PX = 0
    const val MAX_OUTLINE_PX = 24
    const val DEFAULT_OUTLINE_PX = 10

    private const val ALPHA_THRESHOLD = 16

    private data class OutlineGrid(val srcW: Int, val srcH: Int, val pad: Int) {
        val outW: Int get() = srcW + 2 * pad
        val outH: Int get() = srcH + 2 * pad
    }

    fun clampWidth(widthPx: Int): Int = widthPx.coerceIn(MIN_OUTLINE_PX, MAX_OUTLINE_PX)

    fun renderOutline(
        source: Bitmap,
        outlineWidthPx: Int = DEFAULT_OUTLINE_PX,
        outlineColorArgb: Int = OutlineColorPreset.WHITE.colorArgb
    ): Bitmap {
        require(!source.isRecycled && source.width > 0 && source.height > 0) {
            "Source bitmap must be valid and not recycled"
        }

        val pad = clampWidth(outlineWidthPx)
        val grid = OutlineGrid(source.width, source.height, pad)
        val output = Bitmap.createBitmap(grid.outW, grid.outH, Bitmap.Config.ARGB_8888)
        output.eraseColor(Color.TRANSPARENT)

        if (pad > 0) {
            val srcPixels = readArgbPixels(source)
            val colDistances = buildColumnDistances(srcPixels, grid)
            val outlinePixels = fillOutlinePixels(colDistances, grid, outlineColorArgb)
            output.setPixels(outlinePixels, 0, grid.outW, 0, 0, grid.outW, grid.outH)
        }

        Canvas(output).drawBitmap(source, pad.toFloat(), pad.toFloat(), null)
        return output
    }

    private fun readArgbPixels(source: Bitmap): IntArray {
        val pixels = IntArray(source.width * source.height)
        if (source.config == Bitmap.Config.ARGB_8888) {
            source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
        } else {
            val temp = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            try {
                Canvas(temp).drawBitmap(source, 0f, 0f, null)
                temp.getPixels(pixels, 0, temp.width, 0, 0, temp.width, temp.height)
            } finally {
                temp.recycle()
            }
        }
        return pixels
    }

    private fun buildColumnDistances(srcPixels: IntArray, grid: OutlineGrid): IntArray {
        val inf = grid.pad + 1
        val colDist = IntArray(grid.outW * grid.outH) { inf }
        for (sx in 0 until grid.srcW) {
            val ox = grid.pad + sx
            var dist = inf
            for (oy in 0 until grid.outH) {
                val isForeground = oy in grid.pad until (grid.pad + grid.srcH) &&
                    Color.alpha(srcPixels[(oy - grid.pad) * grid.srcW + sx]) >= ALPHA_THRESHOLD
                dist = if (isForeground) 0 else minOf(inf, dist + 1)
                colDist[oy * grid.outW + ox] = dist
            }
            for (oy in grid.outH - 2 downTo 0) {
                val candidate = colDist[(oy + 1) * grid.outW + ox] + 1
                val index = oy * grid.outW + ox
                if (candidate < colDist[index]) {
                    colDist[index] = candidate
                }
            }
        }
        return colDist
    }

    private fun fillOutlinePixels(colDist: IntArray, grid: OutlineGrid, colorArgb: Int): IntArray {
        val outPixels = IntArray(grid.outW * grid.outH)
        for (oy in 0 until grid.outH) {
            val rowOffset = oy * grid.outW
            if (!rowHasCandidate(colDist, rowOffset, grid)) continue
            for (ox in 0 until grid.outW) {
                if (isWithinRadius(colDist, rowOffset, ox, grid)) {
                    outPixels[rowOffset + ox] = colorArgb
                }
            }
        }
        return outPixels
    }

    private fun rowHasCandidate(colDist: IntArray, rowOffset: Int, grid: OutlineGrid): Boolean {
        val endX = grid.pad + grid.srcW
        for (ox in grid.pad until endX) {
            if (colDist[rowOffset + ox] <= grid.pad) return true
        }
        return false
    }

    private fun isWithinRadius(colDist: IntArray, rowOffset: Int, ox: Int, grid: OutlineGrid): Boolean {
        val radiusSq = grid.pad * grid.pad
        val startX = maxOf(grid.pad, ox - grid.pad)
        val endX = minOf(grid.pad + grid.srcW - 1, ox + grid.pad)
        for (nx in startX..endX) {
            val dy = colDist[rowOffset + nx]
            if (dy > grid.pad) continue
            val dx = ox - nx
            if (dx * dx + dy * dy <= radiusSq) return true
        }
        return false
    }
}
