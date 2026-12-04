package io.github.danielyatacoblas.volumetra.feature.history.data

/** How a measurement was obtained. */
enum class MeasureMode { AR_DEPTH, AR_PLANE, REFERENCE_CARD, DEMO }

/** One saved box measurement. [volumetricKg] = L×W×H / [divisor]. */
data class MeasurementRecord(
    val id: String,
    val timestampMs: Long,
    val lengthCm: Double,
    val widthCm: Double,
    val heightCm: Double,
    val volumetricKg: Double,
    val divisor: Int,
    val mode: MeasureMode,
    val accelerator: String? = null,
    val thermalStatus: String? = null,
    val photoPath: String? = null,
    val note: String? = null
) {
    /** Box volume in cm³ (not part of equals/hashCode). */
    val volumeCm3: Double
        get() = lengthCm * widthCm * heightCm
}
