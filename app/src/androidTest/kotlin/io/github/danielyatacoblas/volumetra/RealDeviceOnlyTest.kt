package io.github.danielyatacoblas.volumetra

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.imaging.ModelInputPreprocessor
import io.github.danielyatacoblas.volumetra.imaging.RgbImage
import io.github.danielyatacoblas.volumetra.inference.Accelerator
import io.github.danielyatacoblas.volumetra.inference.LiteRtEngine
import io.github.danielyatacoblas.volumetra.inference.ModelSpec
import org.junit.Assume.assumeTrue
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Needs the downloaded model (tools/download_model.ps1) and, for NPU, a real phone.
 * Skipped (assumption) when the model is not in assets.
 */
@RunWith(AndroidJUnit4::class)
class RealDeviceOnlyTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val spec = ModelSpec.EFFICIENTDET_LITE0

    private fun assumeModel() {
        val name = spec.assetPath.substringAfterLast('/')
        val present = context.assets.list("models")?.contains(name) == true
        assumeTrue("Model not downloaded", present)
    }

    @Test
    fun chainPicksSomeAcceleratorAndRuns() {
        assumeModel()
        LiteRtEngine.Factory(context).create(spec, null).use { engine ->
            assertThat(engine.activeAccelerator).isNotNull()
            val input = ModelInputPreprocessor(spec.inputSize, spec.format).process(RgbImage(64, 48, IntArray(64 * 48)))
            engine.detect(input)
        }
    }

    @Test
    fun forcedCpuAlwaysWorks() {
        assumeModel()
        LiteRtEngine.Factory(context).create(spec, Accelerator.CPU).use { engine ->
            assertThat(engine.activeAccelerator).isEqualTo(Accelerator.CPU)
        }
    }

    @Ignore("Pendiente: fixtures con ~20 fotos + depth grabados en equipo real (S5)")
    @Test
    fun recordedFixturesMeasureWithinOneCentimeter() = Unit
}
