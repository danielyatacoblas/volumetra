package io.github.danielyatacoblas.volumetra.feature.measure

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.inference.Accelerator
import io.github.danielyatacoblas.volumetra.inference.FakeInferenceEngine
import io.github.danielyatacoblas.volumetra.inference.InferenceEngineFactory
import io.github.danielyatacoblas.volumetra.inference.ModelSpec
import io.github.danielyatacoblas.volumetra.inference.ModelStatus
import io.github.danielyatacoblas.volumetra.perf.ModelTier
import org.junit.Test

class EngineHolderTest {
    private val created = mutableListOf<FakeInferenceEngine>()
    private val factory = InferenceEngineFactory { spec, forced ->
        FakeInferenceEngine(spec, forced ?: Accelerator.GPU).also { created += it }
    }

    private fun holder(available: Boolean = true) = EngineHolder(
        factory = factory,
        specFor = { ModelSpec.EFFICIENTDET_LITE0 },
        modelAvailable = { available }
    )

    @Test
    fun missingModelGivesNullAndStatus() {
        val h = holder(available = false)
        assertThat(h.current(ModelTier.FULL)).isNull()
        assertThat(h.status).isEqualTo(ModelStatus.Missing(ModelSpec.EFFICIENTDET_LITE0.assetPath))
        assertThat(created).isEmpty()
    }

    @Test
    fun buildsOnceAndWarmsUp() {
        val h = holder()
        val e1 = h.current(ModelTier.FULL)
        val e2 = h.current(ModelTier.FULL)
        assertThat(e1).isSameInstanceAs(e2)
        assertThat(created).hasSize(1)
        assertThat(created[0].warmupCalls).isEqualTo(1)
        assertThat(h.status).isEqualTo(ModelStatus.Loaded(ModelSpec.EFFICIENTDET_LITE0.assetPath, Accelerator.GPU))
    }

    @Test
    fun forcingAcceleratorRebuildsAndClosesOld() {
        val h = holder()
        h.current(ModelTier.FULL)
        h.forcedAccelerator = Accelerator.CPU
        val e = h.current(ModelTier.FULL)
        assertThat(e!!.activeAccelerator).isEqualTo(Accelerator.CPU)
        assertThat(created).hasSize(2)
        assertThat(created[0].closed).isTrue()
    }

    @Test
    fun tierChangeRebuilds() {
        val h = holder()
        h.current(ModelTier.FULL)
        h.current(ModelTier.LITE)
        assertThat(created).hasSize(2)
    }

    @Test
    fun factoryFailureIsReportedNotThrown() {
        val h = EngineHolder(
            factory = { _, _ -> throw IllegalStateException("boom") },
            specFor = { ModelSpec.EFFICIENTDET_LITE0 },
            modelAvailable = { true }
        )
        assertThat(h.current(ModelTier.FULL)).isNull()
        assertThat(h.status).isEqualTo(ModelStatus.Failed("boom"))
    }
}
