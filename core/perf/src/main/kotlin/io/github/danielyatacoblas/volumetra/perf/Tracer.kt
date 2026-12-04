package io.github.danielyatacoblas.volumetra.perf

/** Begin/end trace sections. Calls must be balanced and on the same thread. */
interface Tracer {
    fun begin(name: String)

    fun end()
}

/** Tracer that does nothing (JVM tests, release without tracing). */
object NoOpTracer : Tracer {
    override fun begin(name: String) = Unit

    override fun end() = Unit
}
