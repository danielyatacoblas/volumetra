package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/**
 * 2D projective transform, stored as a row-major 3x3 [matrix]: (x, y, 1) -> H (x, y, 1).
 */
class Homography(val matrix: DoubleArray) {
    init {
        require(matrix.size == 9) { "Homography needs 9 elements" }
    }

    /** Maps [p]; the result is non-finite when [p] lies on the line at infinity. */
    fun map(p: Vec2): Vec2 {
        val m = matrix
        val w = m[6] * p.x + m[7] * p.y + m[8]
        return Vec2((m[0] * p.x + m[1] * p.y + m[2]) / w, (m[3] * p.x + m[4] * p.y + m[5]) / w)
    }

    /** Inverse transform; null when the matrix is singular. */
    fun inverse(): Homography? {
        val inv = invert3(matrix) ?: return null
        return Homography(normalizeScale(inv))
    }

    companion object {
        private const val SINGULAR_EPS = 1e-10

        /**
         * Homography mapping each [src] point to the matching [dst] point. Exactly 4 pairs are
         * required. Solved with a Hartley-normalized DLT (h22 = 1) by 8x8 Gaussian elimination with
         * partial pivoting; null when the configuration is degenerate (e.g. 3 collinear points).
         */
        fun fromCorrespondences(src: List<Vec2>, dst: List<Vec2>): Homography? {
            if (src.size != 4 || dst.size != 4) return null
            val ts = normalizer(src) ?: return null
            val td = normalizer(dst) ?: return null
            val s = src.map { applyAffine(ts.first, it) }
            val d = dst.map { applyAffine(td.first, it) }
            val a = Array(8) { DoubleArray(8) }
            val b = DoubleArray(8)
            for (i in 0 until 4) {
                val x = s[i].x
                val y = s[i].y
                val u = d[i].x
                val v = d[i].y
                val r0 = a[2 * i]
                r0[0] = x
                r0[1] = y
                r0[2] = 1.0
                r0[6] = -x * u
                r0[7] = -y * u
                b[2 * i] = u
                val r1 = a[2 * i + 1]
                r1[3] = x
                r1[4] = y
                r1[5] = 1.0
                r1[6] = -x * v
                r1[7] = -y * v
                b[2 * i + 1] = v
            }
            val h = solve(a, b) ?: return null
            val hn = doubleArrayOf(h[0], h[1], h[2], h[3], h[4], h[5], h[6], h[7], 1.0)
            val full = mul3(mul3(td.second, hn), ts.first)
            if (full.any { !it.isFinite() }) return null
            val normalized = normalizeScale(full)
            if (invert3(normalized) == null) return null
            return Homography(normalized)
        }

        /** Similarity T (and its inverse) moving the centroid to 0 and mean distance to sqrt(2). */
        private fun normalizer(pts: List<Vec2>): Pair<DoubleArray, DoubleArray>? {
            val cx = pts.sumOf { it.x } / pts.size
            val cy = pts.sumOf { it.y } / pts.size
            val mean = pts.sumOf { hypot(it.x - cx, it.y - cy) } / pts.size
            if (mean < 1e-12) return null
            val k = sqrt(2.0) / mean
            val t = doubleArrayOf(k, 0.0, -k * cx, 0.0, k, -k * cy, 0.0, 0.0, 1.0)
            val tInv = doubleArrayOf(1.0 / k, 0.0, cx, 0.0, 1.0 / k, cy, 0.0, 0.0, 1.0)
            return t to tInv
        }

        private fun applyAffine(t: DoubleArray, p: Vec2): Vec2 =
            Vec2(t[0] * p.x + t[1] * p.y + t[2], t[3] * p.x + t[4] * p.y + t[5])

        private fun normalizeScale(m: DoubleArray): DoubleArray {
            val scale = if (abs(m[8]) > 1e-12) m[8] else sqrt(m.sumOf { it * it })
            return DoubleArray(9) { m[it] / scale }
        }

        private fun mul3(a: DoubleArray, b: DoubleArray): DoubleArray = DoubleArray(9) { idx ->
            val r = idx / 3
            val c = idx % 3
            a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c]
        }

        private fun invert3(m: DoubleArray): DoubleArray? {
            val det = m[0] * (m[4] * m[8] - m[5] * m[7]) -
                m[1] * (m[3] * m[8] - m[5] * m[6]) +
                m[2] * (m[3] * m[7] - m[4] * m[6])
            var maxAbs = 0.0
            for (v in m) maxAbs = max(maxAbs, abs(v))
            if (maxAbs == 0.0 || abs(det) <= 1e-12 * maxAbs * maxAbs * maxAbs) return null
            return doubleArrayOf(
                (m[4] * m[8] - m[5] * m[7]) / det,
                (m[2] * m[7] - m[1] * m[8]) / det,
                (m[1] * m[5] - m[2] * m[4]) / det,
                (m[5] * m[6] - m[3] * m[8]) / det,
                (m[0] * m[8] - m[2] * m[6]) / det,
                (m[2] * m[3] - m[0] * m[5]) / det,
                (m[3] * m[7] - m[4] * m[6]) / det,
                (m[1] * m[6] - m[0] * m[7]) / det,
                (m[0] * m[4] - m[1] * m[3]) / det
            )
        }

        private fun solve(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? {
            val n = b.size
            for (col in 0 until n) {
                var pivot = col
                for (r in col + 1 until n) {
                    if (abs(a[r][col]) > abs(a[pivot][col])) pivot = r
                }
                if (abs(a[pivot][col]) < SINGULAR_EPS) return null
                if (pivot != col) {
                    val row = a[pivot]
                    a[pivot] = a[col]
                    a[col] = row
                    val tmp = b[pivot]
                    b[pivot] = b[col]
                    b[col] = tmp
                }
                for (r in col + 1 until n) {
                    val f = a[r][col] / a[col][col]
                    if (f == 0.0) continue
                    for (c in col until n) a[r][c] -= f * a[col][c]
                    b[r] -= f * b[col]
                }
            }
            val x = DoubleArray(n)
            for (r in n - 1 downTo 0) {
                var acc = b[r]
                for (c in r + 1 until n) acc -= a[r][c] * x[c]
                x[r] = acc / a[r][r]
            }
            return x
        }
    }
}
