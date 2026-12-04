package io.github.danielyatacoblas.volumetra.inference

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.imaging.LetterboxTransform
import org.junit.Test

class SsdOutputDecoderTest {

    // 640x480 into 320: scale 0.5, padY 40 px (0.125 normalized).
    private val transform = LetterboxTransform.of(640, 480, 320)
    private val labels = CocoLabels.COCO_90

    private val boxes = floatArrayOf(
        0.125f,
        0f,
        0.875f,
        1f,
        0.25f,
        0.25f,
        0.75f,
        0.75f
    )
    private val classes = floatArrayOf(0f, 46f)
    private val scores = floatArrayOf(0.9f, 0.6f)

    @Test
    fun mapsLetterboxedBoxesToSource() {
        val out = SsdOutputDecoder.decode(boxes, classes, scores, 2, 0.4f, transform, labels)
        assertThat(out).hasSize(2)
        val full = out[0].box
        assertThat(full.left).isWithin(1e-5f).of(0f)
        assertThat(full.top).isWithin(1e-5f).of(0f)
        assertThat(full.right).isWithin(1e-5f).of(1f)
        assertThat(full.bottom).isWithin(1e-5f).of(1f)
        val inner = out[1].box
        assertThat(inner.left).isWithin(1e-5f).of(0.25f)
        assertThat(inner.top).isWithin(1e-5f).of(80f / 480f)
        assertThat(inner.right).isWithin(1e-5f).of(0.75f)
        assertThat(inner.bottom).isWithin(1e-5f).of(400f / 480f)
    }

    @Test
    fun assignsClassIdsAndLabels() {
        val out = SsdOutputDecoder.decode(boxes, classes, scores, 2, 0.4f, transform, labels)
        assertThat(out[0].classId).isEqualTo(0)
        assertThat(out[0].label).isEqualTo("person")
        assertThat(out[1].classId).isEqualTo(46)
        assertThat(out[1].label).isEqualTo("cup")
        assertThat(out[1].score).isEqualTo(0.6f)
    }

    @Test
    fun filtersBelowThreshold() {
        val out = SsdOutputDecoder.decode(boxes, classes, scores, 2, 0.7f, transform, labels)
        assertThat(out).hasSize(1)
        assertThat(out[0].score).isEqualTo(0.9f)
    }

    @Test
    fun countLargerThanArraysIsClamped() {
        val out = SsdOutputDecoder.decode(boxes, classes, scores, 25, 0.4f, transform, labels)
        assertThat(out).hasSize(2)
        val shortScores = SsdOutputDecoder.decode(boxes, classes, floatArrayOf(0.9f), 25, 0.4f, transform, labels)
        assertThat(shortScores).hasSize(1)
    }

    @Test
    fun zeroOrNegativeCountGivesEmpty() {
        assertThat(SsdOutputDecoder.decode(boxes, classes, scores, 0, 0.4f, transform, labels)).isEmpty()
        assertThat(SsdOutputDecoder.decode(boxes, classes, scores, -3, 0.4f, transform, labels)).isEmpty()
    }

    @Test
    fun skipsInvalidNanAndPaddingOnlyBoxes() {
        val bad = floatArrayOf(
            0.2f, 0.6f, 0.5f, 0.4f, // xmax < xmin
            0f, 0.2f, 0.1f, 0.6f, // fully inside top padding (y < 0.125)
            0.3f, 0.3f, 0.6f, 0.6f, // NaN score
            0.3f, 0.3f, 0.6f, 0.6f // valid
        )
        val out = SsdOutputDecoder.decode(
            boxes = bad,
            classes = floatArrayOf(1f, 1f, 1f, 2f),
            scores = floatArrayOf(0.9f, 0.9f, Float.NaN, 0.8f),
            count = 4,
            scoreThreshold = 0.5f,
            transform = transform,
            labels = labels
        )
        assertThat(out).hasSize(1)
        assertThat(out[0].classId).isEqualTo(2)
    }

    @Test
    fun unknownClassHasNullLabel() {
        val out = SsdOutputDecoder.decode(
            boxes = floatArrayOf(0.3f, 0.3f, 0.6f, 0.6f),
            classes = floatArrayOf(500f),
            scores = floatArrayOf(0.9f),
            count = 1,
            scoreThreshold = 0.5f,
            transform = transform,
            labels = labels
        )
        assertThat(out.single().label).isNull()
    }
}
