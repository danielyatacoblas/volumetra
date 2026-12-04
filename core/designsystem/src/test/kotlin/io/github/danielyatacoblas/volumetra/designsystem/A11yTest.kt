package io.github.danielyatacoblas.volumetra.designsystem

import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.Test

class A11yTest {
    private val en = "%1\$s by %2\$s by %3\$s centimetres, %4\$s kilograms volumetric"
    private val enNoWeight = "%1\$s by %2\$s by %3\$s centimetres"
    private val es = "%1\$s por %2\$s por %3\$s centímetros, %4\$s kilogramos de peso volumétrico"

    @Test
    fun readoutReadsDimensionsThenWeight() {
        val text = ReadoutDescription.of(40.0, 30.2, 20.1, 4.857, Locale.ENGLISH, en, enNoWeight)
        assertThat(text).isEqualTo("40.0 by 30.2 by 20.1 centimetres, 4.86 kilograms volumetric")
    }

    @Test
    fun readoutWithoutWeightOmitsIt() {
        val text = ReadoutDescription.of(40.0, 30.2, 20.1, null, Locale.ENGLISH, en, enNoWeight)
        assertThat(text).isEqualTo("40.0 by 30.2 by 20.1 centimetres")
    }

    @Test
    fun readoutNumbersFollowTheLocale() {
        val text = ReadoutDescription.of(40.0, 30.2, 20.1, 4.857, Locale.forLanguageTag("es"), es, enNoWeight)
        assertThat(text).isEqualTo("40,0 por 30,2 por 20,1 centímetros, 4,86 kilogramos de peso volumétrico")
    }

    @Test
    fun onlyZeroScaleIsReducedMotion() {
        assertThat(isReducedMotion(0f)).isTrue()
        assertThat(isReducedMotion(0.5f)).isFalse()
        assertThat(isReducedMotion(1f)).isFalse()
    }
}
