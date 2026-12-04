package io.github.danielyatacoblas.volumetra.perf

/** Latency summary for one [Stage]. */
data class StageStats(val p50Ms: Double, val p95Ms: Double, val count: Int) {
    companion object {
        val EMPTY = StageStats(p50Ms = 0.0, p95Ms = 0.0, count = 0)
    }
}

/** Per-stage latency recorder: one [LatencyHistogram] per [Stage], plus trace sections. Thread-safe. */
class StageTimer(
    private val clock: NanoClock,
    private val tracer: Tracer = NoOpTracer,
    capacity: Int = 256
) {
    private val histograms: Map<Stage, LatencyHistogram> =
        Stage.entries.associateWith { LatencyHistogram(capacity) }

    /** Runs [block] inside a trace section and records its duration, even if it throws. */
    inline fun <T> measure(stage: Stage, block: () -> T): T {
        val start = beginStage(stage)
        try {
            return block()
        } finally {
            endStage(stage, start)
        }
    }

    /** Opens the trace section and returns the start time. Public only for [measure]. */
    @PublishedApi
    internal fun beginStage(stage: Stage): Long {
        tracer.begin(stage.traceName)
        return clock.nanos()
    }

    /** Closes the trace section and records the elapsed time. Public only for [measure]. */
    @PublishedApi
    internal fun endStage(stage: Stage, startNanos: Long) {
        val elapsed = clock.nanos() - startNanos
        tracer.end()
        record(stage, elapsed)
    }

    /** Records an externally measured duration (negative values clamp to 0). */
    fun record(stage: Stage, nanos: Long) {
        histogram(stage).record(nanos.coerceAtLeast(0L))
    }

    fun stats(stage: Stage): StageStats = histogram(stage).stats()

    /** Stats for every stage, in [Stage] order (unmeasured stages have count 0). */
    fun snapshot(): Map<Stage, StageStats> = Stage.entries.associateWith { stats(it) }

    fun reset() {
        histograms.values.forEach { it.clear() }
    }

    private fun histogram(stage: Stage): LatencyHistogram = histograms.getValue(stage)
}
