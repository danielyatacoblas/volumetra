package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt

/** Linear-interpolated quantile [q] (0..1) of an ascending-sorted, non-empty array. */
internal fun quantileSorted(sorted: DoubleArray, q: Double): Double {
    require(sorted.isNotEmpty()) { "quantile of empty array" }
    if (sorted.size == 1) return sorted[0]
    val pos = q.coerceIn(0.0, 1.0) * (sorted.size - 1)
    val i = floor(pos).toInt()
    if (i >= sorted.size - 1) return sorted[sorted.size - 1]
    val f = pos - i
    return sorted[i] * (1.0 - f) + sorted[i + 1] * f
}

/** Median of [values] (not modified); NaN when empty. */
internal fun medianOf(values: DoubleArray): Double {
    if (values.isEmpty()) return Double.NaN
    val s = values.copyOf()
    s.sort()
    return quantileSorted(s, 0.5)
}

/** Sample standard deviation; 0 for fewer than 2 values. */
internal fun stdDevOf(values: DoubleArray): Double {
    if (values.size < 2) return 0.0
    val mean = values.average()
    var acc = 0.0
    for (v in values) acc += (v - mean) * (v - mean)
    return sqrt(acc / (values.size - 1))
}

/** Median absolute deviation scaled to match a Gaussian std (x 1.4826); 0 when empty. */
internal fun robustSigmaOf(values: DoubleArray): Double {
    if (values.isEmpty()) return 0.0
    val med = medianOf(values)
    val dev = DoubleArray(values.size) { abs(values[it] - med) }
    return 1.4826 * medianOf(dev)
}

/**
 * Eigen-decomposition of a symmetric 3x3 matrix (row-major) by cyclic Jacobi rotations.
 * [values] are ascending and [vectors] are the matching unit eigenvectors.
 */
internal class SymmetricEigen3 private constructor(val values: DoubleArray, val vectors: List<Vec3>) {
    companion object {
        private const val MAX_SWEEPS = 60

        fun of(m: DoubleArray): SymmetricEigen3 {
            require(m.size == 9) { "Expected a 3x3 matrix" }
            val a = Array(3) { r -> DoubleArray(3) { c -> m[r * 3 + c] } }
            val v = Array(3) { r -> DoubleArray(3) { c -> if (r == c) 1.0 else 0.0 } }
            for (sweep in 0 until MAX_SWEEPS) {
                val off = a[0][1] * a[0][1] + a[0][2] * a[0][2] + a[1][2] * a[1][2]
                val scale = a[0][0] * a[0][0] + a[1][1] * a[1][1] + a[2][2] * a[2][2]
                if (off <= 1e-30 * (scale + 1e-300)) break
                rotate(a, v, 0, 1)
                rotate(a, v, 0, 2)
                rotate(a, v, 1, 2)
            }
            val order = (0 until 3).sortedBy { a[it][it] }
            val values = DoubleArray(3) { a[order[it]][order[it]] }
            val vectors = order.map { c -> Vec3(v[0][c], v[1][c], v[2][c]).normalized() }
            return SymmetricEigen3(values, vectors)
        }

        private fun rotate(a: Array<DoubleArray>, v: Array<DoubleArray>, p: Int, q: Int) {
            val apq = a[p][q]
            if (abs(apq) < 1e-300) return
            val theta = (a[q][q] - a[p][p]) / (2.0 * apq)
            val sign = if (theta >= 0.0) 1.0 else -1.0
            val t = sign / (abs(theta) + sqrt(theta * theta + 1.0))
            val c = 1.0 / sqrt(t * t + 1.0)
            val s = t * c
            for (k in 0 until 3) {
                val akp = a[k][p]
                val akq = a[k][q]
                a[k][p] = c * akp - s * akq
                a[k][q] = s * akp + c * akq
            }
            for (k in 0 until 3) {
                val apk = a[p][k]
                val aqk = a[q][k]
                a[p][k] = c * apk - s * aqk
                a[q][k] = s * apk + c * aqk
            }
            for (k in 0 until 3) {
                val vkp = v[k][p]
                val vkq = v[k][q]
                v[k][p] = c * vkp - s * vkq
                v[k][q] = s * vkp + c * vkq
            }
        }
    }
}
