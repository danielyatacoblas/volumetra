package io.github.danielyatacoblas.volumetra.feature.measure

import io.github.danielyatacoblas.volumetra.inference.Accelerator
import io.github.danielyatacoblas.volumetra.inference.InferenceEngine
import io.github.danielyatacoblas.volumetra.inference.InferenceEngineFactory
import io.github.danielyatacoblas.volumetra.inference.ModelSpec
import io.github.danielyatacoblas.volumetra.inference.ModelStatus
import io.github.danielyatacoblas.volumetra.perf.ModelTier

/**
 * Owns the current [InferenceEngine]. Rebuilds it when the forced accelerator or the
 * model tier changes. A missing model is not fatal: the pipeline then measures the
 * object under the central reticle without detection.
 *
 * Call only from the inference thread.
 */
class EngineHolder(
    private val factory: InferenceEngineFactory,
    private val specFor: (ModelTier) -> ModelSpec?,
    private val modelAvailable: (ModelSpec) -> Boolean
) : AutoCloseable {
    private var engine: InferenceEngine? = null
    private var builtFor: Pair<ModelTier, Accelerator?>? = null

    var forcedAccelerator: Accelerator? = null

    /** Model status for the debug overlay. */
    var status: ModelStatus = ModelStatus.NotLoaded
        private set

    fun current(tier: ModelTier): InferenceEngine? {
        val key = tier to forcedAccelerator
        if (key == builtFor) return engine
        close()
        builtFor = key
        val spec = specFor(tier) ?: specFor(ModelTier.FULL)
        if (spec == null || !modelAvailable(spec)) {
            status = ModelStatus.Missing(spec?.assetPath)
            return null
        }
        engine = try {
            factory.create(spec, forcedAccelerator).also { e ->
                e.warmup()
                status = ModelStatus.Loaded(e.spec.assetPath, e.activeAccelerator)
            }
        } catch (e: Exception) {
            status = ModelStatus.Failed(e.message)
            null
        }
        return engine
    }

    override fun close() {
        engine?.close()
        engine = null
    }
}
