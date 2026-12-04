package io.github.danielyatacoblas.volumetra.inference

/** Axis-aligned box normalized 0..1 in SOURCE image coordinates. */
data class BoxF(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    /** Area, 0 for empty or inverted boxes. */
    val area: Float get() = if (width > 0f && height > 0f) width * height else 0f
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    /** Intersection over union; 0 when disjoint or degenerate. */
    fun iou(other: BoxF): Float {
        val iw = minOf(right, other.right) - maxOf(left, other.left)
        val ih = minOf(bottom, other.bottom) - maxOf(top, other.top)
        if (iw <= 0f || ih <= 0f) return 0f
        val inter = iw * ih
        val union = area + other.area - inter
        return if (union > 0f) inter / union else 0f
    }

    /** Copy with every edge clamped to 0..1. */
    fun clamp(): BoxF = BoxF(
        left.coerceIn(0f, 1f),
        top.coerceIn(0f, 1f),
        right.coerceIn(0f, 1f),
        bottom.coerceIn(0f, 1f)
    )
}
