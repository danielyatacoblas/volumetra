package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.random.Random

/**
 * Result of a plane fit: the plane, how many points lie within the inlier threshold, and that
 * count as a fraction of all input points.
 */
data class PlaneFit(val plane: Plane, val inlierCount: Int, val inlierRatio: Double)

/**
 * Plane estimation: total least squares and a ground-specific RANSAC.
 */
object PlaneFitter {
    private const val MAX_PLANES = 4
    private const val REFINE_PASSES = 3

    /**
     * Total least-squares plane (normal = smallest eigenvector of the covariance).
     * Null for fewer than 3 points or (near) collinear input. The normal sign is arbitrary.
     */
    fun fitLeastSquares(points: List<Vec3>): Plane? {
        if (points.size < 3) return null
        var cx = 0.0
        var cy = 0.0
        var cz = 0.0
        for (p in points) {
            cx += p.x
            cy += p.y
            cz += p.z
        }
        val n = points.size.toDouble()
        val c = Vec3(cx / n, cy / n, cz / n)
        var sxx = 0.0
        var sxy = 0.0
        var sxz = 0.0
        var syy = 0.0
        var syz = 0.0
        var szz = 0.0
        for (p in points) {
            val dx = p.x - c.x
            val dy = p.y - c.y
            val dz = p.z - c.z
            sxx += dx * dx
            sxy += dx * dy
            sxz += dx * dz
            syy += dy * dy
            syz += dy * dz
            szz += dz * dz
        }
        val eig = SymmetricEigen3.of(doubleArrayOf(sxx, sxy, sxz, sxy, syy, syz, sxz, syz, szz))
        val largest = eig.values[2]
        if (largest <= 0.0 || eig.values[1] <= 1e-12 * largest) return null
        val normal = eig.vectors[0]
        if (normal == Vec3.ZERO) return null
        return Plane.fromPointNormal(c, normal)
    }

    /**
     * Finds the ground plane with a sequential RANSAC over near-horizontal planes.
     *
     * Each round keeps the best-supported plane whose normal is within [maxTiltDeg] of [up],
     * refines it by least squares on its inliers and removes those inliers. Rounds stop when the
     * best plane has less than [minSupportRatio] of all points. Because the top face of a box is
     * also horizontal, the LOWEST accepted plane along [up] (evaluated on the vertical line through
     * the cloud centroid) is returned. The normal is oriented so normal . up > 0.
     */
    fun fitGround(
        points: List<Vec3>,
        up: Vec3 = Vec3.UP,
        iterations: Int = 200,
        inlierThresholdM: Double = 0.01,
        maxTiltDeg: Double = 10.0,
        minSupportRatio: Double = 0.1,
        random: Random = Random(42)
    ): PlaneFit? {
        if (points.size < 3) return null
        val upN = up.normalized()
        if (upN == Vec3.ZERO) return null
        val cosTilt = cos(Math.toRadians(maxTiltDeg))
        val total = points.size
        val minSupport = max(3, ceil(minSupportRatio * total).toInt())
        val reference = centroid(points)
        val available = BooleanArray(total) { true }
        val accepted = ArrayList<Plane>()

        for (round in 0 until MAX_PLANES) {
            val avail = (0 until total).filter { available[it] }.toIntArray()
            if (avail.size < minSupport) break
            var bestPlane: Plane? = null
            var bestCount = 0
            repeat(iterations) {
                val i = avail[random.nextInt(avail.size)]
                val j = avail[random.nextInt(avail.size)]
                val k = avail[random.nextInt(avail.size)]
                if (i == j || j == k || i == k) return@repeat
                val candidate = horizontalCandidate(points[i], points[j], points[k], upN, cosTilt)
                    ?: return@repeat
                val count = countInliers(points, avail, candidate, inlierThresholdM)
                if (count > bestCount) {
                    bestCount = count
                    bestPlane = candidate
                }
            }
            val seedPlane = bestPlane ?: break
            if (bestCount < minSupport) break
            val refined = refine(points, avail, seedPlane, upN, cosTilt, inlierThresholdM)
            val inliers = avail.filter { abs(refined.signedDistance(points[it])) <= inlierThresholdM }
            if (inliers.size < minSupport) break
            accepted.add(refined)
            for (idx in inliers) available[idx] = false
        }
        if (accepted.isEmpty()) return null
        val ground = accepted.minByOrNull { heightOnVertical(it, reference, upN) } ?: return null
        val count = points.count { abs(ground.signedDistance(it)) <= inlierThresholdM }
        return PlaneFit(ground, count, count.toDouble() / total)
    }

    private fun centroid(points: List<Vec3>): Vec3 {
        var sx = 0.0
        var sy = 0.0
        var sz = 0.0
        for (p in points) {
            sx += p.x
            sy += p.y
            sz += p.z
        }
        val n = points.size.toDouble()
        return Vec3(sx / n, sy / n, sz / n)
    }

    /** Height along [up] where [plane] crosses the vertical line through [ref]. */
    private fun heightOnVertical(plane: Plane, ref: Vec3, up: Vec3): Double {
        val s = -plane.signedDistance(ref) / (plane.normal dot up)
        return (up dot ref) + s
    }

    private fun horizontalCandidate(a: Vec3, b: Vec3, c: Vec3, up: Vec3, cosTilt: Double): Plane? {
        val raw = (b - a) cross (c - a)
        if (raw.norm() < 1e-12) return null
        var n = raw.normalized()
        if ((n dot up) < 0.0) n = -n
        if ((n dot up) < cosTilt) return null
        return Plane.fromPointNormal(a, n)
    }

    private fun countInliers(points: List<Vec3>, idx: IntArray, plane: Plane, threshold: Double): Int {
        var count = 0
        for (i in idx) {
            if (abs(plane.signedDistance(points[i])) <= threshold) count++
        }
        return count
    }

    private fun refine(
        points: List<Vec3>,
        idx: IntArray,
        start: Plane,
        up: Vec3,
        cosTilt: Double,
        threshold: Double
    ): Plane {
        var current = start
        repeat(REFINE_PASSES) {
            val inliers = idx.filter { abs(current.signedDistance(points[it])) <= threshold }.map { points[it] }
            val fitted = fitLeastSquares(inliers) ?: return current
            val oriented = if ((fitted.normal dot up) < 0.0) fitted.flipped() else fitted
            if ((oriented.normal dot up) < cosTilt) return current
            current = oriented
        }
        return current
    }
}
