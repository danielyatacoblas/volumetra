package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertThat
import kotlin.random.Random
import org.junit.Test

class MeasurementStabilizerTest {
    private fun noisy(random: Random, l: Double, w: Double, h: Double, rel: Double): BoxDimensions {
        fun jitter(v: Double) = v * (1.0 + (random.nextDouble() * 2.0 - 1.0) * rel)
        return BoxDimensions(jitter(l), jitter(w), jitter(h))
    }

    @Test
    fun notStableBeforeMinSamples() {
        val s = MeasurementStabilizer()
        repeat(4) {
            val r = s.add(BoxDimensions(0.4, 0.3, 0.2))
            assertThat(r.isStable).isFalse()
            assertThat(r.samples).isEqualTo(it + 1)
        }
        assertThat(s.add(BoxDimensions(0.4, 0.3, 0.2)).isStable).isTrue()
    }

    @Test
    fun noisyStreamStabilizesNearTruth() {
        val s = MeasurementStabilizer()
        val random = Random(60)
        var last: StabilizedResult? = null
        repeat(30) { last = s.add(noisy(random, 0.40, 0.30, 0.20, rel = 0.004)) }
        val result = last!!
        assertThat(result.isStable).isTrue()
        assertThat(result.samples).isEqualTo(9)
        assertThat(result.dimensions.lengthM).isWithin(0.002).of(0.40)
        assertThat(result.dimensions.widthM).isWithin(0.002).of(0.30)
        assertThat(result.dimensions.heightM).isWithin(0.002).of(0.20)
    }

    @Test
    fun tooNoisyStreamIsNotStable() {
        val s = MeasurementStabilizer()
        val random = Random(61)
        var last: StabilizedResult? = null
        repeat(30) { last = s.add(noisy(random, 0.40, 0.30, 0.20, rel = 0.04)) }
        assertThat(last!!.isStable).isFalse()
    }

    @Test
    fun jumpResetsStabilityThenRecovers() {
        val s = MeasurementStabilizer()
        repeat(10) { s.add(BoxDimensions(0.40, 0.30, 0.20)) }
        val jump = s.add(BoxDimensions(0.55, 0.30, 0.20))
        assertThat(jump.isStable).isFalse()
        assertThat(jump.samples).isEqualTo(1)
        assertThat(jump.dimensions.lengthM).isWithin(1e-12).of(0.55)
        var r = jump
        repeat(4) { r = s.add(BoxDimensions(0.55, 0.30, 0.20)) }
        assertThat(r.isStable).isTrue()
    }

    @Test
    fun resetClearsWindow() {
        val s = MeasurementStabilizer(window = 5, minSamples = 3)
        repeat(5) { s.add(BoxDimensions(0.4, 0.3, 0.2)) }
        s.reset()
        val r = s.add(BoxDimensions(0.4, 0.3, 0.2))
        assertThat(r.samples).isEqualTo(1)
        assertThat(r.isStable).isFalse()
    }
}
