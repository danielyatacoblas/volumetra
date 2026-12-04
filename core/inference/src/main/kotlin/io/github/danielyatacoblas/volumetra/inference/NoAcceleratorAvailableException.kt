package io.github.danielyatacoblas.volumetra.inference

/** Thrown when every accelerator in the chain failed; [attempts] lists each failure. */
class NoAcceleratorAvailableException(val attempts: List<Attempt>) : Exception(describe(attempts))

private fun describe(attempts: List<Attempt>): String = if (attempts.isEmpty()) {
    "No accelerator available: none tried"
} else {
    "No accelerator available: " + attempts.joinToString { "${it.accelerator}=${it.error}" }
}
