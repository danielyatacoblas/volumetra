package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Oriented rectangle in a 2D plane. [angleRad] (in [0, PI)) is the direction of the [length] axis;
 * [length] >= [width]; [corners] are 4 points in counter-clockwise order.
 */
data class OrientedRect(
    val center: Vec2,
    val angleRad: Double,
    val length: Double,
    val width: Double,
    val corners: List<Vec2>
) {
    /** Rectangle area. */
    val area: Double get() = length * width
}

/**
 * Convex hull by Andrew's monotone chain.
 */
object ConvexHull {
    /**
     * Hull vertices in counter-clockwise order without collinear points. Inputs with fewer than
     * 3 distinct non-collinear points return the distinct extreme points (0, 1 or 2 of them).
     */
    fun of(points: List<Vec2>): List<Vec2> {
        val pts = points.distinct().sortedWith(compareBy<Vec2>({ it.x }, { it.y }))
        if (pts.size < 3) return pts
        val lower = ArrayList<Vec2>()
        for (p in pts) {
            while (lower.size >= 2 && turn(lower[lower.size - 2], lower[lower.size - 1], p) <= 0.0) {
                lower.removeAt(lower.size - 1)
            }
            lower.add(p)
        }
        val upper = ArrayList<Vec2>()
        for (i in pts.indices.reversed()) {
            val p = pts[i]
            while (upper.size >= 2 && turn(upper[upper.size - 2], upper[upper.size - 1], p) <= 0.0) {
                upper.removeAt(upper.size - 1)
            }
            upper.add(p)
        }
        lower.removeAt(lower.size - 1)
        upper.removeAt(upper.size - 1)
        return lower + upper
    }

    private fun turn(o: Vec2, a: Vec2, b: Vec2): Double = (a - o) cross (b - o)
}

/**
 * Robust minimum-area bounding rectangle.
 *
 * Candidate orientations are every hull-edge angle plus a sweep over 0..90 degrees in
 * `angleStepDeg` steps, followed by a fine local search. For each orientation the extent along
 * both axes is measured with trimmed percentiles (dropping `trimFraction` at each end) instead of
 * min/max, so isolated outliers do not inflate the rectangle. The final edges are estimated by
 * linear extrapolation of the quantile function to 0 (edge = 2 Q(t) - Q(2t)), clamped to the data
 * range: unbiased for uniformly sampled faces and exact when many points pile on an edge.
 * Finally the angle is sharpened with exact rotating calipers on the points that lie near the
 * robust rectangle (outliers removed), since trimmed extents are nearly flat for rotations < ~1 degree.
 */
object MinAreaRect {
    private const val HALF_PI = PI / 2.0
    private const val MAX_SEARCH_POINTS = 4000
    private const val REFINE_STEPS = 10
    private const val OUTLIER_MARGIN_W = 0.05
    private const val OUTLIER_MARGIN_L = 0.01
    private const val MAX_SHARPEN_RAD = 3.0 * PI / 180.0

    /** Fits the rectangle; null for fewer than 3 points or (near) collinear input. */
    fun fit(points: List<Vec2>, trimFraction: Double = 0.02, angleStepDeg: Double = 1.0): OrientedRect? {
        if (points.size < 3) return null
        val hull = ConvexHull.of(points)
        if (hull.size < 3) return null
        val trim = trimFraction.coerceIn(0.0, 0.2)
        val step = Math.toRadians(angleStepDeg.coerceIn(0.01, 45.0))

        val searchStride = max(1, (points.size + MAX_SEARCH_POINTS - 1) / MAX_SEARCH_POINTS)
        val search = points.filterIndexed { i, _ -> i % searchStride == 0 }
        val sx = DoubleArray(search.size) { search[it].x }
        val sy = DoubleArray(search.size) { search[it].y }

        val candidates = ArrayList<Double>()
        var a = 0.0
        while (a < HALF_PI - 1e-12) {
            candidates.add(a)
            a += step
        }
        for (i in hull.indices) {
            val p = hull[i]
            val q = hull[(i + 1) % hull.size]
            candidates.add(wrapQuarter(atan2(q.y - p.y, q.x - p.x)))
        }
        var bestAngle = 0.0
        var bestArea = Double.POSITIVE_INFINITY
        for (c in candidates) {
            val area = trimmedArea(sx, sy, c, trim)
            if (area < bestArea) {
                bestArea = area
                bestAngle = c
            }
        }
        val coarse = bestAngle
        val fine = step / REFINE_STEPS
        for (k in -REFINE_STEPS..REFINE_STEPS) {
            val c = coarse + k * fine
            val area = trimmedArea(sx, sy, c, trim)
            if (area < bestArea) {
                bestArea = area
                bestAngle = c
            }
        }
        val rough = buildRect(points, bestAngle, trim) ?: return null
        return sharpen(points, rough, bestAngle, trim) ?: rough
    }

