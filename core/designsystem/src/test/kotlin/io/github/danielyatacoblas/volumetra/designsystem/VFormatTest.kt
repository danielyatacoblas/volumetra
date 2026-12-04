package io.github.danielyatacoblas.volumetra.designsystem

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class VFormatTest {
    @Test
    fun centimetresUseOneDecimalAndDot() {
        assertThat(VFormat.cm(39.94)).isEqualTo("39.9")
        assertThat(VFormat.cm(20.0)).isEqualTo("20.0")
    }

    @Test
    fun dimsJoinWithTimesSign() {
        assertThat(VFormat.dims(40.0, 30.25, 20.0)).isEqualTo("40.0 × 30.3 × 20.0")
    }

    @Test
    fun smallVolumesInCubicCentimetres() {
        assertThat(VFormat.volume(648.0)).isEqualTo("648 cm³")
        assertThat(VFormat.volume(9_999.0)).isEqualTo("9,999 cm³")
    }

    @Test
    fun largeVolumesInCubicMetres() {
        assertThat(VFormat.volume(24_142.0)).isEqualTo("0.024 m³")
        assertThat(VFormat.volume(1_000_000.0)).isEqualTo("1.000 m³")
    }

    @Test
    fun kilogramsAndDivisor() {
        assertThat(VFormat.kg(4.8284)).isEqualTo("4.83 kg")
        assertThat(VFormat.divisor(5000)).isEqualTo("÷5000")
    }
}
