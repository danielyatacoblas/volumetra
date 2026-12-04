package io.github.danielyatacoblas.volumetra.inference

import kotlin.math.sqrt

/**
 * Picks the detection best suited as "the box to measure".
 *
 * Rank = score x centerness x size weight. Boxes covering < [MIN_AREA] or > [MAX_AREA] of the frame
 * (after clamping to 0..1) and NaN scores are ignored.
 */
object DetectionSelector {
    /** Minimum box area as a fraction of the frame. */
    const val MIN_AREA = 0.01f

    /** Maximum box area as a fraction of the frame. */
    const val MAX_AREA = 0.95f

    /** Centerness drop at a frame corner: weight goes from 1 (center) to 1 - this (corner). */
    private const val CENTER_PENALTY = 0.6f

    /** Area from which the size weight is 1; smaller boxes get down to 0.5. */
    private const val FULL_SIZE_AREA = 0.1f

    private val MAX_CENTER_DISTANCE = sqrt(0.5f)

    /** Returns the best target, or null if no detection passes the size filter. */
    fun pickTarget(detections: List<Detection>, preferCenter: Boolean = true): Detection? =
        detections.filter { isUsable(it) }.maxByOrNull { rank(it, preferCenter) }

    /** Ranking value used by [pickTarget]; higher is better. */
    fun rank(detection: Detection, preferCenter: Boolean = true): Float {
        val box = detection.box.clamp()
        val sizeWeight = 0.5f + 0.5f * minOf(1f, box.area / FULL_SIZE_AREA)
        val centerWeight = if (preferCenter) {
            val dx = box.centerX - 0.5f
            val dy = box.centerY - 0.5f
            val distance = sqrt(dx * dx + dy * dy) / MAX_CENTER_DISTANCE
            1f - CENTER_PENALTY * distance.coerceIn(0f, 1f)
        } else {
            1f
        }
        return detection.score * centerWeight * sizeWeight
    }

    private fun isUsable(detection: Detection): Boolean {
        if (detection.score.isNaN()) return false
        val area = detection.box.clamp().area
        return area >= MIN_AREA && area <= MAX_AREA
    }
}
