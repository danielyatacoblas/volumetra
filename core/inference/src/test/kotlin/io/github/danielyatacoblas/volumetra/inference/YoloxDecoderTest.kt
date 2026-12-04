package io.github.danielyatacoblas.volumetra.inference

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.imaging.LetterboxTransform
import kotlin.math.ln
import org.junit.Assert.assertThrows
import org.junit.Test

class YoloxDecoderTest {

    private val numClasses = 2
    private val row = 5 + numClasses
    private val decoder = YoloxDecoder(416, numClasses)
    private val labels = listOf("box", "bag")

    /** Writes one anchor row: x, y, w, h (log-space), obj, cls0, cls1. */
    private fun FloatArray.setAnchor(anchor: Int, vararg values: Float) {
        values.copyInto(this, anchor * row)
    }

    @Test
    fun anchorCountMatchesStrides() {
        assertThat(YoloxDecoder(416, 80).anchorCount).isEqualTo(3549)
        assertThat(YoloxDecoder(320, 80).anchorCount).isEqualTo(2100)
        assertThat(YoloxDecoder(416, 80, intArrayOf(32)).anchorCount).isEqualTo(169)
    }

    @Test
    fun decodesStrongAnchorIdentityTransform() {
        val output = FloatArray(decoder.anchorCount * row)
        // Stride 16 block starts after 52*52 anchors; cell gx=5, gy=3.
        val anchor = 52 * 52 + 3 * 26 + 5
        output.setAnchor(anchor, 0.5f, 0.5f, ln(4.0).toFloat(), ln(2.0).toFloat(), 0.9f, 0.1f, 0.8f)
        val out = decoder.decode(output, 0.3f, LetterboxTransform.of(416, 416, 416), labels)
        assertThat(out).hasSize(1)
        val d = out[0]
        // cx = 88, cy = 56, w = 64, h = 32 (model px).
        assertThat(d.box.left).isWithin(1e-4f).of(56f / 416f)
        assertThat(d.box.top).isWithin(1e-4f).of(40f / 416f)
        assertThat(d.box.right).isWithin(1e-4f).of(120f / 416f)
        assertThat(d.box.bottom).isWithin(1e-4f).of(72f / 416f)
        assertThat(d.score).isWithin(1e-5f).of(0.72f)
        assertThat(d.classId).isEqualTo(1)
        assertThat(d.label).isEqualTo("bag")
    }

    @Test
    fun decodesThroughLetterbox() {
        // 832x624 into 416: scale 0.5, padX 0, padY 52.
        val output = FloatArray(decoder.anchorCount * row)
        val anchor = 52 * 52 + 6 * 26 + 5
        output.setAnchor(anchor, 0.5f, 0.5f, ln(4.0).toFloat(), ln(2.0).toFloat(), 0.9f, 0.9f, 0.1f)
        val out = decoder.decode(output, 0.3f, LetterboxTransform.of(832, 624, 416), labels)
        val box = out.single().box
        // Model px box (56, 88)-(120, 120) -> source px (112, 72)-(240, 136).
        assertThat(box.left).isWithin(1e-4f).of(112f / 832f)
        assertThat(box.top).isWithin(1e-4f).of(72f / 624f)
        assertThat(box.right).isWithin(1e-4f).of(240f / 832f)
        assertThat(box.bottom).isWithin(1e-4f).of(136f / 624f)
        assertThat(out.single().classId).isEqualTo(0)
    }

    @Test
    fun lastAnchorIsBottomRightOfStride32() {
        val output = FloatArray(decoder.anchorCount * row)
        output.setAnchor(decoder.anchorCount - 1, 0.5f, 0.5f, 0f, 0f, 1f, 1f, 0f)
        val box = decoder.decode(output, 0.5f, LetterboxTransform.of(416, 416, 416), labels).single().box
        // cx = cy = 12.5 * 32 = 400, size 32 -> 384..416.
        assertThat(box.left).isWithin(1e-4f).of(384f / 416f)
        assertThat(box.right).isWithin(1e-4f).of(1f)
        assertThat(box.bottom).isWithin(1e-4f).of(1f)
    }

    @Test
    fun thresholdFiltersByObjTimesClass() {
        val output = FloatArray(decoder.anchorCount * row)
        output.setAnchor(10, 0.5f, 0.5f, 0f, 0f, 0.9f, 0.8f, 0f)
        val t = LetterboxTransform.of(416, 416, 416)
        assertThat(decoder.decode(output, 0.7f, t, labels)).hasSize(1)
        assertThat(decoder.decode(output, 0.75f, t, labels)).isEmpty()
    }

    @Test
    fun emptyOutputGivesNoDetections() {
        val output = FloatArray(decoder.anchorCount * row)
        assertThat(decoder.decode(output, 0.1f, LetterboxTransform.of(416, 416, 416), labels)).isEmpty()
    }

    @Test
    fun doesNotApplyNms() {
        val output = FloatArray(decoder.anchorCount * row)
        output.setAnchor(100, 0.5f, 0.5f, 1f, 1f, 0.9f, 0.9f, 0f)
        output.setAnchor(101, 0.4f, 0.5f, 1f, 1f, 0.8f, 0.9f, 0f)
        assertThat(decoder.decode(output, 0.3f, LetterboxTransform.of(416, 416, 416), labels)).hasSize(2)
    }

    @Test
    fun outputTooSmallThrows() {
        assertThrows(IllegalArgumentException::class.java) {
            decoder.decode(FloatArray(10), 0.3f, LetterboxTransform.of(416, 416, 416), labels)
        }
    }
}
