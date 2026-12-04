package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class VolumetricWeightTest {
    private val courier = BoxDimensions(0.40, 0.30, 0.20)

    @Test
    fun defaultDivisorGivesCourierWeight() {
        assertThat(VolumetricWeight.DEFAULT_DIVISOR).isEqualTo(5000)
        assertThat(VolumetricWeight.kg(courier)).isWithin(1e-9).of(4.8)
    }

    @Test
    fun customDivisor() {
        assertThat(VolumetricWeight.kg(courier, divisorCm3PerKg = 6000)).isWithin(1e-9).of(4.0)
    }

    @Test
    fun roundingStepRoundsUp() {
        assertThat(VolumetricWeight.kg(courier, roundingStepKg = 0.5)).isWithin(1e-9).of(5.0)
        assertThat(VolumetricWeight.kg(courier, roundingStepKg = 1.0)).isWithin(1e-9).of(5.0)
        assertThat(VolumetricWeight.kg(courier, roundingStepKg = 0.1)).isWithin(1e-9).of(4.8)
    }

    @Test
    fun exactMultipleIsNotBumpedByFloatError() {
        // 0.5 * 0.4 * 0.25 m = 50000 cm3 -> exactly 10 kg, which must stay 10.0 with a 0.5 step.
        val d = BoxDimensions(0.5, 0.4, 0.25)
        assertThat(VolumetricWeight.kg(d, roundingStepKg = 0.5)).isWithin(1e-9).of(10.0)
        val tricky = BoxDimensions(0.1, 0.1, 0.3)
        assertThat(VolumetricWeight.kg(tricky, divisorCm3PerKg = 1000, roundingStepKg = 0.1)).isWithin(1e-9).of(3.0)
    }

    @Test
    fun chargeableIsTheLargerWeight() {
        assertThat(VolumetricWeight.chargeableKg(3.2, 4.8)).isEqualTo(4.8)
        assertThat(VolumetricWeight.chargeableKg(7.5, 4.8)).isEqualTo(7.5)
    }

    @Test
    fun invalidArgumentsThrow() {
        assertThrows(IllegalArgumentException::class.java) { VolumetricWeight.kg(courier, divisorCm3PerKg = 0) }
        assertThrows(IllegalArgumentException::class.java) { VolumetricWeight.kg(courier, roundingStepKg = -1.0) }
    }
}
