package io.github.danielyatacoblas.volumetra.imaging

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class RotationTest {

    // 2 wide x 3 tall:
    // 1 2
    // 3 4
    // 5 6
    private fun sample(): RgbImage = RgbImage(2, 3, intArrayOf(1, 2, 3, 4, 5, 6))

    private fun pixels(img: RgbImage): List<Int> = img.argb.toList().take(img.width * img.height)

    @Test
    fun rotate90Clockwise() {
        val out = Rotation.rotate(sample(), 90)
        assertThat(out.width).isEqualTo(3)
        assertThat(out.height).isEqualTo(2)
        assertThat(pixels(out)).containsExactly(5, 3, 1, 6, 4, 2).inOrder()
    }

    @Test
    fun rotate180() {
        val out = Rotation.rotate(sample(), 180)
        assertThat(out.width).isEqualTo(2)
        assertThat(out.height).isEqualTo(3)
        assertThat(pixels(out)).containsExactly(6, 5, 4, 3, 2, 1).inOrder()
    }

    @Test
    fun rotate270Clockwise() {
        val out = Rotation.rotate(sample(), 270)
        assertThat(out.width).isEqualTo(3)
        assertThat(out.height).isEqualTo(2)
        assertThat(pixels(out)).containsExactly(2, 4, 6, 1, 3, 5).inOrder()
    }

    @Test
    fun rotate0ReturnsCopy() {
        val src = sample()
        val out = Rotation.rotate(src, 0)
        assertThat(out.argb).isNotSameInstanceAs(src.argb)
        assertThat(pixels(out)).containsExactly(1, 2, 3, 4, 5, 6).inOrder()
    }

    @Test
    fun fourQuarterTurnsAreIdentity() {
        val src = RgbImage(5, 3, IntArray(15) { it * 7 + 1 })
        var img = src
        repeat(4) { img = Rotation.rotate(img, 90) }
        assertThat(img.width).isEqualTo(5)
        assertThat(img.height).isEqualTo(3)
        assertThat(pixels(img)).isEqualTo(pixels(src))
    }

    @Test
    fun reusesBufferWhenLargeEnough() {
        val reuse = IntArray(10)
        val out = Rotation.rotate(sample(), 90, reuse)
        assertThat(out.argb).isSameInstanceAs(reuse)
        assertThat(pixels(out)).containsExactly(5, 3, 1, 6, 4, 2).inOrder()
    }

    @Test
    fun allocatesWhenReuseTooSmall() {
        val reuse = IntArray(5)
        val out = Rotation.rotate(sample(), 90, reuse)
        assertThat(out.argb).isNotSameInstanceAs(reuse)
        assertThat(pixels(out)).containsExactly(5, 3, 1, 6, 4, 2).inOrder()
    }

    @Test
    fun invalidDegreesThrow() {
        assertThrows(IllegalArgumentException::class.java) { Rotation.rotate(sample(), 45) }
        assertThrows(IllegalArgumentException::class.java) { Rotation.rotate(sample(), -90) }
        assertThrows(IllegalArgumentException::class.java) { Rotation.rotate(sample(), 360) }
    }
}
