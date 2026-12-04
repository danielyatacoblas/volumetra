package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.max
import kotlin.math.min

/**
 * Box size in meters. The constructor normalizes so that [lengthM] >= [widthM].
 * Behaves like a data class (equals, hashCode, copy, componentN).
 */
class BoxDimensions(lengthM: Double, widthM: Double, val heightM: Double) {
    /** Longer horizontal edge. */
    val lengthM: Double = max(lengthM, widthM)

    /** Shorter horizontal edge. */
    val widthM: Double = min(lengthM, widthM)

    val volumeM3: Double get() = lengthM * widthM * heightM

    val volumeCm3: Double get() = lengthCm * widthCm * heightCm

    val lengthCm: Double get() = lengthM * 100.0

    val widthCm: Double get() = widthM * 100.0

    val heightCm: Double get() = heightM * 100.0

    operator fun component1(): Double = lengthM

    operator fun component2(): Double = widthM

    operator fun component3(): Double = heightM

    fun copy(
        lengthM: Double = this.lengthM,
        widthM: Double = this.widthM,
        heightM: Double = this.heightM
    ): BoxDimensions = BoxDimensions(lengthM, widthM, heightM)

    override fun equals(other: Any?): Boolean = other is BoxDimensions &&
        other.lengthM == lengthM && other.widthM == widthM && other.heightM == heightM

    override fun hashCode(): Int = (lengthM.hashCode() * 31 + widthM.hashCode()) * 31 + heightM.hashCode()

    override fun toString(): String = "BoxDimensions(lengthM=$lengthM, widthM=$widthM, heightM=$heightM)"
}
