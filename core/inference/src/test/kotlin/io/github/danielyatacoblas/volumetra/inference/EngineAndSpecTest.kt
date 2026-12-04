package io.github.danielyatacoblas.volumetra.inference

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.imaging.InputFormat
import io.github.danielyatacoblas.volumetra.imaging.LetterboxTransform
import io.github.danielyatacoblas.volumetra.imaging.PreprocessResult
import org.junit.Assert.assertThrows
import org.junit.Test

class EngineAndSpecTest {

    private val input = PreprocessResult(null, ByteArray(3), LetterboxTransform.of(1, 1, 1), 1)

    @Test
    fun fakeEngineCountsCallsAndRunsScript() {
        val det = Detection(BoxF(0.2f, 0.2f, 0.6f, 0.6f), 0.9f, 0)
        val engine = FakeInferenceEngine(script = { listOf(det) })
        engine.warmup()
        engine.warmup(5)
        assertThat(engine.detect(input)).containsExactly(det)
        assertThat(engine.detect(input)).containsExactly(det)
        assertThat(engine.warmupCalls).isEqualTo(2)
        assertThat(engine.detectCalls).isEqualTo(2)
    }

    @Test
    fun fakeEngineDefaults() {
        val engine = FakeInferenceEngine()
        assertThat(engine.spec).isEqualTo(ModelSpec.EFFICIENTDET_LITE0)
        assertThat(engine.activeAccelerator).isEqualTo(Accelerator.CPU)
        assertThat(engine.attempts).containsExactly(Attempt(Accelerator.CPU, null))
        assertThat(engine.detect(input)).isEmpty()
    }

    @Test
    fun fakeEngineRejectsUseAfterClose() {
        val engine = FakeInferenceEngine()
        engine.close()
        assertThat(engine.closed).isTrue()
        assertThrows(IllegalStateException::class.java) { engine.detect(input) }
    }

    @Test
    fun factoryIsFunInterface() {
        val factory = InferenceEngineFactory { spec, forced -> FakeInferenceEngine(spec, forced ?: Accelerator.GPU) }
        val engine = factory.create(ModelSpec.YOLOX_TINY, null)
        assertThat(engine.spec.inputSize).isEqualTo(416)
        assertThat(engine.activeAccelerator).isEqualTo(Accelerator.GPU)
    }

    @Test
    fun presetsMatchModels() {
        val ssd = ModelSpec.EFFICIENTDET_LITE0
        assertThat(ssd.assetPath).isEqualTo("models/efficientdet_lite0.tflite")
        assertThat(ssd.inputSize).isEqualTo(320)
        assertThat(ssd.format).isEqualTo(InputFormat.UINT8)
        assertThat(ssd.outputType).isEqualTo(OutputType.SSD_POSTPROCESSED)
        val yolox = ModelSpec.YOLOX_TINY
        assertThat(yolox.assetPath).isEqualTo("models/yolox_tiny.tflite")
        assertThat(yolox.inputSize).isEqualTo(416)
        assertThat(yolox.format).isEqualTo(InputFormat.FLOAT32_0_1)
        assertThat(yolox.outputType).isEqualTo(OutputType.YOLOX_RAW)
        assertThat(yolox.numClasses).isEqualTo(80)
        assertThat(yolox.scoreThreshold).isEqualTo(0.4f)
    }

    @Test
    fun cocoLabelMaps() {
        assertThat(CocoLabels.COCO_80).hasSize(80)
        assertThat(CocoLabels.COCO_80.toSet()).hasSize(80)
        assertThat(CocoLabels.COCO_90).hasSize(90)
        assertThat(CocoLabels.COCO_90[0]).isEqualTo("person")
        assertThat(CocoLabels.COCO_90[11]).isEqualTo(CocoLabels.UNKNOWN)
        assertThat(CocoLabels.COCO_90[12]).isEqualTo("stop sign")
        assertThat(CocoLabels.COCO_90[89]).isEqualTo("toothbrush")
        assertThat(CocoLabels.COCO_90.filter { it != CocoLabels.UNKNOWN }).isEqualTo(CocoLabels.COCO_80)
    }
}
