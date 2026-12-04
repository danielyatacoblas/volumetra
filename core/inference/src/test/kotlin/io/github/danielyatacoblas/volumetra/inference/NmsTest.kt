package io.github.danielyatacoblas.volumetra.inference

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NmsTest {

    private fun det(l: Float, t: Float, r: Float, b: Float, score: Float, classId: Int = 0): Detection =
        Detection(BoxF(l, t, r, b), score, classId)

    @Test
    fun boxGeometry() {
        val box = BoxF(0.1f, 0.2f, 0.5f, 0.6f)
        assertThat(box.width).isWithin(1e-6f).of(0.4f)
        assertThat(box.height).isWithin(1e-6f).of(0.4f)
        assertThat(box.area).isWithin(1e-6f).of(0.16f)
        assertThat(box.centerX).isWithin(1e-6f).of(0.3f)
        assertThat(box.centerY).isWithin(1e-6f).of(0.4f)
        assertThat(BoxF(0.5f, 0.5f, 0.4f, 0.6f).area).isEqualTo(0f)
    }

    @Test
    fun iouIdenticalDisjointAndPartial() {
        val a = BoxF(0f, 0f, 0.2f, 0.2f)
        assertThat(a.iou(a)).isWithin(1e-6f).of(1f)
        assertThat(a.iou(BoxF(0.5f, 0.5f, 0.7f, 0.7f))).isEqualTo(0f)
        // Intersection 0.02, union 0.06.
        assertThat(a.iou(BoxF(0.1f, 0f, 0.3f, 0.2f))).isWithin(1e-5f).of(1f / 3f)
    }

    @Test
    fun clampLimitsEdges() {
        val c = BoxF(-0.2f, 0.1f, 1.3f, 2f).clamp()
        assertThat(c).isEqualTo(BoxF(0f, 0.1f, 1f, 1f))
    }

    @Test
    fun overlappingSameClassKeepsHighestScore() {
        val low = det(0.1f, 0.1f, 0.5f, 0.5f, 0.6f)
        val high = det(0.12f, 0.1f, 0.52f, 0.5f, 0.9f)
        val other = det(0.6f, 0.6f, 0.9f, 0.9f, 0.7f)
        val out = Nms.run(listOf(low, high, other))
        assertThat(out).containsExactly(high, other).inOrder()
    }

    @Test
    fun perClassKeepsOverlappingDifferentClasses() {
        val a = det(0.1f, 0.1f, 0.5f, 0.5f, 0.9f, classId = 1)
        val b = det(0.1f, 0.1f, 0.5f, 0.5f, 0.8f, classId = 2)
        assertThat(Nms.run(listOf(a, b), classAgnostic = false)).containsExactly(a, b).inOrder()
        assertThat(Nms.run(listOf(a, b), classAgnostic = true)).containsExactly(a)
    }

    @Test
    fun perClassStillSuppressesSameClass() {
        val a = det(0.1f, 0.1f, 0.5f, 0.5f, 0.9f, classId = 3)
        val b = det(0.1f, 0.1f, 0.5f, 0.5f, 0.8f, classId = 3)
        assertThat(Nms.run(listOf(b, a), classAgnostic = false)).containsExactly(a)
    }

    @Test
    fun respectsMaxDetections() {
        val dets = (0 until 5).map { det(it * 0.2f, 0f, it * 0.2f + 0.1f, 0.1f, 0.1f * (it + 1)) }
        val out = Nms.run(dets, maxDetections = 2)
        assertThat(out).hasSize(2)
        assertThat(out[0]).isEqualTo(dets[4])
        assertThat(out[1]).isEqualTo(dets[3])
        assertThat(Nms.run(dets, maxDetections = 0)).isEmpty()
    }

    @Test
    fun emptyInputGivesEmptyOutput() {
        assertThat(Nms.run(emptyList())).isEmpty()
    }

    @Test
    fun iouThresholdIsStrict() {
        // IoU exactly 1/3: kept with threshold 0.5, suppressed with 0.3.
        val a = det(0f, 0f, 0.2f, 0.2f, 0.9f)
        val b = det(0.1f, 0f, 0.3f, 0.2f, 0.8f)
        assertThat(Nms.run(listOf(a, b), iouThreshold = 0.5f)).hasSize(2)
        assertThat(Nms.run(listOf(a, b), iouThreshold = 0.3f)).containsExactly(a)
    }
}
