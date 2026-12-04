package io.github.danielyatacoblas.volumetra.perf

/** Everything the perf overlay shows in one frame. */
data class PerfSnapshot(
    val fps: Double,
    val stages: Map<Stage, StageStats>,
    val accelerator: String?,
    val thermal: ThermalReading?,
    val mode: GovernorMode,
    val reductions: List<Reduction>
) {
    companion object {
        val EMPTY = PerfSnapshot(
            fps = 0.0,
            stages = emptyMap(),
            accelerator = null,
            thermal = null,
            mode = GovernorMode.NORMAL,
            reductions = emptyList()
        )
    }
}
