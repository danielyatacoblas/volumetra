package io.github.danielyatacoblas.volumetra.perf

/** Mirrors PowerManager.THERMAL_STATUS_* (ordinal == platform code 0..6). */
enum class ThermalStatus {
    NONE,
    LIGHT,
    MODERATE,
    SEVERE,
    CRITICAL,
    EMERGENCY,
    SHUTDOWN
    ;

    companion object {
        /** Maps a PowerManager.THERMAL_STATUS_* code; unknown codes map to [NONE]. */
        fun fromPlatform(code: Int): ThermalStatus = entries.getOrNull(code) ?: NONE
    }
}

/**
 * Headroom value at which each status starts (headroom 1.0 ≈ platform throttling point).
 * On API 35+ the platform provides them via PowerManager.getThermalHeadroomThresholds().
 */
data class ThermalThresholds(val headroomByStatus: Map<ThermalStatus, Float>) {
    /** Highest status whose threshold is ≤ [headroom]; NaN or below every threshold → NONE. */
    fun statusForHeadroom(headroom: Float): ThermalStatus {
        if (headroom.isNaN()) return ThermalStatus.NONE
        var result = ThermalStatus.NONE
        for ((status, threshold) in headroomByStatus) {
            if (headroom >= threshold && status > result) result = status
        }
        return result
    }

    companion object {
        /**
         * ASSUMPTION (ours, not from the platform): thresholds used on API < 35 or when the
         * device reports none. LIGHT 0.70, MODERATE 0.85, SEVERE 0.95, CRITICAL 1.0.
         */
        val ASSUMED_DEFAULT = ThermalThresholds(
            mapOf(
                ThermalStatus.LIGHT to 0.70f,
                ThermalStatus.MODERATE to 0.85f,
                ThermalStatus.SEVERE to 0.95f,
                ThermalStatus.CRITICAL to 1.0f
            )
        )
    }
}

/**
 * One thermal sample. [headroom10s] is the 10 s forecast from getThermalHeadroom(10);
 * null means unsupported or NaN. [thresholds] null means "use [ThermalThresholds.ASSUMED_DEFAULT]".
 */
data class ThermalReading(
    val status: ThermalStatus,
    val headroom10s: Float? = null,
    val thresholds: ThermalThresholds? = null,
    val timestampNanos: Long = 0L
) {
    /** max(status, status implied by headroom) so the pipeline reacts before the platform status moves. */
    fun effectiveStatus(): ThermalStatus {
        val headroom = headroom10s ?: return status
        if (headroom.isNaN()) return status
        val implied = (thresholds ?: ThermalThresholds.ASSUMED_DEFAULT).statusForHeadroom(headroom)
        return maxOf(status, implied)
    }
}
