package io.github.danielyatacoblas.volumetra.perf

import android.annotation.SuppressLint
import android.os.Trace

/** [Tracer] backed by [android.os.Trace]; sections show up in Perfetto. */
class AndroidTracer : Tracer {
    // Paired with end() by StageTimer.measure in try/finally.
    @SuppressLint("UnclosedTrace")
    override fun begin(name: String) {
        Trace.beginSection(name)
    }

    override fun end() {
        Trace.endSection()
    }
}
