package io.github.danielyatacoblas.volumetra.perf

import java.util.Locale

/** One row of the session CSV (sampled about once per second). */
data class PerfSessionSample(
    val elapsedMs: Long,
    val thermalStatus: ThermalStatus,
    val headroom10s: Float?,
    val mode: GovernorMode,
    val inputSize: Int,
    val inferEveryNFrames: Int,
    val targetFps: Int,
    val fps: Double,
    val inferP50Ms: Double,
    val inferP95Ms: Double,
    val accelerator: String?
)

/**
 * Keeps the last [maxRows] samples and exports them as CSV: header row, "\n" line endings,
 * Locale.ROOT numbers, empty cell for null/NaN, RFC 4180 quoting for text. Thread-safe.
 */
class SessionRecorder(private val maxRows: Int = 3600) {
    init {
        require(maxRows > 0) { "maxRows must be > 0" }
    }

    private val lock = Any()
    private val rows = ArrayDeque<PerfSessionSample>()

    val size: Int
        get() = synchronized(lock) { rows.size }

    /** Appends [sample], dropping the oldest rows beyond [maxRows]. */
    fun add(sample: PerfSessionSample) {
        synchronized(lock) {
            rows.addLast(sample)
            while (rows.size > maxRows) rows.removeFirst()
        }
    }

    fun toCsv(): String {
        val copy = synchronized(lock) { rows.toList() }
        return buildString {
            append(HEADER).append(EOL)
            copy.forEach { append(row(it)).append(EOL) }
        }
    }

    fun clear() {
        synchronized(lock) { rows.clear() }
    }

    private fun row(s: PerfSessionSample): String = listOf(
        s.elapsedMs.toString(),
        s.thermalStatus.name,
        s.headroom10s?.takeUnless { it.isNaN() }?.let { "%.3f".format(Locale.ROOT, it) }.orEmpty(),
        s.mode.name,
        s.inputSize.toString(),
        s.inferEveryNFrames.toString(),
        s.targetFps.toString(),
        "%.1f".format(Locale.ROOT, s.fps),
        "%.2f".format(Locale.ROOT, s.inferP50Ms),
        "%.2f".format(Locale.ROOT, s.inferP95Ms),
        quote(s.accelerator.orEmpty())
    ).joinToString(",")

    private fun quote(value: String): String = if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
        "\"" + value.replace("\"", "\"\"") + "\""
    } else {
        value
    }

    companion object {
        const val HEADER = "elapsed_ms,thermal_status,headroom_10s,mode,input_size,infer_every_n_frames," +
            "target_fps,fps,infer_p50_ms,infer_p95_ms,accelerator"
        private const val EOL = "\n"
    }
}
