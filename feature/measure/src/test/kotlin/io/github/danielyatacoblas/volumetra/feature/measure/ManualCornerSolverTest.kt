package io.github.danielyatacoblas.volumetra.feature.measure

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.fixtures.CameraRigs
import io.github.danielyatacoblas.volumetra.fixtures.Fixtures
import io.github.danielyatacoblas.volumetra.frames.Affine2D
import io.github.danielyatacoblas.volumetra.spatial.CameraModel
import io.github.danielyatacoblas.volumetra.spatial.Plane
import io.github.danielyatacoblas.volumetra.spatial.Pose
import io.github.danielyatacoblas.volumetra.spatial.Vec2
import io.github.danielyatacoblas.volumetra.spatial.Vec3
import org.junit.Test

class ManualCornerSolverTest {
    private val k = Fixtures.imageIntrinsics(640, 480)
    private val pose: Pose = CameraRigs.lookAt(Vec3(0.3, 0.7, 0.8), Vec3(0.0, 0.1, 0.0))
    private val ground = Plane.horizontalAt(0.0)
    private val geometry = FrameGeometry(pose, k, ground, Affine2D.IDENTITY)

    /** World point → normalized view point (identity image→view map). */
    private fun view(p: Vec3): Vec2 {
        val px = CameraModel.project(pose.inverse().transformPoint(p), k)!!
        return Vec2(px.x / k.width, px.y / k.height)
    }

    // Box 40 (x) × 30 (z) × 20 (y) cm, corner at origin.
    private val a = Vec3(-0.2, 0.0, 0.15)
    private val b = Vec3(0.2, 0.0, 0.15)
    private val c = Vec3(0.2, 0.0, -0.15)
    private val top = Vec3(0.2, 0.2, -0.15)

    @Test
    fun groundPointRecoversTappedCorner() {
        val p = ManualCornerSolver.groundPoint(view(b), geometry)!!
        assertThat(p.x).isWithin(1e-6).of(b.x)
        assertThat(p.y).isWithin(1e-6).of(0.0)
        assertThat(p.z).isWithin(1e-6).of(b.z)
    }

    @Test
    fun fourTapsGiveLengthWidthHeight() {
        val d = ManualCornerSolver.solve(listOf(view(a), view(b), view(c), view(top)), geometry)!!
        assertThat(d.lengthM).isWithin(1e-4).of(0.40)
        assertThat(d.widthM).isWithin(1e-4).of(0.30)
        assertThat(d.heightM).isWithin(1e-4).of(0.20)
    }

    @Test
    fun threeTapsGiveFootprintOnly() {
        val d = ManualCornerSolver.solve(listOf(view(a), view(b), view(c)), geometry)!!
        assertThat(d.lengthM).isWithin(1e-4).of(0.40)
        assertThat(d.heightM).isWithin(1e-9).of(0.0)
    }

    @Test
    fun tooFewTapsReturnNull() {
        assertThat(ManualCornerSolver.solve(listOf(view(a), view(b)), geometry)).isNull()
    }

    @Test
    fun tapAboveHorizonMissesGround() {
        // A point high above the camera projects above the horizon: its ray never hits the floor.
        val sky = view(Vec3(0.0, 3.0, -3.0))
        assertThat(ManualCornerSolver.groundPoint(sky, geometry)).isNull()
    }

    @Test
    fun usesImageToViewMapping() {
        // View shows the image scaled by 0.5 around the origin: taps must be mapped back.
        val half = Affine2D(0.5, 0.0, 0.0, 0.0, 0.5, 0.0)
        val g = geometry.copy(imageToView = half)
        val taps = listOf(a, b, c, top).map { view(it) }.map { Vec2(it.x * 0.5, it.y * 0.5) }
        val d = ManualCornerSolver.solve(taps, g)!!
        assertThat(d.lengthM).isWithin(1e-4).of(0.40)
        assertThat(d.heightM).isWithin(1e-4).of(0.20)
    }
}
