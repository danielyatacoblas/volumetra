package io.github.danielyatacoblas.volumetra.spatial

/**
 * Manual measurement from hit-tested taps: three consecutive base corners plus a ray aimed at the
 * top of the box.
 */
object PlaneTapMeasurer {
    private const val MIN_EDGE_M = 1e-3
    private const val PARALLEL_EPS = 1e-9

    /**
     * Dimensions from base corners [a], [b], [c] (edges AB and BC), projected onto [ground].
     * Height is taken from [topRay] over the vertical through [c] (see [heightFromRay]); when
     * [topRay] is null the height is 0. Null when an edge is degenerate or the ray gives no height.
     */
    fun fromCorners(a: Vec3, b: Vec3, c: Vec3, topRay: Ray?, ground: Plane): BoxDimensions? {
        val unit = ground.normalized()
        val plane = if (unit.normal.y < 0.0) unit.flipped() else unit
        val pa = plane.project(a)
        val pb = plane.project(b)
        val pc = plane.project(c)
        val ab = pa.distanceTo(pb)
        val bc = pb.distanceTo(pc)
        if (ab < MIN_EDGE_M || bc < MIN_EDGE_M) return null
        val height = if (topRay == null) 0.0 else heightFromRay(pc, topRay, plane.normal) ?: return null
        return BoxDimensions(ab, bc, height)
    }

    /**
     * Height above [base] of the point on the vertical line base + s * up that is closest to [ray]
     * (closest points between two lines). Null when the ray is parallel to the vertical, when the
     * closest point is behind the ray origin, or when the height is negative.
     */
    fun heightFromRay(base: Vec3, ray: Ray, up: Vec3 = Vec3.UP): Double? {
        val u = up.normalized()
        if (u == Vec3.ZERO) return null
        val d = ray.direction
        val w0 = base - ray.origin
        val b = u dot d
        val denom = 1.0 - b * b
        if (denom < PARALLEL_EPS) return null
        val du = u dot w0
        val e = d dot w0
        val s = (b * e - du) / denom
        val t = (e - b * du) / denom
        if (t < 0.0 || s < 0.0) return null
        return s
    }

    /** Ground hit of the ray through pixel (u, v); null when the ray misses the plane. */
    fun rayHitGround(u: Double, v: Double, k: Intrinsics, cameraToWorld: Pose, ground: Plane): Vec3? =
        ground.intersect(CameraModel.pixelRay(u, v, k, cameraToWorld))
}
