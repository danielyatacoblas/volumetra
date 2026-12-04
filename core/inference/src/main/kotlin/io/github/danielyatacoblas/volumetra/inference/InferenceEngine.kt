package io.github.danielyatacoblas.volumetra.inference

import io.github.danielyatacoblas.volumetra.imaging.PreprocessResult

/** On-device detector bound to one [ModelSpec] and one accelerator. Close to release native resources. */
interface InferenceEngine : AutoCloseable {
    val spec: ModelSpec

    /** Accelerator in use, or null if none. */
    val activeAccelerator: Accelerator?

    /** Accelerator attempts made while opening the engine. */
    val attempts: List<Attempt>

    /** Runs [iterations] dummy inferences to warm caches and compile kernels. */
    fun warmup(iterations: Int = 3)

    /** Runs inference; returns detections with boxes normalized to the SOURCE image. */
    fun detect(input: PreprocessResult): List<Detection>
}
