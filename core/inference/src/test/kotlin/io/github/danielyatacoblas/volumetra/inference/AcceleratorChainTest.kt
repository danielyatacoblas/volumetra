package io.github.danielyatacoblas.volumetra.inference

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class AcceleratorChainTest {

    private val chain = AcceleratorChain()

    /** Factory that fails for [failing] and records every accelerator it was asked for. */
    private class Recorder(private val failing: Set<Accelerator>) {
        val tried = mutableListOf<Accelerator>()

        fun create(accelerator: Accelerator): String {
            tried.add(accelerator)
            if (accelerator in failing) throw IllegalStateException("$accelerator unavailable")
            return "backend-$accelerator"
        }
    }

    @Test
    fun firstAcceleratorWinsWhenAvailable() {
        val recorder = Recorder(emptySet())
        val result = chain.select { recorder.create(it) }
        assertThat(result.accelerator).isEqualTo(Accelerator.NPU)
        assertThat(result.backend).isEqualTo("backend-NPU")
        assertThat(result.attempts).containsExactly(Attempt(Accelerator.NPU, null))
        assertThat(recorder.tried).containsExactly(Accelerator.NPU)
    }

    @Test
    fun npuFailureFallsBackToGpu() {
        val recorder = Recorder(setOf(Accelerator.NPU))
        val result = chain.select { recorder.create(it) }
        assertThat(result.accelerator).isEqualTo(Accelerator.GPU)
        assertThat(result.attempts).containsExactly(
            Attempt(Accelerator.NPU, "NPU unavailable"),
            Attempt(Accelerator.GPU, null)
        ).inOrder()
    }

    @Test
    fun allFailThrowsWithThreeAttempts() {
        val recorder = Recorder(Accelerator.entries.toSet())
        val e = assertThrows(NoAcceleratorAvailableException::class.java) {
            chain.select { recorder.create(it) }
        }
        assertThat(e.attempts).hasSize(3)
        assertThat(e.attempts.map { it.accelerator })
            .containsExactly(Accelerator.NPU, Accelerator.GPU, Accelerator.CPU).inOrder()
        assertThat(e.attempts.all { it.error != null }).isTrue()
        assertThat(e.message).contains("CPU unavailable")
    }

    @Test
    fun forcedCpuIsTriedFirstAndOnly() {
        val recorder = Recorder(emptySet())
        val result = chain.select(forced = Accelerator.CPU) { recorder.create(it) }
        assertThat(result.accelerator).isEqualTo(Accelerator.CPU)
        assertThat(result.attempts).hasSize(1)
        assertThat(recorder.tried).containsExactly(Accelerator.CPU)
    }

    @Test
    fun forcedGpuFailureFallsBackInDefaultOrderNpuThenCpu() {
        // Documented: after the forced one, the rest of `order` in default order (NPU, then CPU).
        val recorder = Recorder(setOf(Accelerator.GPU, Accelerator.NPU))
        val result = chain.select(forced = Accelerator.GPU) { recorder.create(it) }
        assertThat(recorder.tried).containsExactly(Accelerator.GPU, Accelerator.NPU, Accelerator.CPU).inOrder()
        assertThat(result.accelerator).isEqualTo(Accelerator.CPU)
        assertThat(result.attempts).hasSize(3)
    }

    @Test
    fun forcedGpuFailureUsesNpuWhenAvailable() {
        val recorder = Recorder(setOf(Accelerator.GPU))
        val result = chain.select(forced = Accelerator.GPU) { recorder.create(it) }
        assertThat(result.accelerator).isEqualTo(Accelerator.NPU)
        assertThat(chain.sequence(Accelerator.GPU))
            .containsExactly(Accelerator.GPU, Accelerator.NPU, Accelerator.CPU).inOrder()
    }

    @Test
    fun customOrderSkipsDuplicates() {
        val custom = AcceleratorChain(listOf(Accelerator.GPU, Accelerator.CPU))
        assertThat(custom.sequence(Accelerator.CPU)).containsExactly(Accelerator.CPU, Accelerator.GPU).inOrder()
        val recorder = Recorder(setOf(Accelerator.CPU))
        val result = custom.select(forced = Accelerator.CPU) { recorder.create(it) }
        assertThat(result.accelerator).isEqualTo(Accelerator.GPU)
        assertThat(recorder.tried).containsExactly(Accelerator.CPU, Accelerator.GPU).inOrder()
    }

    @Test
    fun forcedOutsideOrderIsStillTriedFirst() {
        val custom = AcceleratorChain(listOf(Accelerator.CPU))
        assertThat(custom.sequence(Accelerator.NPU)).containsExactly(Accelerator.NPU, Accelerator.CPU).inOrder()
    }

    @Test
    fun exceptionWithoutMessageRecordsClassName() {
        val result = chain.select { acc ->
            if (acc == Accelerator.NPU) throw UnsupportedOperationException()
            acc.name
        }
        assertThat(result.attempts[0].error).isEqualTo("UnsupportedOperationException")
        assertThat(result.backend).isEqualTo("GPU")
    }

    @Test
    fun errorsAreCaughtNotOnlyExceptions() {
        val result = chain.select { acc ->
            if (acc != Accelerator.CPU) throw UnsatisfiedLinkError("no native lib")
            acc
        }
        assertThat(result.accelerator).isEqualTo(Accelerator.CPU)
        assertThat(result.attempts[1].error).isEqualTo("no native lib")
    }

    @Test
    fun emptyOrderThrowsWithNoAttempts() {
        val e = assertThrows(NoAcceleratorAvailableException::class.java) {
            AcceleratorChain(emptyList()).select { it }
        }
        assertThat(e.attempts).isEmpty()
    }
}
