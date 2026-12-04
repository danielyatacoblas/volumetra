package io.github.danielyatacoblas.volumetra.perf

import kotlin.math.ceil

/**
 * Thread-safe ring buffer of the last [capacity] latencies (nanoseconds).
 * Percentiles use the nearest-rank method; every query on an empty buffer returns 0.
 */
class LatencyHistogram(private val capacity: Int = 256) {
    init {
        require(capacity > 0) { "capacity must be > 0, was $capacity" }
    }

    private val lock = Any()
    private val samples = LongArray(capacity)
    private var size = 0
    private var next = 0

    /** Number of samples currently held (≤ capacity). */
    val count: Int
        get() = synchronized(lock) { size }

    val p50Ms: Double
        get() = nanosToMs(percentileNanos(50.0))

    val p95Ms: Double
        get() = nanosToMs(percentileNanos(95.0))

    val meanMs: Double
        get() {
            val copy = copySamples()
            return if (copy.isEmpty()) 0.0 else copy.sum().toDouble() / copy.size / NANOS_PER_MS
        }

    /** Adds one sample, overwriting the oldest when full. */
    fun record(nanos: Long) {
        synchronized(lock) {
            samples[next] = nanos
            next = (next + 1) % capacity
            if (size < capacity) size++
        }
    }

    /** Nearest-rank percentile; [p] is in percent (0..100). Returns 0 when empty. */
    fun percentileNanos(p: Double): Long {
        require(p in 0.0..100.0) { "p must be in 0..100, was $p" }
        val sorted = copySamples()
        sorted.sort()
        return nearestRank(sorted, p)
    }

    /** Consistent p50/p95/count taken from a single copy. */
    fun stats(): StageStats {
        val sorted = copySamples()
        sorted.sort()
        return StageStats(
            p50Ms = nanosToMs(nearestRank(sorted, 50.0)),
            p95Ms = nanosToMs(nearestRank(sorted, 95.0)),
            count = sorted.size
        )
    }

    fun clear() {
        synchronized(lock) {
            size = 0
            next = 0
        }
    }

    private fun copySamples(): LongArray = synchronized(lock) { samples.copyOf(size) }

    private fun nearestRank(sorted: LongArray, p: Double): Long {
        if (sorted.isEmpty()) return 0L
        val rank = ceil(p * sorted.size / 100.0).toInt().coerceIn(1, sorted.size)
        return sorted[rank - 1]
    }

    private fun nanosToMs(nanos: Long): Double = nanos / NANOS_PER_MS

    private companion object {
        const val NANOS_PER_MS = 1_000_000.0
    }
}
