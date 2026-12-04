package io.github.danielyatacoblas.volumetra.perf

/** Sliding-window FPS: ticks inside the last [windowNanos] divided by the window length. Thread-safe. */
class FpsCounter(
    private val clock: NanoClock,
    private val windowNanos: Long = 1_000_000_000L
) {
    init {
        require(windowNanos > 0) { "windowNanos must be > 0" }
    }

    private val lock = Any()
    private val ticks = ArrayDeque<Long>()

    /** Marks one rendered/processed frame. */
    fun tick() {
        synchronized(lock) {
            val now = clock.nanos()
            ticks.addLast(now)
            evict(now)
        }
    }

    fun fps(): Double = synchronized(lock) {
        evict(clock.nanos())
        ticks.size / (windowNanos / NANOS_PER_SECOND)
    }

    fun reset() {
        synchronized(lock) { ticks.clear() }
    }

    private fun evict(now: Long) {
        val cutoff = now - windowNanos
        while (ticks.isNotEmpty() && ticks.first() <= cutoff) {
            ticks.removeFirst()
        }
    }

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000.0
    }
}
