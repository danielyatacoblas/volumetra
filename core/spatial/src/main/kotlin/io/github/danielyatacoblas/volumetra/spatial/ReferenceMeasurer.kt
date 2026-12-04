package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min

/**
 * ISO/IEC 7810 ID-1 card (bank card) size, used as a metric reference.
 */
object ReferenceCard {
    const val ID1_WIDTH_MM = 85.60
    const val ID1_HEIGHT_MM = 53.98
}

/**
 * Size of one rectangular box face in meters.
 */
data class FaceSize(val longM: Double, val shortM: Double)

/**
 * Fallback measurement without depth: a reference card lying on the same plane as a box face.
 */
object ReferenceMeasurer {
    /**
     * Measures a face from image points. [cardCornersPx] are TL, TR, BR, BL of the card, mapped to
     * the ID-1 rectangle in mm; [faceCornersPx] are the 4 face corners in any order around the quad.
     * Each side is the average of the two opposite edges. Null when the input is degenerate.
     */
    fun measureFace(cardCornersPx: List<Vec2>, faceCornersPx: List<Vec2>): FaceSize? {
        if (cardCornersPx.size != 4 || faceCornersPx.size != 4) return null
        val cardMm = listOf(
            Vec2(0.0, 0.0),
            Vec2(ReferenceCard.ID1_WIDTH_MM, 0.0),
            Vec2(ReferenceCard.ID1_WIDTH_MM, ReferenceCard.ID1_HEIGHT_MM),
            Vec2(0.0, ReferenceCard.ID1_HEIGHT_MM)
        )
        val h = Homography.fromCorrespondences(cardCornersPx, cardMm) ?: return null
        val mapped = faceCornersPx.map { h.map(it) }
        if (mapped.any { !it.x.isFinite() || !it.y.isFinite() }) return null
        val cx = mapped.sumOf { it.x } / 4.0
        val cy = mapped.sumOf { it.y } / 4.0
        val ordered = mapped.sortedBy { atan2(it.y - cy, it.x - cx) }
        val edges = DoubleArray(4) { ordered[it].distanceTo(ordered[(it + 1) % 4]) }
        val sideA = (edges[0] + edges[2]) / 2.0 / 1000.0
        val sideB = (edges[1] + edges[3]) / 2.0 / 1000.0
        if (min(sideA, sideB) <= 0.0) return null
        return FaceSize(max(sideA, sideB), min(sideA, sideB))
    }

    /**
     * Combines a top face and a side face. The side edge that differs most from both top edges is
     * the height; length and width come from the top face.
     */
    fun combine(top: FaceSize, side: FaceSize): BoxDimensions {
        fun mismatch(e: Double): Double = min(abs(e - top.longM), abs(e - top.shortM))
        val height = if (mismatch(side.longM) >= mismatch(side.shortM)) side.longM else side.shortM
        return BoxDimensions(top.longM, top.shortM, height)
    }
}
