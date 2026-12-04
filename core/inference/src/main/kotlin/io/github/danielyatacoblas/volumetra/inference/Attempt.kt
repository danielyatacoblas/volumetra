package io.github.danielyatacoblas.volumetra.inference

/** One accelerator try: [error] is null on success, else the failure message. */
data class Attempt(val accelerator: Accelerator, val error: String?)
