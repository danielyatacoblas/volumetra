package io.github.danielyatacoblas.volumetra.feature.measure

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.fixtures.CameraRigs
import io.github.danielyatacoblas.volumetra.fixtures.Scenes
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import io.github.danielyatacoblas.volumetra.perf.Stage
import io.github.danielyatacoblas.volumetra.perf.ThermalReading
import io.github.danielyatacoblas.volumetra.perf.ThermalStatus
import io.github.danielyatacoblas.volumetra.spatial.BoxDimensions
import io.github.danielyatacoblas.volumetra.spatial.Vec3
import kotlin.math.max
import org.junit.Test

class MeasurePipelineTest {

    private fun assertClose(actual: BoxDimensions, expected: BoxDimensions, tolM: Double = 0.01) {
        fun tol(e: Double) = max(tolM, e * 0.05)
        assertThat(actual.lengthM).isWithin(tol(expected.lengthM)).of(expected.lengthM)
        assertThat(actual.widthM).isWithin(tol(expected.widthM)).of(expected.widthM)
        assertThat(actual.heightM).isWithin(tol(expected.heightM)).of(expected.heightM)
    }

    @Test
    fun measuresEveryPresetSceneWithinTolerance() {
        Scenes.all().forEach { case ->
            val h = PipelineHarness()
            var state = h.pipeline.process(h.frameFor(case))
            repeat(8) { state = h.pipeline.process(h.frameFor(case)) }
            val d = state.dimensions
            assertThat(d).isNotNull()
            assertClose(d!!, case.expected)
        }
    }

    @Test
    fun noisyDepthStabilizesAndReportsReady() {
        val case = Scenes.courierBox()
        val h = PipelineHarness()
        var state = h.pipeline.process(h.frameFor(case, noiseStdM = 0.003, dropoutRate = 0.05, seed = 0))
        for (i in 1..12) state = h.pipeline.process(h.frameFor(case, noiseStdM = 0.003, dropoutRate = 0.05, seed = i))
        assertClose(state.dimensions!!, case.expected, tolM = 0.015)
        assertThat(state.volumetricKg).isNotNull()
        assertThat(state.stable).isTrue()
        assertThat(state.guidance).isEqualTo(Guidance.READY)
    }

    @Test
    fun volumetricWeightUsesDivisor() {
        val case = Scenes.courierBox()
        val h = PipelineHarness()
        repeat(6) { h.pipeline.process(h.frameFor(case)) }
        val kg5000 = h.pipeline.state.value.volumetricKg!!
        h.pipeline.setDivisor(6000)
        val kg6000 = h.pipeline.state.value.volumetricKg!!
        assertThat(kg6000).isWithin(1e-9).of(kg5000 * 5000 / 6000)
    }

    @Test
    fun overlayProjectsFourBottomAndTopCorners() {
        val h = PipelineHarness()
        val state = h.pipeline.process(h.frameFor(Scenes.shoeBox()))
        val overlay = state.overlay
        assertThat(overlay).isNotNull()
        assertThat(overlay!!.bottom).hasSize(4)
        assertThat(overlay.top).hasSize(4)
        (overlay.bottom + overlay.top).forEach {
            assertThat(it.x).isIn(com.google.common.collect.Range.closed(-0.1, 1.1))
            assertThat(it.y).isIn(com.google.common.collect.Range.closed(-0.1, 1.1))
        }
    }

    @Test
    fun criticalThermalPausesAndFreezes() {
        val h = PipelineHarness()
        val case = Scenes.courierBox()
        repeat(3) { h.pipeline.process(h.frameFor(case)) }
        val before = h.pipeline.state.value.dimensions
        h.pipeline.onThermalReading(ThermalReading(ThermalStatus.CRITICAL))
        val state = h.pipeline.process(h.frameFor(Scenes.tallBox()))
        assertThat(state.frozen).isTrue()
        assertThat(state.guidance).isEqualTo(Guidance.THERMAL_PAUSE)
        assertThat(state.dimensions).isEqualTo(before)
    }

