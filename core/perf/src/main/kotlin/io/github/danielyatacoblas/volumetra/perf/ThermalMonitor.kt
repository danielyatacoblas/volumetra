package io.github.danielyatacoblas.volumetra.perf

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Source of thermal readings. */
interface ThermalMonitor {
    val readings: Flow<ThermalReading>
}

/** Test/demo monitor: replays the latest reading set with [emit]. */
class FakeThermalMonitor(
    initial: ThermalReading = ThermalReading(ThermalStatus.NONE)
) : ThermalMonitor {
    private val state = MutableStateFlow(initial)

    override val readings: Flow<ThermalReading> = state.asStateFlow()

    fun emit(reading: ThermalReading) {
        state.value = reading
    }
}
