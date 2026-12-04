package io.github.danielyatacoblas.volumetra.perf

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ThermalTest {
    @Test
    fun fromPlatformMapsAllKnownCodes() {
        val expected = listOf(
            ThermalStatus.NONE,
            ThermalStatus.LIGHT,
            ThermalStatus.MODERATE,
            ThermalStatus.SEVERE,
            ThermalStatus.CRITICAL,
            ThermalStatus.EMERGENCY,
            ThermalStatus.SHUTDOWN
        )
        assertThat((0..6).map { ThermalStatus.fromPlatform(it) }).isEqualTo(expected)
    }

    @Test
    fun fromPlatformUnknownIsNone() {
        assertThat(ThermalStatus.fromPlatform(-1)).isEqualTo(ThermalStatus.NONE)
        assertThat(ThermalStatus.fromPlatform(7)).isEqualTo(ThermalStatus.NONE)
        assertThat(ThermalStatus.fromPlatform(Int.MAX_VALUE)).isEqualTo(ThermalStatus.NONE)
    }

    @Test
    fun assumedDefaultThresholdsMapHeadroom() {
        val t = ThermalThresholds.ASSUMED_DEFAULT
        assertThat(t.statusForHeadroom(0.0f)).isEqualTo(ThermalStatus.NONE)
        assertThat(t.statusForHeadroom(0.69f)).isEqualTo(ThermalStatus.NONE)
        assertThat(t.statusForHeadroom(0.70f)).isEqualTo(ThermalStatus.LIGHT)
        assertThat(t.statusForHeadroom(0.85f)).isEqualTo(ThermalStatus.MODERATE)
        assertThat(t.statusForHeadroom(0.9f)).isEqualTo(ThermalStatus.MODERATE)
        assertThat(t.statusForHeadroom(0.95f)).isEqualTo(ThermalStatus.SEVERE)
        assertThat(t.statusForHeadroom(1.0f)).isEqualTo(ThermalStatus.CRITICAL)
        assertThat(t.statusForHeadroom(1.5f)).isEqualTo(ThermalStatus.CRITICAL)
    }

    @Test
    fun assumedDefaultValues() {
        assertThat(ThermalThresholds.ASSUMED_DEFAULT.headroomByStatus).containsExactly(
            ThermalStatus.LIGHT,
            0.70f,
            ThermalStatus.MODERATE,
            0.85f,
            ThermalStatus.SEVERE,
            0.95f,
            ThermalStatus.CRITICAL,
            1.0f
        )
    }

    @Test
    fun nanHeadroomMapsToNone() {
        assertThat(ThermalThresholds.ASSUMED_DEFAULT.statusForHeadroom(Float.NaN)).isEqualTo(ThermalStatus.NONE)
    }

    @Test
    fun customThresholdsAreUsed() {
        val t = ThermalThresholds(mapOf(ThermalStatus.SEVERE to 0.5f, ThermalStatus.EMERGENCY to 0.8f))
        assertThat(t.statusForHeadroom(0.4f)).isEqualTo(ThermalStatus.NONE)
        assertThat(t.statusForHeadroom(0.6f)).isEqualTo(ThermalStatus.SEVERE)
        assertThat(t.statusForHeadroom(0.8f)).isEqualTo(ThermalStatus.EMERGENCY)
    }

    @Test
    fun effectiveStatusEscalatesFromHeadroom() {
        val reading = ThermalReading(ThermalStatus.NONE, headroom10s = 0.9f)
        assertThat(reading.effectiveStatus()).isEqualTo(ThermalStatus.MODERATE)
    }

    @Test
    fun effectiveStatusWithNullHeadroomIsStatus() {
        assertThat(ThermalReading(ThermalStatus.LIGHT).effectiveStatus()).isEqualTo(ThermalStatus.LIGHT)
        assertThat(ThermalReading(ThermalStatus.NONE, headroom10s = null).effectiveStatus())
            .isEqualTo(ThermalStatus.NONE)
    }

    @Test
    fun effectiveStatusWithNanHeadroomIsStatus() {
        val reading = ThermalReading(ThermalStatus.MODERATE, headroom10s = Float.NaN)
        assertThat(reading.effectiveStatus()).isEqualTo(ThermalStatus.MODERATE)
    }

    @Test
    fun effectiveStatusKeepsHigherPlatformStatus() {
        val reading = ThermalReading(ThermalStatus.SEVERE, headroom10s = 0.1f)
        assertThat(reading.effectiveStatus()).isEqualTo(ThermalStatus.SEVERE)
    }

    @Test
    fun effectiveStatusPrefersReadingThresholds() {
        val platform = ThermalThresholds(mapOf(ThermalStatus.SEVERE to 0.6f))
        val reading = ThermalReading(ThermalStatus.NONE, headroom10s = 0.65f, thresholds = platform)
        assertThat(reading.effectiveStatus()).isEqualTo(ThermalStatus.SEVERE)
        assertThat(reading.copy(thresholds = null).effectiveStatus()).isEqualTo(ThermalStatus.NONE)
    }

    @Test
    fun fakeMonitorReplaysLatestReading() = runTest {
        val monitor = FakeThermalMonitor()
        assertThat(monitor.readings.first().status).isEqualTo(ThermalStatus.NONE)
        monitor.emit(ThermalReading(ThermalStatus.SEVERE, headroom10s = 0.97f))
        val latest = monitor.readings.first()
        assertThat(latest.status).isEqualTo(ThermalStatus.SEVERE)
        assertThat(latest.headroom10s).isEqualTo(0.97f)
    }

    @Test
    fun noOpHintSessionIsUnsupportedAndSafe() {
        NoOpHintSession.use { session ->
            session.reportActualWorkDuration(1_000L)
            session.updateTargetWorkDuration(33_000_000L)
            session.setPreferPowerEfficiency(true)
            assertThat(session.supported).isFalse()
        }
    }

    @Test
    fun emptyPerfSnapshot() {
        val s = PerfSnapshot.EMPTY
        assertThat(s.fps).isEqualTo(0.0)
        assertThat(s.stages).isEmpty()
        assertThat(s.mode).isEqualTo(GovernorMode.NORMAL)
        assertThat(s.reductions).isEmpty()
        assertThat(s.thermal).isNull()
        assertThat(s.accelerator).isNull()
    }
}
