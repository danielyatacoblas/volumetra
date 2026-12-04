package io.github.danielyatacoblas.volumetra.fixtures

import io.github.danielyatacoblas.volumetra.spatial.Quaternion
import io.github.danielyatacoblas.volumetra.spatial.Ray
import io.github.danielyatacoblas.volumetra.spatial.Vec3
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Axis-aligned box (in its own frame) resting on the floor. Local x spans [lengthM], local z spans
 * [widthM], local y goes from 0 to [heightM]; the box is rotated by [yawRad] about world +Y.
 */
data class SyntheticBox(
    val centerOnFloor: Vec3,
    val lengthM: Double,
    val widthM: Double,
    val heightM: Double,
    val yawRad: Double = 0.0
) {
    private val rotation: Quaternion = Quaternion.fromAxisAngle(Vec3.UP, yawRad)

    /** Center of the top face in world coordinates. */
    fun topCenter(): Vec3 = centerOnFloor + Vec3(0.0, heightM, 0.0)

    /** The 8 corners in world coordinates (bottom 4 first). */
    fun corners(): List<Vec3> {
        val out = ArrayList<Vec3>()
        for (y in listOf(0.0, heightM)) {
            for (sx in listOf(-1.0, 1.0)) {
                for (sz in listOf(-1.0, 1.0)) {
                    out.add(toWorld(Vec3(sx * lengthM / 2.0, y, sz * widthM / 2.0)))
                }
            }
        }
        return out
    }

    /** Box-local point to world. */
    fun toWorld(local: Vec3): Vec3 = rotation.rotate(local) + centerOnFloor

    /** Distance along [ray] to the first hit with the box (slab test), or null. */
    fun raycast(ray: Ray): Double? {
        val inv = rotation.inverse()
        val o = inv.rotate(ray.origin - centerOnFloor)
        val d = inv.rotate(ray.direction)
        val origin = doubleArrayOf(o.x, o.y, o.z)
        val dir = doubleArrayOf(d.x, d.y, d.z)
        val lo = doubleArrayOf(-lengthM / 2.0, 0.0, -widthM / 2.0)
        val hi = doubleArrayOf(lengthM / 2.0, heightM, widthM / 2.0)
        var tMin = Double.NEGATIVE_INFINITY
        var tMax = Double.POSITIVE_INFINITY
        for (i in 0 until 3) {
            if (abs(dir[i]) < 1e-15) {
                if (origin[i] < lo[i] || origin[i] > hi[i]) return null
            } else {
                val t1 = (lo[i] - origin[i]) / dir[i]
                val t2 = (hi[i] - origin[i]) / dir[i]
                tMin = max(tMin, min(t1, t2))
                tMax = min(tMax, max(t1, t2))
                if (tMin > tMax) return null
            }
        }
        return if (tMin >= 0.0) tMin else null
    }
}

/**
 * Infinite horizontal floor at [floorY] plus boxes, for ray casting synthetic depth.
 */
data class SyntheticScene(val floorY: Double = 0.0, val boxes: List<SyntheticBox> = emptyList()) {
    /** Distance along [ray] (unit direction) to the nearest hit: floor or any box; null on a miss. */
    fun raycast(ray: Ray): Double? {
        var best: Double? = null
        val dy = ray.direction.y
        if (dy < -1e-12) {
            val t = (floorY - ray.origin.y) / dy
            if (t > 0.0) best = t
        }
        for (box in boxes) {
            val t = box.raycast(ray) ?: continue
            val current = best
            if (current == null || t < current) best = t
        }
        return best
    }
}
