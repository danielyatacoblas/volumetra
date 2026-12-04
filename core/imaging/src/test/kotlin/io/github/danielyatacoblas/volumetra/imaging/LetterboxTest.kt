package io.github.danielyatacoblas.volumetra.imaging

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class LetterboxTest {

    private val eps = 1e-9

    private fun solidImage(w: Int, h: Int, argb: Int): RgbImage = RgbImage(w, h, IntArray(w * h) { argb })

    private fun u8(b: Byte): Int = b.toInt() and 0xFF

    @Test
    fun landscapeTransform() {
        val t = LetterboxTransform.of(640, 480, 320)
        assertThat(t.scale).isWithin(eps).of(0.5)
        assertThat(t.padX).isWithin(eps).of(0.0)
        assertThat(t.padY).isWithin(eps).of(40.0)
    }

    @Test
    fun portraitTransform() {
        val t = LetterboxTransform.of(480, 640, 320)
        assertThat(t.scale).isWithin(eps).of(0.5)
        assertThat(t.padX).isWithin(eps).of(40.0)
        assertThat(t.padY).isWithin(eps).of(0.0)
    }

    @Test
    fun modelToSourceMapsContentCorners() {
        val t = LetterboxTransform.of(640, 480, 320)
        val (x0, y0) = t.modelToSource(0.0, 40.0)
        val (x1, y1) = t.modelToSource(320.0, 280.0)
        assertThat(x0).isWithin(eps).of(0.0)
        assertThat(y0).isWithin(eps).of(0.0)
        assertThat(x1).isWithin(eps).of(640.0)
        assertThat(y1).isWithin(eps).of(480.0)
    }

    @Test
    fun normalizedCenterAndCornersLandscape() {
        val t = LetterboxTransform.of(640, 480, 320)
        val center = t.modelNormToSourceNorm(0.5, 0.5)
        assertThat(center.first).isWithin(eps).of(0.5)
        assertThat(center.second).isWithin(eps).of(0.5)
        val topLeft = t.modelNormToSourceNorm(0.0, 0.125)
        assertThat(topLeft.first).isWithin(eps).of(0.0)
        assertThat(topLeft.second).isWithin(eps).of(0.0)
        val bottomRight = t.modelNormToSourceNorm(1.0, 0.875)
        assertThat(bottomRight.first).isWithin(eps).of(1.0)
        assertThat(bottomRight.second).isWithin(eps).of(1.0)
    }

    @Test
    fun normalizedPortraitAndClampInPadding() {
        val t = LetterboxTransform.of(480, 640, 320)
        val p = t.modelNormToSourceNorm(0.25, 0.25)
        // x: 80 model px - 40 pad = 40 / 0.5 = 80 src px / 480.
        assertThat(p.first).isWithin(eps).of(80.0 / 480.0)
        assertThat(p.second).isWithin(eps).of(0.25)
        val inPad = t.modelNormToSourceNorm(0.0, 1.0)
        assertThat(inPad.first).isWithin(eps).of(0.0)
        assertThat(inPad.second).isWithin(eps).of(1.0)
        val rightPad = t.modelNormToSourceNorm(1.0, 0.5)
        assertThat(rightPad.first).isWithin(eps).of(1.0)
    }

    @Test
    fun invalidSizesThrow() {
        assertThrows(IllegalArgumentException::class.java) { LetterboxTransform.of(0, 10, 320) }
        assertThrows(IllegalArgumentException::class.java) { LetterboxTransform.of(10, 10, 0) }
    }

    @Test
    fun uint8PaddingRowsAreZeroAndContentIsWhite() {
        // 4x2 into 4: scale 1, padY 1 -> rows 0 and 3 are padding.
        val pre = ModelInputPreprocessor(4, InputFormat.UINT8)
        val result = pre.process(solidImage(4, 2, 0xFFFFFFFF.toInt()))
        val bytes = result.bytes!!
        assertThat(result.floats).isNull()
        assertThat(bytes.size).isEqualTo(4 * 4 * 3)
        for (i in 0 until 12) assertThat(u8(bytes[i])).isEqualTo(0)
        for (i in 12 until 36) assertThat(u8(bytes[i])).isEqualTo(255)
        for (i in 36 until 48) assertThat(u8(bytes[i])).isEqualTo(0)
    }

    @Test
    fun portraitPaddingColumnsAreZero() {
        // 2x4 into 4: padX 1 -> columns 0 and 3 are padding.
        val pre = ModelInputPreprocessor(4, InputFormat.UINT8)
        val bytes = pre.process(solidImage(2, 4, 0xFF102030.toInt())).bytes!!
        for (row in 0 until 4) {
            val base = row * 12
            assertThat(u8(bytes[base])).isEqualTo(0)
            assertThat(u8(bytes[base + 3])).isEqualTo(0x10)
            assertThat(u8(bytes[base + 4])).isEqualTo(0x20)
            assertThat(u8(bytes[base + 5])).isEqualTo(0x30)
            assertThat(u8(bytes[base + 9])).isEqualTo(0)
        }
    }

    @Test
    fun float01Format() {
        val pre = ModelInputPreprocessor(4, InputFormat.FLOAT32_0_1)
        val result = pre.process(solidImage(4, 2, 0xFFFFFFFF.toInt()))
        val floats = result.floats!!
        assertThat(result.bytes).isNull()
        assertThat(floats[0]).isEqualTo(0f)
        assertThat(floats[12]).isWithin(1e-6f).of(1f)
        assertThat(floats[47]).isEqualTo(0f)
    }

    @Test
    fun floatMinus1To1Format() {
        val pre = ModelInputPreprocessor(4, InputFormat.FLOAT32_MINUS1_1)
        // Left half white, right half black (2 wide source columns per side after scale 1).
        val src = RgbImage(4, 4, IntArray(16) { if (it % 4 < 2) 0xFFFFFFFF.toInt() else 0xFF000000.toInt() })
        val floats = pre.process(src).floats!!
        assertThat(floats[0]).isWithin(1e-6f).of(1f)
        assertThat(floats[3 * 3]).isWithin(1e-6f).of(-1f)
    }

    @Test
    fun bilinearOnHorizontalGradient() {
        // 2x2 source, red 0 | 200, upscaled x2 into 4: expected 0, 50, 150, 200 per row.
        val black = 0xFF000000.toInt()
        val red200 = 0xFFC80000.toInt()
        val src = RgbImage(2, 2, intArrayOf(black, red200, black, red200))
        val pre = ModelInputPreprocessor(4, InputFormat.UINT8)
        val bytes = pre.process(src).bytes!!
        for (row in 0 until 4) {
            val reds = (0 until 4).map { u8(bytes[(row * 4 + it) * 3]) }
            assertThat(reds).containsExactly(0, 50, 150, 200).inOrder()
            val greens = (0 until 4).map { u8(bytes[(row * 4 + it) * 3 + 1]) }
            assertThat(greens).containsExactly(0, 0, 0, 0)
        }
    }

    @Test
    fun outputArrayIsReusedAcrossCalls() {
        val pre = ModelInputPreprocessor(8, InputFormat.UINT8)
        val first = pre.process(solidImage(8, 8, 0xFFFFFFFF.toInt()))
        val second = pre.process(solidImage(16, 8, 0xFF000000.toInt()))
        assertThat(second.bytes).isSameInstanceAs(first.bytes)
        // Second call fully overwrote content and padding.
        assertThat(second.bytes!!.all { it.toInt() == 0 }).isTrue()
    }

    @Test
    fun floatOutputArrayIsReusedAcrossCalls() {
        val pre = ModelInputPreprocessor(4, InputFormat.FLOAT32_0_1)
        val first = pre.process(solidImage(4, 4, 0xFFFFFFFF.toInt()))
        val second = pre.process(solidImage(4, 2, 0xFFFFFFFF.toInt()))
        assertThat(second.floats).isSameInstanceAs(first.floats)
        assertThat(second.floats!![0]).isEqualTo(0f)
    }

    @Test
    fun resultCarriesTransformAndSize() {
        val pre = ModelInputPreprocessor(320, InputFormat.UINT8)
        val result = pre.process(solidImage(64, 48, 0xFF808080.toInt()))
        assertThat(result.inputSize).isEqualTo(320)
        assertThat(result.transform).isEqualTo(LetterboxTransform.of(64, 48, 320))
        // Center pixel is content: mid gray.
        val center = (160 * 320 + 160) * 3
        assertThat(u8(result.bytes!![center])).isEqualTo(0x80)
    }

    @Test
    fun downscaleKeepsSolidColor() {
        val pre = ModelInputPreprocessor(10, InputFormat.UINT8)
        val bytes = pre.process(solidImage(100, 50, 0xFF0A141E.toInt())).bytes!!
        // padY = (10 - 5) / 2 = 2.5 -> row 5 is content.
        val base = (5 * 10 + 5) * 3
        assertThat(u8(bytes[base])).isEqualTo(0x0A)
        assertThat(u8(bytes[base + 1])).isEqualTo(0x14)
        assertThat(u8(bytes[base + 2])).isEqualTo(0x1E)
        assertThat(u8(bytes[0])).isEqualTo(0)
    }
}
