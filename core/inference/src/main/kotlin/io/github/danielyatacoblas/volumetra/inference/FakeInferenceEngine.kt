package io.github.danielyatacoblas.volumetra.inference

import io.github.danielyatacoblas.volumetra.imaging.PreprocessResult

/**
 * Scripted [InferenceEngine] for tests and previews. Counts [detectCalls] and [warmupCalls] (one per call).
 * Not thread-safe. Calls after [close] throw [IllegalStateException].
 */
class FakeInferenceEngine(
    override val spec: ModelSpec = ModelSpec.EFFICIENTDET_LITE0,
    override val activeAccelerator: Accelerator? = Accelerator.CPU,
    private val script: (PreprocessResult) -> List<Detection> = { emptyList() }
) : InferenceEngine {
    override val attempts: List<Attempt> = listOfNotNull(activeAccelerator?.let { Attempt(it, null) })

    var detectCalls: Int = 0
        private set

    var warmupCalls: Int = 0
        private set

    var closed: Boolean = false
        private set

    override fun warmup(iterations: Int) {
        check(!closed) { "Engine closed" }
        require(iterations >= 0) { "iterations must be >= 0" }
        warmupCalls++
    }

    override fun detect(input: PreprocessResult): List<Detection> {
        check(!closed) { "Engine closed" }
        detectCalls++
        return script(input)
    }

    override fun close() {
        closed = true
    }
}
