package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Integer pixel rectangle; [right] and [bottom] are exclusive.
 */
data class PixelRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left

    val height: Int get() = bottom - top

    /** True when the rectangle covers no pixel. */
    val isEmpty: Boolean get() = width <= 0 || height <= 0

    /** True when pixel (x, y) lies inside. */
    fun contains(x: Int, y: Int): Boolean = x >= left && x < right && y >= top && y < bottom

    /** Intersection with the image [0, width) x [0, height). */
    fun clampTo(width: Int, height: Int): PixelRect = PixelRect(
        left.coerceIn(0, width),
        top.coerceIn(0, height),
        right.coerceIn(0, width),
        bottom.coerceIn(0, height)
    )

    companion object {
        /** Rectangle [cx - halfW, cx + halfW) x [cy - halfH, cy + halfH). */
        fun centered(cx: Int, cy: Int, halfW: Int, halfH: Int): PixelRect =
            PixelRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
    }
}

/**
 * Rectangle in normalized image coordinates (0..1, origin top-left), e.g. a detector box.
 */
data class NormalizedRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    /** Smallest pixel rectangle covering this one, clamped to the image. */
    fun toPixels(width: Int, height: Int): PixelRect = PixelRect(
        floor(left.toDouble() * width).toInt(),
        floor(top.toDouble() * height).toInt(),
        ceil(right.toDouble() * width).toInt(),
        ceil(bottom.toDouble() * height).toInt()
    ).clampTo(width, height)
}
