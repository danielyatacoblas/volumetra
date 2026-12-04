package io.github.danielyatacoblas.volumetra.inference

/** Backend created by [AcceleratorChain] plus the accelerator used and every attempt made. */
data class ChainResult<T>(val backend: T, val accelerator: Accelerator, val attempts: List<Attempt>)