    /**
     * Trimmed extents barely penalize small rotations (trimming hides the corners), so the robust
     * angle can be ~1 degree off. Drop points far outside the robust rectangle, then pick the exact
     * minimum-area orientation of the remaining hull (rotating calipers, min/max extents).
     */
    private fun sharpen(points: List<Vec2>, rough: OrientedRect, roughAngle: Double, trim: Double): OrientedRect? {
        val margin = OUTLIER_MARGIN_W * rough.width + OUTLIER_MARGIN_L * rough.length
        val e1 = Vec2(cos(rough.angleRad), sin(rough.angleRad))
        val e2 = Vec2(-sin(rough.angleRad), cos(rough.angleRad))
        val halfL = rough.length / 2.0 + margin
        val halfW = rough.width / 2.0 + margin
        val inliers = points.filter {
            val q = it - rough.center
            abs(q dot e1) <= halfL && abs(q dot e2) <= halfW
        }
        if (inliers.size < 3) return null
        val hull = ConvexHull.of(inliers)
        if (hull.size < 3) return null
        var bestAngle = roughAngle
        var bestArea = Double.POSITIVE_INFINITY
        for (i in hull.indices) {
            val p = hull[i]
            val q = hull[(i + 1) % hull.size]
            val angle = wrapQuarter(atan2(q.y - p.y, q.x - p.x))
            val area = extentArea(hull, angle)
            if (area < bestArea) {
                bestArea = area
                bestAngle = angle
            }
        }
        if (quarterDistance(bestAngle, roughAngle) > MAX_SHARPEN_RAD) bestAngle = roughAngle
        return buildRect(inliers, bestAngle, trim)
    }

    private fun extentArea(pts: List<Vec2>, angle: Double): Double {
        val c = cos(angle)
        val s = sin(angle)
        var minU = Double.POSITIVE_INFINITY
        var maxU = Double.NEGATIVE_INFINITY
        var minV = Double.POSITIVE_INFINITY
        var maxV = Double.NEGATIVE_INFINITY
        for (p in pts) {
            val u = p.x * c + p.y * s
            val v = -p.x * s + p.y * c
            minU = min(minU, u)
            maxU = max(maxU, u)
            minV = min(minV, v)
            maxV = max(maxV, v)
        }
        return (maxU - minU) * (maxV - minV)
    }

    /** Distance between two orientations modulo 90 degrees. */
    private fun quarterDistance(a: Double, b: Double): Double {
        val d = wrapQuarter(a - b)
        return min(d, HALF_PI - d)
    }

    private fun wrapQuarter(angle: Double): Double {
        var r = angle % HALF_PI
        if (r < 0.0) r += HALF_PI
        if (r >= HALF_PI) r -= HALF_PI
        return r
    }

    private fun trimmedArea(xs: DoubleArray, ys: DoubleArray, angle: Double, trim: Double): Double {
        val c = cos(angle)
        val s = sin(angle)
        val pu = DoubleArray(xs.size) { xs[it] * c + ys[it] * s }
        val pv = DoubleArray(xs.size) { -xs[it] * s + ys[it] * c }
        pu.sort()
        pv.sort()
        val spanU = quantileSorted(pu, 1.0 - trim) - quantileSorted(pu, trim)
        val spanV = quantileSorted(pv, 1.0 - trim) - quantileSorted(pv, trim)
        return spanU * spanV
    }

    /** Robust (lo, hi) edges of sorted projections. */
    private fun edges(sorted: DoubleArray, trim: Double): Pair<Double, Double> {
        val first = sorted[0]
        val last = sorted[sorted.size - 1]
        if (trim <= 0.0) return first to last
        val lo = (2.0 * quantileSorted(sorted, trim) - quantileSorted(sorted, 2.0 * trim)).coerceIn(first, last)
        val hi = (2.0 * quantileSorted(sorted, 1.0 - trim) - quantileSorted(sorted, 1.0 - 2.0 * trim))
            .coerceIn(first, last)
        return if (hi >= lo) lo to hi else quantileSorted(sorted, trim) to quantileSorted(sorted, 1.0 - trim)
    }

    private fun buildRect(points: List<Vec2>, angle: Double, trim: Double): OrientedRect? {
        val c = cos(angle)
        val s = sin(angle)
        val pu = DoubleArray(points.size) { points[it].x * c + points[it].y * s }
        val pv = DoubleArray(points.size) { -points[it].x * s + points[it].y * c }
        pu.sort()
        pv.sort()
        val (loU, hiU) = edges(pu, trim)
        val (loV, hiV) = edges(pv, trim)
        val lenU = hiU - loU
        val lenV = hiV - loV
        if (min(lenU, lenV) <= 0.0) return null
        val u = Vec2(c, s)
        val v = Vec2(-s, c)
        val center = u * ((loU + hiU) / 2.0) + v * ((loV + hiV) / 2.0)
        var lengthAngle = if (lenU >= lenV) angle else angle + HALF_PI
        while (lengthAngle >= PI) lengthAngle -= PI
        while (lengthAngle < 0.0) lengthAngle += PI
        val length = max(lenU, lenV)
        val width = min(lenU, lenV)
        val e1 = Vec2(cos(lengthAngle), sin(lengthAngle)) * (length / 2.0)
        val e2 = Vec2(-sin(lengthAngle), cos(lengthAngle)) * (width / 2.0)
        val corners = listOf(
            center - e1 - e2,
            center + e1 - e2,
            center + e1 + e2,
            center - e1 + e2
        )
        return OrientedRect(center, lengthAngle, length, width, corners)
    }
}
