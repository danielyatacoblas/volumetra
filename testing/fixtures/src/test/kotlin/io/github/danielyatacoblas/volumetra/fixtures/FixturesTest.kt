package io.github.danielyatacoblas.volumetra.fixtures

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.spatial.CameraModel
import io.github.danielyatacoblas.volumetra.spatial.Ray
import io.github.danielyatacoblas.volumetra.spatial.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Test

class FixturesTest {
    private val k = Fixtures.depthIntrinsics()

    @Test
    fun intrinsicsPresets() {
        assertThat(k.width).isEqualTo(160)
        assertThat(k.height).isEqualTo(120)
        assertThat(k.cx).isEqualTo(80.0)
        assertThat(k.fx).isWithin(1e-9).of(124.8)
        assertThat(Fixtures.imageIntrinsics().scaledTo(160, 120).fx).isWithin(1e-9).of(k.fx)
    }

    @Test
    fun lookAtPointsCameraAtTarget() {
        val eye = Vec3(0.5, 0.8, 0.6)
        val target = Vec3(0.0, 0.1, 0.0)
        val pose = CameraRigs.lookAt(eye, target)
        val forward = pose.rotateVector(Vec3(0.0, 0.0, -1.0))
        val expected = (target - eye).normalized()
        assertThat(forward.distanceTo(expected)).isLessThan(1e-9)
        assertThat(pose.rotateVector(Vec3(0.0, 1.0, 0.0)).y).isGreaterThan(0.0)
        assertThat(pose.rotateVector(Vec3(1.0, 0.0, 0.0)).y).isWithin(1e-9).of(0.0)
    }

    @Test
    fun lookAtStraightDownIsHandled() {
        val pose = CameraRigs.lookAt(Vec3(0.0, 1.0, 0.0), Vec3.ZERO)
        val forward = pose.rotateVector(Vec3(0.0, 0.0, -1.0))
        assertThat(forward.distanceTo(Vec3(0.0, -1.0, 0.0))).isLessThan(1e-9)
    }

    @Test
    fun floorSeenStraightDownHasConstantDepth() {
        val pose = CameraRigs.lookAt(Vec3(0.0, 1.0, 0.0), Vec3.ZERO, up = Vec3(0.0, 0.0, -1.0))
        val depth = SyntheticDepthRenderer.render(SyntheticScene(), k, pose)
        for (y in 0 until k.height) {
            for (x in 0 until k.width) assertThat(depth.depthMmAt(x, y)).isEqualTo(1000)
        }
        assertThat(depth.confidenceAt(10, 10)).isEqualTo(255)
    }

    @Test
    fun obliqueFloorDepthMatchesAnalyticZ() {
        val eye = Vec3(0.3, 0.9, 0.7)
        val pose = CameraRigs.lookAt(eye, Vec3.ZERO)
        val depth = SyntheticDepthRenderer.render(SyntheticScene(), k, pose)
        for ((x, y) in listOf(0 to 0, 80 to 60, 159 to 119, 20 to 100, 150 to 5)) {
            val dirCam = CameraModel.pixelDirection(x + 0.5, y + 0.5, k)
            val dirWorld = pose.rotateVector(dirCam)
            // Floor hit: eye + s * dirWorld with y = 0; dirCam has z = -1 so s is the Z-depth.
            val zDepth = -eye.y / dirWorld.y
            assertThat(depth.depthMmAt(x, y).toDouble()).isWithin(0.51).of(zDepth * 1000.0)
        }
    }

    @Test
    fun raycastHitsBoxTopBeforeFloor() {
        val box = SyntheticBox(Vec3.ZERO, 0.4, 0.3, 0.2)
        val scene = SyntheticScene(boxes = listOf(box))
        val down = Ray(Vec3(0.05, 1.0, 0.05), Vec3(0.0, -1.0, 0.0))
        assertThat(scene.raycast(down)!!).isWithin(1e-12).of(0.8)
        val beside = Ray(Vec3(0.5, 1.0, 0.0), Vec3(0.0, -1.0, 0.0))
        assertThat(scene.raycast(beside)!!).isWithin(1e-12).of(1.0)
        val up = Ray(Vec3(0.5, 1.0, 0.0), Vec3(0.0, 1.0, 0.0))
        assertThat(scene.raycast(up)).isNull()
    }

    @Test
    fun raycastHitsSideFaceAndRespectsYaw() {
        val box = SyntheticBox(Vec3.ZERO, 0.4, 0.2, 0.2, yawRad = PI / 2.0)
        // After 90 degrees of yaw the 0.4 m length lies along world Z.
        val alongX = Ray(Vec3(-1.0, 0.1, 0.0), Vec3(1.0, 0.0, 0.0))
        assertThat(box.raycast(alongX)!!).isWithin(1e-9).of(0.9)
        val alongZ = Ray(Vec3(0.0, 0.1, -1.0), Vec3(0.0, 0.0, 1.0))
        assertThat(box.raycast(alongZ)!!).isWithin(1e-9).of(0.8)
        assertThat(box.corners().maxOf { abs(it.z) }).isWithin(1e-9).of(0.2)
    }

    @Test
    fun dropoutAndNoiseAffectDepth() {
        val pose = CameraRigs.lookAt(Vec3(0.0, 1.0, 0.0), Vec3.ZERO, up = Vec3(0.0, 0.0, -1.0))
        val depth = SyntheticDepthRenderer.render(
            SyntheticScene(),
            k,
            pose,
            noiseStdM = 0.003,
            dropoutRate = 0.2,
            random = Random(3)
        )
        var dropped = 0
        var sumSq = 0.0
        var valid = 0
        for (y in 0 until k.height) {
            for (x in 0 until k.width) {
                val mm = depth.depthMmAt(x, y)
                if (mm == 0) {
                    dropped++
                    assertThat(depth.confidenceAt(x, y)).isEqualTo(0)
                } else {
                    valid++
                    sumSq += (mm - 1000.0) * (mm - 1000.0)
                }
            }
        }
        val rate = dropped.toDouble() / (k.width * k.height)
        assertThat(rate).isWithin(0.02).of(0.2)
        val stdMm = sqrt(sumSq / valid)
        assertThat(stdMm).isWithin(0.5).of(3.0)
    }

    @Test
    fun scenePresetsAreConsistent() {
        val cases = Scenes.all()
        assertThat(cases).hasSize(5)
        for (case in cases) {
            val box = case.scene.boxes.single()
            assertThat(case.expected.lengthM).isEqualTo(maxOf(box.lengthM, box.widthM))
            assertThat(case.expected.heightM).isEqualTo(box.heightM)
            val eye = case.cameraToWorld.translation
            val distance = eye.distanceTo(Vec3(0.0, box.heightM / 2.0, 0.0))
            assertThat(distance).isAtLeast(0.5)
            assertThat(distance).isAtMost(1.05)
            assertThat(eye.y).isGreaterThan(box.heightM)
            // Every box corner projects inside the image.
            val img = Fixtures.depthIntrinsics()
            for (corner in box.corners()) {
                val px = CameraModel.project(case.cameraToWorld.inverse().transformPoint(corner), img)
                assertThat(px).isNotNull()
                assertThat(px!!.x).isAtLeast(0.0)
                assertThat(px.x).isAtMost(160.0)
                assertThat(px.y).isAtLeast(0.0)
                assertThat(px.y).isAtMost(120.0)
            }
        }
    }
}
