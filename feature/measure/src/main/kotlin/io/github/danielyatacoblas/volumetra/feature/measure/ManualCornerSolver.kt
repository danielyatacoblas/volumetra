package io.github.danielyatacoblas.volumetra.feature.measure

import io.github.danielyatacoblas.volumetra.spatial.BoxDimensions
import io.github.danielyatacoblas.volumetra.spatial.CameraModel
import io.github.danielyatacoblas.volumetra.spatial.PlaneTapMeasurer
import io.github.danielyatacoblas.volumetra.spatial.Ray
import io.github.danielyatacoblas.volumetra.spatial.Vec2
import io.github.danielyatacoblas.volumetra.spatial.Vec3

/**
 * Manual measurement on a frozen AR frame (used when detection or depth fails):
 * 3 taps on consecutive base corners + 1 tap on the top edge above the third corner.
 * Taps are in normalized view coordinates.
 */
object ManualCornerSolver {
    const val TAPS_NEEDED = 4

    /** Ray through a normalized view point, or null if the view→image map is singular. */
    fun rayFor(viewPoint: Vec2, geometry: FrameGeometry): Ray? {
        val viewToImage = geometry.imageToView.inverse() ?: return null
        val (nx, ny) = viewToImage.map(viewPoint.x, viewPoint.y)
        val k = geometry.imageIntrinsics
        return CameraModel.pixelRay(nx * k.width, ny * k.height, k, geometry.cameraToWorld)
    }

    /** Base corner on the ground plane under a tap. */
    fun groundPoint(viewPoint: Vec2, geometry: FrameGeometry): Vec3? =
        rayFor(viewPoint, geometry)?.let { geometry.ground.intersect(it) }

    /** Dimensions from 3 base taps and an optional top tap; null while taps are missing or degenerate. */
    fun solve(taps: List<Vec2>, geometry: FrameGeometry): BoxDimensions? {
        if (taps.size < TAPS_NEEDED - 1) return null
        val a = groundPoint(taps[0], geometry) ?: return null
        val b = groundPoint(taps[1], geometry) ?: return null
        val c = groundPoint(taps[2], geometry) ?: return null
        val topRay = taps.getOrNull(TAPS_NEEDED - 1)?.let { rayFor(it, geometry) }
        return PlaneTapMeasurer.fromCorners(a, b, c, topRay, geometry.ground)
    }
}
