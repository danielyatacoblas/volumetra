package io.github.danielyatacoblas.volumetra.perf

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PolicyTableTest {
    private val table = PolicyTable.DEFAULT

    private val normal = PipelinePolicy(
        inputSize = 320,
        inferEveryNFrames = 1,
        targetFps = 30,
        resolution = AnalysisResolution.HIGH,
        modelTier = ModelTier.FULL,
        preferPowerEfficiency = false,
        paused = false
    )

    private val severe = PipelinePolicy(
        inputSize = 256,
        inferEveryNFrames = 2,
        targetFps = 15,
        resolution = AnalysisResolution.LOW,
        modelTier = ModelTier.LITE,
        preferPowerEfficiency = true,
        paused = false
    )

    @Test
    fun noneAndLightUseFullQuality() {
        assertThat(table.policyFor(ThermalStatus.NONE, 35)).isEqualTo(normal)
        assertThat(table.policyFor(ThermalStatus.LIGHT, 35)).isEqualTo(normal)
        assertThat(table.policyFor(ThermalStatus.NONE, 31)).isEqualTo(normal)
    }

    @Test
    fun moderateHalvesInferenceAndFps() {
        val expected = normal.copy(inferEveryNFrames = 2, targetFps = 15)
        assertThat(table.policyFor(ThermalStatus.MODERATE, 35)).isEqualTo(expected)
        assertThat(table.policyFor(ThermalStatus.MODERATE, 31)).isEqualTo(expected)
    }

    @Test
    fun severeOnApi35PrefersPowerEfficiency() {
        assertThat(table.policyFor(ThermalStatus.SEVERE, 35)).isEqualTo(severe)
        assertThat(table.policyFor(ThermalStatus.SEVERE, 36).preferPowerEfficiency).isTrue()
    }

    @Test
    fun severeBelowApi35DoesNotPreferPowerEfficiency() {
        assertThat(table.policyFor(ThermalStatus.SEVERE, 34)).isEqualTo(severe.copy(preferPowerEfficiency = false))
        assertThat(table.policyFor(ThermalStatus.SEVERE, 31).preferPowerEfficiency).isFalse()
    }

    @Test
    fun criticalAndAbovePause() {
        listOf(ThermalStatus.CRITICAL, ThermalStatus.EMERGENCY, ThermalStatus.SHUTDOWN).forEach { status ->
            val policy = table.policyFor(status, 35)
            assertThat(policy.paused).isTrue()
            assertThat(policy).isEqualTo(severe.copy(paused = true))
        }
    }

    @Test
    fun onlyCriticalLevelsArePaused() {
        val paused = ThermalStatus.entries.filter { table.policyFor(it, 35).paused }
        assertThat(paused)
            .containsExactly(ThermalStatus.CRITICAL, ThermalStatus.EMERGENCY, ThermalStatus.SHUTDOWN)
            .inOrder()
    }

    @Test
    fun modeForEveryStatus() {
        val modes = ThermalStatus.entries.associateWith { table.modeFor(it) }
        assertThat(modes).containsExactly(
            ThermalStatus.NONE,
            GovernorMode.NORMAL,
            ThermalStatus.LIGHT,
            GovernorMode.NORMAL,
            ThermalStatus.MODERATE,
            GovernorMode.SAVER,
            ThermalStatus.SEVERE,
            GovernorMode.SAVER,
            ThermalStatus.CRITICAL,
            GovernorMode.CRITICAL,
            ThermalStatus.EMERGENCY,
            GovernorMode.CRITICAL,
            ThermalStatus.SHUTDOWN,
            GovernorMode.CRITICAL
        )
    }

    @Test
    fun analysisResolutionSizes() {
        assertThat(AnalysisResolution.HIGH.width to AnalysisResolution.HIGH.height).isEqualTo(640 to 480)
        assertThat(AnalysisResolution.LOW.width to AnalysisResolution.LOW.height).isEqualTo(320 to 240)
    }
}
