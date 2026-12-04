package io.github.danielyatacoblas.volumetra.feature.measure

import io.github.danielyatacoblas.volumetra.inference.Accelerator
import io.github.danielyatacoblas.volumetra.inference.InferenceEngine
import io.github.danielyatacoblas.volumetra.inference.InferenceEngineFactory
import io.github.danielyatacoblas.volumetra.inference.ModelSpec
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

    /** Human-readable model status for the debug overlay. */
    var status: String = "Modelo sin cargar"
        private set

    fun current(tier: ModelTier): InferenceEngine? {
        val key = tier to forcedAccelerator
        if (key == builtFor) return engine
        close()
        builtFor = key
        val spec = specFor(tier) ?: specFor(ModelTier.FULL)
        if (spec == null || !modelAvailable(spec)) {
            status = "Modelo no instalado (${spec?.assetPath ?: "sin spec"}): medición por mira central"
            return null
        }
        engine = try {
            factory.create(spec, forcedAccelerator).also { e ->
                e.warmup()
                status = "${e.spec.assetPath} en ${e.activeAccelerator}"
            }
        } catch (e: Exception) {
            status = "No se pudo cargar el modelo: ${e.message}"
            null
        }
        return engine
    }

    override fun close() {
        engine?.close()
        engine = null
    }
}
