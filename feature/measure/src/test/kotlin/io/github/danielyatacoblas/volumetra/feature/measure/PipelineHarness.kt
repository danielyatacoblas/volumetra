package io.github.danielyatacoblas.volumetra.feature.measure

import io.github.danielyatacoblas.volumetra.fixtures.Fixtures
import io.github.danielyatacoblas.volumetra.fixtures.SceneCase
import io.github.danielyatacoblas.volumetra.fixtures.SyntheticDepthRenderer
import io.github.danielyatacoblas.volumetra.frames.CameraFrame
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import io.github.danielyatacoblas.volumetra.imaging.YuvPlanes
import io.github.danielyatacoblas.volumetra.inference.FakeInferenceEngine
import io.github.danielyatacoblas.volumetra.inference.InferenceEngine
import io.github.danielyatacoblas.volumetra.perf.FakeClock
import io.github.danielyatacoblas.volumetra.perf.FpsCounter
import io.github.danielyatacoblas.volumetra.perf.StageTimer
import io.github.danielyatacoblas.volumetra.perf.ThermalGovernor
import kotlin.random.Random

/** Builds pipelines and frames from synthetic scenes. */
internal class PipelineHarness(engine: InferenceEngine? = null) {
    val clock = FakeClock()
    val governor = ThermalGovernor(clock, sdkInt = 35)
    val engine: InferenceEngine? = engine
    val pipeline = MeasurePipeline(
        engines = { this.engine },
        timer = StageTimer(clock),
        fps = FpsCounter(clock),
        governor = governor,
        clock = clock
    )

    fun frameFor(
        case: SceneCase,
        kind: FrameSourceKind = FrameSourceKind.SYNTHETIC,
        noiseStdM: Double = 0.0,
        dropoutRate: Double = 0.0,
        seed: Int = 1,
        withImage: Boolean = false
    ): CameraFrame {
        val imageK = Fixtures.imageIntrinsics(IMAGE_W, IMAGE_H)
        val depthK = imageK.scaledTo(DEPTH_W, DEPTH_H)
        val depth = SyntheticDepthRenderer.render(
            case.scene,
            depthK,
            case.cameraToWorld,
            noiseStdM,
            dropoutRate,
            Random(seed)
        )
        clock.now += FRAME_NANOS
        return CameraFrame(
            timestampNanos = clock.now,
            kind = kind,
            image = if (withImage) grayImage() else null,
            cameraToWorld = case.cameraToWorld,
            imageIntrinsics = imageK,
            depth = if (kind == FrameSourceKind.SYNTHETIC || kind == FrameSourceKind.ARCORE_DEPTH) depth else null
        )
    }

    companion object {
        const val IMAGE_W = 640
        const val IMAGE_H = 480
        const val DEPTH_W = 160
        const val DEPTH_H = 120
        const val FRAME_NANOS = 33_000_000L

        fun grayImage(w: Int = 64, h: Int = 48): YuvPlanes {
            val cw = w / 2
            val ch = h / 2
            return YuvPlanes(
                w,
                h,
                ByteArray(w * h) {
                    100
                },
                ByteArray(cw * ch) { -128 },
                ByteArray(cw * ch) { -128 },
                w,
                cw,
                1
            )
        }

        fun countingEngine(): FakeInferenceEngine = FakeInferenceEngine()
    }
}
