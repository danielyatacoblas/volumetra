package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.sqrt

/**
 * Immutable 3D vector. Positions are in meters; directions are unitless.
 */
data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec3): Vec3 = Vec3(x + o.x, y + o.y, z + o.z)

    operator fun minus(o: Vec3): Vec3 = Vec3(x - o.x, y - o.y, z - o.z)

    operator fun times(s: Double): Vec3 = Vec3(x * s, y * s, z * s)

    operator fun div(s: Double): Vec3 = Vec3(x / s, y / s, z / s)

    operator fun unaryMinus(): Vec3 = Vec3(-x, -y, -z)

    /** Dot product. */
    infix fun dot(o: Vec3): Double = x * o.x + y * o.y + z * o.z

    /** Right-handed cross product. */
    infix fun cross(o: Vec3): Vec3 = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)

    /** Euclidean length. */
    fun norm(): Double = sqrt(x * x + y * y + z * z)

    /** Unit vector with the same direction, or [ZERO] when the length is ~0. */
    fun normalized(): Vec3 {
        val n = norm()
        return if (n < EPS) ZERO else Vec3(x / n, y / n, z / n)
    }

    /** Euclidean distance to [o]. */
    fun distanceTo(o: Vec3): Double = (this - o).norm()

    companion object {
        private const val EPS = 1e-15

        /** Origin / null vector. */
        val ZERO: Vec3 = Vec3(0.0, 0.0, 0.0)

        /** World up in the ARCore frame (+Y, opposite to gravity). */
        val UP: Vec3 = Vec3(0.0, 1.0, 0.0)
    }
}

/**
 * Immutable 2D vector, used for in-plane coordinates and image points.
 */
data class Vec2(val x: Double, val y: Double) {
    operator fun plus(o: Vec2): Vec2 = Vec2(x + o.x, y + o.y)

    operator fun minus(o: Vec2): Vec2 = Vec2(x - o.x, y - o.y)

    operator fun times(s: Double): Vec2 = Vec2(x * s, y * s)

    operator fun div(s: Double): Vec2 = Vec2(x / s, y / s)

    operator fun unaryMinus(): Vec2 = Vec2(-x, -y)

    /** Dot product. */
    infix fun dot(o: Vec2): Double = x * o.x + y * o.y

    /** Z component of the 3D cross product; > 0 when [o] is counter-clockwise from this. */
    infix fun cross(o: Vec2): Double = x * o.y - y * o.x

    /** Euclidean length. */
    fun norm(): Double = sqrt(x * x + y * y)

    /** Unit vector with the same direction, or the zero vector when the length is ~0. */
    fun normalized(): Vec2 {
        val n = norm()
        return if (n < 1e-15) Vec2(0.0, 0.0) else Vec2(x / n, y / n)
    }

    /** Euclidean distance to [o]. */
    fun distanceTo(o: Vec2): Double = (this - o).norm()
}
