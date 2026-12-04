package io.github.danielyatacoblas.volumetra.feature.debugoverlay

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.inference.Accelerator
import io.github.danielyatacoblas.volumetra.inference.Attempt
import io.github.danielyatacoblas.volumetra.perf.GovernorMode
import io.github.danielyatacoblas.volumetra.perf.PerfSnapshot
import io.github.danielyatacoblas.volumetra.perf.Stage
import io.github.danielyatacoblas.volumetra.perf.StageStats
import io.github.danielyatacoblas.volumetra.perf.ThermalReading
import io.github.danielyatacoblas.volumetra.perf.ThermalStatus
import org.junit.Test

class DebugFormatTest {
    private val perf = PerfSnapshot(
        fps = 29.5,
        stages = mapOf(Stage.INFER to StageStats(7.25, 11.5, 40), Stage.YUV to StageStats(0.0, 0.0, 0)),
        accelerator = "GPU",
        thermal = ThermalReading(ThermalStatus.MODERATE, 0.86f),
        mode = GovernorMode.SAVER,
        reductions = listOf("FPS 30→15")
    )

    @Test
    fun showsFpsAcceleratorAndChain() {
        val lines = DebugFormat.lines(
            perf,
            listOf(Attempt(Accelerator.NPU, "sin runtime"), Attempt(Accelerator.GPU, null)),
            "model ok",
            3
        )
        assertThat(lines[0]).isEqualTo("FPS 29.5 · descartados 3")
        assertThat(lines).contains("Acelerador: GPU")
        assertThat(lines).contains("Cadena: NPU ✗ → GPU ok")
        assertThat(lines).contains("model ok")
    }

    @Test
    fun showsOnlyStagesWithSamples() {
        val lines = DebugFormat.lines(perf, emptyList(), "", 0)
        assertThat(lines.any { it.startsWith("infer") && it.contains("p50    7.3 ms") }).isTrue()
        assertThat(lines.none { it.startsWith("yuv") }).isTrue()
    }

    @Test
    fun showsThermalAndReductions() {
        val lines = DebugFormat.lines(perf, emptyList(), "", 0)
        assertThat(lines).contains("Térmica: MODERATE · headroom(10 s) 0.86 · modo SAVER")
        assertThat(lines).contains("Bajó: FPS 30→15")
    }

    @Test
    fun missingThermalAndHeadroom() {
        val noThermal = DebugFormat.lines(perf.copy(thermal = null), emptyList(), "", 0)
        assertThat(noThermal).contains("Térmica: —")
        val noHeadroom = DebugFormat.lines(perf.copy(thermal = ThermalReading(ThermalStatus.NONE)), emptyList(), "", 0)
        assertThat(noHeadroom.any { it.contains("headroom(10 s) n/d") }).isTrue()
    }

    @Test
    fun emptySnapshotHasNoAccelerator() {
        val lines = DebugFormat.lines(PerfSnapshot.EMPTY, emptyList(), "", 0)
        assertThat(lines).contains("Acelerador: —")
    }
}