    @Test
    fun moderateThermalRunsInferenceEveryOtherFrame() {
        val engine = PipelineHarness.countingEngine()
        val h = PipelineHarness(engine)
        val case = Scenes.courierBox()
        repeat(10) { h.pipeline.process(h.frameFor(case, withImage = true)) }
        assertThat(engine.detectCalls).isEqualTo(10)
        h.pipeline.onThermalReading(ThermalReading(ThermalStatus.MODERATE))
        repeat(10) { h.pipeline.process(h.frameFor(case, withImage = true)) }
        assertThat(engine.detectCalls).isEqualTo(15)
    }

    @Test
    fun inferenceStagesAreTimed() {
        val h = PipelineHarness(PipelineHarness.countingEngine())
        repeat(4) { h.pipeline.process(h.frameFor(Scenes.courierBox(), withImage = true)) }
        val stages = h.pipeline.state.value.perf.stages
        listOf(Stage.YUV, Stage.PRE, Stage.INFER, Stage.POST, Stage.DEPTH).forEach {
            assertThat(stages[it]!!.count).isEqualTo(4)
        }
        assertThat(h.pipeline.state.value.perf.accelerator).isEqualTo("CPU")
    }

    @Test
    fun noModelStillMeasuresWithReticle() {
        val h = PipelineHarness(engine = null)
        repeat(5) { h.pipeline.process(h.frameFor(Scenes.courierBox(), withImage = true)) }
        assertThat(h.pipeline.state.value.dimensions).isNotNull()
        assertThat(h.pipeline.state.value.detection).isNull()
    }

    @Test
    fun planeOnlySourceAsksForTaps() {
        val h = PipelineHarness()
        val state = h.pipeline.process(h.frameFor(Scenes.courierBox(), kind = FrameSourceKind.ARCORE_PLANE))
        assertThat(state.guidance).isEqualTo(Guidance.TAP_CORNERS)
        assertThat(state.dimensions).isNull()
    }

    @Test
    fun cameraXSourceAsksForReferenceCard() {
        val h = PipelineHarness()
        val state = h.pipeline.process(h.frameFor(Scenes.courierBox(), kind = FrameSourceKind.CAMERAX))
        assertThat(state.guidance).isEqualTo(Guidance.REFERENCE_CARD)
    }

    @Test
    fun farCameraAsksToComeCloser() {
        val base = Scenes.courierBox()
        val far = base.copy(cameraToWorld = CameraRigs.lookAt(Vec3(0.0, 2.2, 2.4), Vec3(0.0, 0.1, 0.0)))
        val h = PipelineHarness()
        val state = h.pipeline.process(h.frameFor(far))
        assertThat(state.guidance).isEqualTo(Guidance.TOO_FAR)
    }

    @Test
    fun manualResultFreezesAndMarksManual() {
        val h = PipelineHarness()
        h.pipeline.setManualResult(BoxDimensions(0.5, 0.4, 0.3))
        val s = h.pipeline.state.value
        assertThat(s.manual).isTrue()
        assertThat(s.frozen).isTrue()
        assertThat(s.volumetricKg).isWithin(1e-9).of(12.0)
        h.pipeline.reset()
        assertThat(h.pipeline.state.value.dimensions).isNull()
        assertThat(h.pipeline.state.value.frozen).isFalse()
    }

    @Test
    fun sessionCsvCollectsThermalSamples() {
        val h = PipelineHarness()
        h.pipeline.onThermalReading(ThermalReading(ThermalStatus.NONE, 0.3f))
        h.pipeline.onThermalReading(ThermalReading(ThermalStatus.MODERATE, 0.88f))
        val lines = h.pipeline.sessionCsv().trim().lines()
        assertThat(lines).hasSize(3)
        assertThat(lines[2]).contains("MODERATE")
    }
}
