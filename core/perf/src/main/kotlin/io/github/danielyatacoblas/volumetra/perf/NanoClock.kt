package io.github.danielyatacoblas.volumetra.perf

/** Monotonic time source in nanoseconds. */
fun interface NanoClock {
    fun nanos(): Long
}

/** Manually driven clock for tests (shared by other modules' tests). */
class FakeClock(var now: Long = 0) : NanoClock {
    override fun nanos(): Long = now

    fun advanceNanos(nanos: Long) {
        now += nanos
    }

    fun advanceMs(ms: Long) {
        now += ms * NANOS_PER_MS
    }

    private companion object {
        const val NANOS_PER_MS = 1_000_000L
    }
}
