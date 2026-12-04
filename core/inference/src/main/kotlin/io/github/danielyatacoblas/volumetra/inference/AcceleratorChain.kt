package io.github.danielyatacoblas.volumetra.inference

import kotlin.coroutines.cancellation.CancellationException

/**
 * Tries accelerators in [order] until one creates a backend.
 *
 * With a forced accelerator, it is tried first and then the rest of [order] in default order
 * (e.g. forced GPU with default order tries GPU, NPU, CPU). Duplicates are skipped.
 */
class AcceleratorChain(
    val order: List<Accelerator> = listOf(Accelerator.NPU, Accelerator.GPU, Accelerator.CPU)
) {
    /** Accelerators in the order [select] would try them for [forced]. */
    fun sequence(forced: Accelerator? = null): List<Accelerator> =
        if (forced == null) order.distinct() else (listOf(forced) + order).distinct()

    /**
     * Calls [create] per accelerator; any thrown error (except coroutine cancellation) is recorded as a failed
     * [Attempt] and the next accelerator is tried. Throws [NoAcceleratorAvailableException] when all fail.
     */
    fun <T> select(forced: Accelerator? = null, create: (Accelerator) -> T): ChainResult<T> {
        val attempts = ArrayList<Attempt>()
        for (accelerator in sequence(forced)) {
            val backend = try {
                create(accelerator)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                attempts.add(Attempt(accelerator, e.message ?: e::class.java.simpleName))
                continue
            }
            attempts.add(Attempt(accelerator, null))
            return ChainResult(backend, accelerator, attempts.toList())
        }
        throw NoAcceleratorAvailableException(attempts.toList())
    }
}
