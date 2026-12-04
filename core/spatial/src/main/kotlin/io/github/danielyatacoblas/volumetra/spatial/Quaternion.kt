package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Rotation quaternion in Hamilton convention with ARCore component order (x, y, z, w).
 * [rotate] and [toRotationMatrix] assume a unit quaternion.
 */
data class Quaternion(val x: Double, val y: Double, val z: Double, val w: Double) {
    /** Euclidean norm of the 4 components. */
    fun norm(): Double = sqrt(x * x + y * y + z * z + w * w)

    /** Unit quaternion representing the same rotation. */
    fun normalized(): Quaternion {
        val n = norm()
        require(n > 0.0) { "Cannot normalize a zero quaternion" }
        return Quaternion(x / n, y / n, z / n, w / n)
    }

    /** Conjugate (equals the inverse for unit quaternions). */
    fun conjugate(): Quaternion = Quaternion(-x, -y, -z, w)

    /** Multiplicative inverse. */
    fun inverse(): Quaternion {
        val n2 = x * x + y * y + z * z + w * w
        require(n2 > 0.0) { "Cannot invert a zero quaternion" }
        return Quaternion(-x / n2, -y / n2, -z / n2, w / n2)
    }

    /** Hamilton product: (this * q).rotate(v) == this.rotate(q.rotate(v)). */
    operator fun times(q: Quaternion): Quaternion = Quaternion(
        w * q.x + x * q.w + y * q.z - z * q.y,
        w * q.y - x * q.z + y * q.w + z * q.x,
        w * q.z + x * q.y - y * q.x + z * q.w,
        w * q.w - x * q.x - y * q.y - z * q.z
    )

    /** Rotates [v] by this (unit) quaternion. */
    fun rotate(v: Vec3): Vec3 {
        val u = Vec3(x, y, z)
        val t = (u cross v) * 2.0
        return v + t * w + (u cross t)
    }

    /** Rotation angle in radians, in [0, PI]. */
    fun angle(): Double {
        val n = norm()
        if (n == 0.0) return 0.0
        return 2.0 * acos((abs(w) / n).coerceIn(-1.0, 1.0))
    }

    /** Row-major 3x3 rotation matrix (same layout as Android's getRotationMatrixFromVector). */
    fun toRotationMatrix(): DoubleArray = doubleArrayOf(
        1.0 - 2.0 * (y * y + z * z),
        2.0 * (x * y - z * w),
        2.0 * (x * z + y * w),
        2.0 * (x * y + z * w),
        1.0 - 2.0 * (x * x + z * z),
        2.0 * (y * z - x * w),
        2.0 * (x * z - y * w),
        2.0 * (y * z + x * w),
        1.0 - 2.0 * (x * x + y * y)
    )

    companion object {
        /** No rotation. */
        val IDENTITY: Quaternion = Quaternion(0.0, 0.0, 0.0, 1.0)

        /** Right-handed rotation of [angleRad] about [axis]; identity when the axis is zero. */
        fun fromAxisAngle(axis: Vec3, angleRad: Double): Quaternion {
            val n = axis.normalized()
            if (n == Vec3.ZERO) return IDENTITY
            val half = angleRad / 2.0
            val s = sin(half)
            return Quaternion(n.x * s, n.y * s, n.z * s, cos(half))
        }

        /** Unit quaternion from a row-major 3x3 rotation matrix (Shepperd's method). */
        fun fromRotationMatrix(m: DoubleArray): Quaternion {
            require(m.size >= 9) { "Rotation matrix needs 9 elements" }
            val trace = m[0] + m[4] + m[8]
            val q = if (trace > 0.0) {
                val s = sqrt(trace + 1.0) * 2.0
                Quaternion((m[7] - m[5]) / s, (m[2] - m[6]) / s, (m[3] - m[1]) / s, 0.25 * s)
            } else if (m[0] > m[4] && m[0] > m[8]) {
                val s = sqrt(1.0 + m[0] - m[4] - m[8]) * 2.0
                Quaternion(0.25 * s, (m[1] + m[3]) / s, (m[2] + m[6]) / s, (m[7] - m[5]) / s)
            } else if (m[4] > m[8]) {
                val s = sqrt(1.0 + m[4] - m[0] - m[8]) * 2.0
                Quaternion((m[1] + m[3]) / s, 0.25 * s, (m[5] + m[7]) / s, (m[2] - m[6]) / s)
            } else {
                val s = sqrt(1.0 + m[8] - m[0] - m[4]) * 2.0
                Quaternion((m[2] + m[6]) / s, (m[5] + m[7]) / s, 0.25 * s, (m[3] - m[1]) / s)
            }
            return q.normalized()
        }
    }
}
