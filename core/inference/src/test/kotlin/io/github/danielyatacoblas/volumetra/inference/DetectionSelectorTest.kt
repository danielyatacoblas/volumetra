package io.github.danielyatacoblas.volumetra.inference

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DetectionSelectorTest {

    private val centered = Detection(BoxF(0.35f, 0.35f, 0.65f, 0.65f), 0.80f, 0)
    private val corner = Detection(BoxF(0f, 0f, 0.3f, 0.3f), 0.85f, 0)

    @Test
    fun prefersCenteredBoxOverCornerWithSimilarScore() {
        assertThat(DetectionSelector.pickTarget(listOf(corner, centered))).isEqualTo(centered)
    }

    @Test
    fun withoutCenterPreferenceHighestScoreWins() {
        assertThat(DetectionSelector.pickTarget(listOf(centered, corner), preferCenter = false)).isEqualTo(corner)
    }

    @Test
    fun ignoresTinyBoxes() {
        // 0.05 x 0.05 = 0.25 % of the frame.
        val tiny = Detection(BoxF(0.475f, 0.475f, 0.525f, 0.525f), 0.99f, 0)
        assertThat(DetectionSelector.pickTarget(listOf(tiny, corner))).isEqualTo(corner)
    }

    @Test
    fun ignoresHugeBoxes() {
        val huge = Detection(BoxF(0f, 0f, 1f, 1f), 0.99f, 0)
        assertThat(DetectionSelector.pickTarget(listOf(huge, corner))).isEqualTo(corner)
    }

    @Test
    fun returnsNullWhenNothingUsable() {
        assertThat(DetectionSelector.pickTarget(emptyList())).isNull()
        val tiny = Detection(BoxF(0.5f, 0.5f, 0.51f, 0.51f), 0.9f, 0)
        val nan = Detection(BoxF(0.3f, 0.3f, 0.6f, 0.6f), Float.NaN, 0)
        assertThat(DetectionSelector.pickTarget(listOf(tiny, nan))).isNull()
    }

    @Test
    fun clampsBoxesBeforeMeasuringArea() {
        // Raw area 1.44 but clamped area 0.25: usable.
        val overflowing = Detection(BoxF(-0.7f, -0.7f, 0.5f, 0.5f), 0.7f, 0)
        assertThat(DetectionSelector.pickTarget(listOf(overflowing))).isEqualTo(overflowing)
    }

    @Test
    fun rankFavorsCenterAndSize() {
        val small = Detection(BoxF(0.45f, 0.45f, 0.55f, 0.55f), 0.8f, 0)
        assertThat(DetectionSelector.rank(centered)).isGreaterThan(DetectionSelector.rank(corner))
        assertThat(DetectionSelector.rank(centered)).isGreaterThan(DetectionSelector.rank(small))
    }
}
