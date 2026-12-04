package io.github.danielyatacoblas.volumetra.inference

/** Creates an [InferenceEngine] for [ModelSpec], optionally forcing an accelerator first. */
fun interface InferenceEngineFactory {
    fun create(spec: ModelSpec, forced: Accelerator?): InferenceEngine
}
