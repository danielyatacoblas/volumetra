package io.github.danielyatacoblas.volumetra.perf

import android.os.SystemClock

/** Real clock: [SystemClock.elapsedRealtimeNanos], monotonic and counts deep sleep. */
object SystemNanoClock : NanoClock {
    override fun nanos(): Long = SystemClock.elapsedRealtimeNanos()
}
