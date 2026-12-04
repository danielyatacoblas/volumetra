package io.github.danielyatacoblas.volumetra.designsystem

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ContrastTest {
    @Test
    fun blackOnWhiteIsTwentyOne() {
        assertThat(Contrast.ratio(BLACK, WHITE)).isWithin(1e-9).of(21.0)
        assertThat(Contrast.ratio(WHITE, BLACK)).isWithin(1e-9).of(21.0)
    }

    @Test
    fun sameColorIsOne() {
        assertThat(Contrast.ratio(0xFF777777.toInt(), 0xFF777777.toInt())).isWithin(1e-9).of(1.0)
    }

    @Test
    fun knownGreyJustFailsAaOnWhite() {
        // #777777 on white is the classic 4.48:1 near-miss.
        assertThat(Contrast.ratio(0xFF777777.toInt(), WHITE)).isWithin(0.01).of(4.48)
        assertThat(Contrast.ratio(0xFF767676.toInt(), WHITE)).isAtLeast(Contrast.AA_TEXT)
    }

    @Test
    fun relativeLuminanceEndpoints() {
        assertThat(Contrast.relativeLuminance(BLACK)).isEqualTo(0.0)
        assertThat(Contrast.relativeLuminance(WHITE)).isWithin(1e-9).of(1.0)
    }

    @Test
    fun translucentForegroundIsCompositedFirst() {
        val halfBlack = 0x80000000.toInt()
        val blended = Contrast.compositeOver(halfBlack, WHITE)
        assertThat(blended and 0xFFFFFF).isEqualTo(0x7F7F7F)
        assertThat(Contrast.ratio(halfBlack, WHITE)).isWithin(1e-9).of(Contrast.ratio(blended, WHITE))
    }
}

private val BLACK = 0xFF000000.toInt()
private val WHITE = 0xFFFFFFFF.toInt()
