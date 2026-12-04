package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.abs
import kotlin.math.max

/**
 * Output of [MeasurementStabilizer]: per-axis median dimensions, stability flag and the number of
 * samples currently in the window.
 */
data class StabilizedResult(val dimensions: BoxDimensions, val isStable: Boolean, val samples: Int)

/**
 * Sliding-window median over per-frame measurements.
 *
 * Stable when the window holds at least [minSamples] samples and the relative standard deviation
 * (std / mean) of every axis is <= [stableRelStd]. A sample deviating from the current median by
 * more than max(5 %, 10 * stableRelStd) on any axis is treated as a jump: the window restarts.
 */
class MeasurementStabilizer(
    private val window: Int = 9,
    private val stableRelStd: Double = 0.01,
    private val minSamples: Int = 5
) {
    private val buffer = ArrayDeque<BoxDimensions>()
    private val jumpRel = max(0.05, 10.0 * stableRelStd)

    init {
        require(window >= 1) { "window must be >= 1" }
    }

    /** Adds a measurement and returns the current stabilized estimate. */
    fun add(d: BoxDimensions): StabilizedResult {
        if (buffer.isNotEmpty() && isJump(d, medianDims())) buffer.clear()
        buffer.addLast(d)
        while (buffer.size > window) buffer.removeFirst()
        val median = medianDims()
        val stable = buffer.size >= minSamples &&
            relStd { it.lengthM } <= stableRelStd &&
            relStd { it.widthM } <= stableRelStd &&
            relStd { it.heightM } <= stableRelStd
        return StabilizedResult(median, stable, buffer.size)
    }

    /** Clears the window. */
    fun reset() {
        buffer.clear()
    }

    private fun medianDims(): BoxDimensions = BoxDimensions(
        medianOf(axis { it.lengthM }),
        medianOf(axis { it.widthM }),
        medianOf(axis { it.heightM })
    )

    private fun axis(selector: (BoxDimensions) -> Double): DoubleArray =
        DoubleArray(buffer.size) { selector(buffer[it]) }

    private fun relStd(selector: (BoxDimensions) -> Double): Double {
        val values = axis(selector)
        val mean = values.average()
        val std = stdDevOf(values)
        if (mean <= 0.0) return if (std == 0.0) 0.0 else Double.POSITIVE_INFINITY
        return std / mean
    }

    private fun isJump(d: BoxDimensions, median: BoxDimensions): Boolean =
        relDiff(d.lengthM, median.lengthM) > jumpRel ||
            relDiff(d.widthM, median.widthM) > jumpRel ||
            relDiff(d.heightM, median.heightM) > jumpRel

    private fun relDiff(a: Double, b: Double): Double {
        val scale = max(abs(b), 1e-9)
        return abs(a - b) / scale
    }
}
