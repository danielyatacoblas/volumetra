package io.github.danielyatacoblas.volumetra.feature.measure

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.fixtures.CameraRigs
import io.github.danielyatacoblas.volumetra.fixtures.Fixtures
import io.github.danielyatacoblas.volumetra.spatial.CameraModel
import io.github.danielyatacoblas.volumetra.spatial.Pose
import io.github.danielyatacoblas.volumetra.spatial.ReferenceCard
import io.github.danielyatacoblas.volumetra.spatial.Vec2
import io.github.danielyatacoblas.volumetra.spatial.Vec3
import org.junit.Test

class ReferenceFlowTest {
    private val k = Fixtures.imageIntrinsics(640, 480)

    private fun project(pose: Pose, p: Vec3): Vec2 = CameraModel.project(pose.inverse().transformPoint(p), k)!!

    /** Card (mm → m) and a face lying on the plane y = 0, seen obliquely. */
    private fun topQuads(lengthM: Double, widthM: Double): Pair<List<Vec2>, List<Vec2>> {
        val pose = CameraRigs.lookAt(Vec3(0.1, 0.55, 0.35), Vec3(0.0, 0.0, 0.0))
        val cw = ReferenceCard.ID1_WIDTH_MM / 1000
        val ch = ReferenceCard.ID1_HEIGHT_MM / 1000
        val card =
            listOf(
                Vec3(-0.15, 0.0, -0.05),
                Vec3(-0.15 + cw, 0.0, -0.05),
                Vec3(-0.15 + cw, 0.0, -0.05 + ch),
                Vec3(
                    -0.15,
                    0.0,
                    -0.05 + ch
                )
            )
        val face = listOf(
            Vec3(-lengthM / 2, 0.0, -widthM / 2),
            Vec3(lengthM / 2, 0.0, -widthM / 2),
            Vec3(lengthM / 2, 0.0, widthM / 2),
            Vec3(-lengthM / 2, 0.0, widthM / 2)
        )
        return card.map { project(pose, it) } to face.map { project(pose, it) }
    }

    @Test
    fun fullFlowGivesBoxDimensions() {
        val flow = ReferenceFlow()
        val (topCard, topFace) = topQuads(0.40, 0.30)
        topCard.forEach { flow.tap(it) }
        assertThat(flow.step).isEqualTo(ReferenceFlow.Step.TOP_FACE)
        topFace.forEach { flow.tap(it) }
        assertThat(flow.step).isEqualTo(ReferenceFlow.Step.SIDE_CARD)
        // Side face 40 × 20 cm measured the same way on its own plane.
        val (sideCard, sideFace) = topQuads(0.40, 0.20)
        sideCard.forEach { flow.tap(it) }
        sideFace.forEach { flow.tap(it) }
        assertThat(flow.step).isEqualTo(ReferenceFlow.Step.DONE)
        val d = flow.result!!
        assertThat(d.lengthM).isWithin(0.003).of(0.40)
        assertThat(d.widthM).isWithin(0.003).of(0.30)
        assertThat(d.heightM).isWithin(0.003).of(0.20)
    }

    @Test
    fun pointsResetBetweenSteps() {
        val flow = ReferenceFlow()
        val (card, _) = topQuads(0.4, 0.3)
        card.take(3).forEach { flow.tap(it) }
        assertThat(flow.currentPoints).hasSize(3)
        flow.tap(card[3])
        assertThat(flow.currentPoints).isEmpty()
    }

    @Test
    fun undoRemovesLastPoint() {
        val flow = ReferenceFlow()
        flow.tap(Vec2(1.0, 1.0))
        flow.tap(Vec2(2.0, 1.0))
        flow.undo()
        assertThat(flow.currentPoints).containsExactly(Vec2(1.0, 1.0))
    }

    @Test
    fun degenerateCardFails() {
        val flow = ReferenceFlow()
        repeat(4) { flow.tap(Vec2(5.0, 5.0)) }
        val (_, face) = topQuads(0.4, 0.3)
        face.forEach { flow.tap(it) }
        assertThat(flow.step).isEqualTo(ReferenceFlow.Step.FAILED)
        assertThat(flow.tap(Vec2(0.0, 0.0))).isEqualTo(ReferenceFlow.Step.FAILED)
        flow.reset()
        assertThat(flow.step).isEqualTo(ReferenceFlow.Step.TOP_CARD)
    }
}
