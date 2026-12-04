package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.abs

/**
 * Half-line from [origin]; [direction] is normalized on construction (must be non-zero).
 * Behaves like a data class (equals, hashCode, copy, componentN).
 */
class Ray(val origin: Vec3, direction: Vec3) {
    /** Unit direction. */
    val direction: Vec3 = direction.normalized()

    init {
        require(this.direction != Vec3.ZERO) { "Ray direction must be non-zero" }
    }

    /** Point at distance [t] along the ray. */
    fun pointAt(t: Double): Vec3 = origin + direction * t

    operator fun component1(): Vec3 = origin

    operator fun component2(): Vec3 = direction

    fun copy(origin: Vec3 = this.origin, direction: Vec3 = this.direction): Ray = Ray(origin, direction)

    override fun equals(other: Any?): Boolean = other is Ray && other.origin == origin && other.direction == direction

    override fun hashCode(): Int = 31 * origin.hashCode() + direction.hashCode()

    override fun toString(): String = "Ray(origin=$origin, direction=$direction)"
}

/**
 * Plane of points p with normal . p + d = 0. [normal] is expected to be unit length
 * (use [fromPointNormal] or [normalized] to guarantee it).
 */
data class Plane(val normal: Vec3, val d: Double) {
    init {
        require(normal != Vec3.ZERO) { "Plane normal must be non-zero" }
    }

    /** Signed distance of [p] (positive on the normal side). */
    fun signedDistance(p: Vec3): Double = (normal dot p) + d

    /** Orthogonal projection of [p] onto the plane. */
    fun project(p: Vec3): Vec3 = p - normal * signedDistance(p)

    /** Hit point of [ray]; null when parallel or when the plane is behind the ray origin. */
    fun intersect(ray: Ray): Vec3? {
        val denom = normal dot ray.direction
        if (abs(denom) < PARALLEL_EPS) return null
        val t = -signedDistance(ray.origin) / denom
        if (t < 0.0) return null
        return ray.pointAt(t)
    }

    /** Same plane with a unit normal. */
    fun normalized(): Plane {
        val len = normal.norm()
        return Plane(normal / len, d / len)
    }

    /** Same plane with the opposite normal. */
    fun flipped(): Plane = Plane(-normal, -d)

    /** Point of the plane closest to the world origin (assumes a unit normal). */
    fun closestPointToOrigin(): Vec3 = normal * -d

    companion object {
        private const val PARALLEL_EPS = 1e-12

        /** Plane through [point] with the (normalized) [normal]. */
        fun fromPointNormal(point: Vec3, normal: Vec3): Plane {
            val n = normal.normalized()
            return Plane(n, -(n dot point))
        }

        /** Horizontal plane y = [height] with normal [Vec3.UP]. */
        fun horizontalAt(height: Double): Plane = Plane(Vec3.UP, -height)
    }
}
