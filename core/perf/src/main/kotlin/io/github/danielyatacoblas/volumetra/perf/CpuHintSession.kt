package io.github.danielyatacoblas.volumetra.perf

/** ADPF CPU hint session abstraction (PerformanceHintManager.Session on device). */
interface CpuHintSession : AutoCloseable {
    /** False when ADPF is unavailable and calls are ignored. */
    val supported: Boolean

    fun reportActualWorkDuration(nanos: Long)

    fun updateTargetWorkDuration(nanos: Long)

    /** No-op below API 35. */
    fun setPreferPowerEfficiency(enabled: Boolean)
}

/** Session used when ADPF is unavailable. */
object NoOpHintSession : CpuHintSession {
    override val supported: Boolean = false

    override fun reportActualWorkDuration(nanos: Long) = Unit

    override fun updateTargetWorkDuration(nanos: Long) = Unit

    override fun setPreferPowerEfficiency(enabled: Boolean) = Unit

    override fun close() = Unit
}
