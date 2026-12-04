package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.round

/**
 * Courier volumetric ("dimensional") weight.
 */
object VolumetricWeight {
    /** Common courier divisor in cm3 per kg. */
    const val DEFAULT_DIVISOR = 5000

    private const val CEIL_EPS = 1e-6

    /**
     * Volumetric weight in kg = volume (cm3) / [divisorCm3PerKg]. When [roundingStepKg] > 0 the
     * result is rounded UP to the next multiple of the step, ignoring tiny floating-point excess.
     */
    fun kg(dims: BoxDimensions, divisorCm3PerKg: Int = DEFAULT_DIVISOR, roundingStepKg: Double = 0.0): Double {
        require(divisorCm3PerKg > 0) { "divisor must be positive" }
        require(roundingStepKg >= 0.0) { "rounding step must be >= 0" }
        val raw = dims.volumeCm3 / divisorCm3PerKg
        if (roundingStepKg <= 0.0) return raw
        val steps = ceil(raw / roundingStepKg - CEIL_EPS)
        return round(steps * roundingStepKg * 1e9) / 1e9
    }

    /** Chargeable weight: the larger of actual and volumetric weight. */
    fun chargeableKg(actualKg: Double, volumetricKg: Double): Double = max(actualKg, volumetricKg)
}
