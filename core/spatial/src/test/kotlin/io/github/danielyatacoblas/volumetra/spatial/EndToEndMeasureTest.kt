package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertWithMessage
import io.github.danielyatacoblas.volumetra.fixtures.CameraRigs
import io.github.danielyatacoblas.volumetra.fixtures.Fixtures
import io.github.danielyatacoblas.volumetra.fixtures.SceneCase
import io.github.danielyatacoblas.volumetra.fixtures.Scenes
import io.github.danielyatacoblas.volumetra.fixtures.SyntheticBox
import io.github.danielyatacoblas.volumetra.fixtures.SyntheticDepthRenderer
import io.github.danielyatacoblas.volumetra.fixtures.SyntheticScene
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random
import org.junit.Test

/**
 * Full pipeline on rendered depth: depth -> point cloud -> ground -> box measurement.
 */
class EndToEndMeasureTest {
    private fun measure(
        case: SceneCase,
        width: Int,
        height: Int,
        stride: Int,
        noise: Double = 0.0,
        dropout: Double = 0.0,
        seed: Vec3? = null
    ): BoxMeasurement {
        val k = Fixtures.depthIntrinsics(width, height)
        val depth = SyntheticDepthRenderer.render(case.scene, k, case.cameraToWorld, noise, dropout, Random(11))
        val cloud = PointCloud.fromDepth(depth, k, case.cameraToWorld, stride = stride)
        val ground = PlaneFitter.fitGround(cloud)
        assertWithMessage("${case.name}: ground").that(ground).isNotNull()
        assertWithMessage("${case.name}: ground height")
            .that(abs(ground!!.plane.signedDistance(Vec3.ZERO)))
            .isLessThan(0.003)
        val m = BoxMeasurer().measure(cloud, ground.plane, seed)
        assertWithMessage("${case.name}: measurement").that(m).isNotNull()
        return m!!
    }

    /** Asserts every axis within max([absTol], [relTol] * expected). */
    private fun assertDims(
        name: String,
        actual: BoxDimensions,
        expected: BoxDimensions,
        absTol: Double,
        relTol: Double
    ) {
        fun check(axis: String, a: Double, e: Double) {
            assertWithMessage("$name $axis: got $actual, expected $expected")
                .that(a)
                .isWithin(max(absTol, relTol * e))
                .of(e)
        }
        check("length", actual.lengthM, expected.lengthM)
        check("width", actual.widthM, expected.widthM)
        check("height", actual.heightM, expected.heightM)
    }

    private fun checkClean(case: SceneCase, width: Int, height: Int, stride: Int) {
        val m = measure(case, width, height, stride)
        assertDims("${case.name}@${width}x$height", m.dimensions, case.expected, 0.01, 0.05)
    }

    @Test
    fun shoeBoxLowRes() = checkClean(Scenes.shoeBox(), 160, 120, 1)

    @Test
    fun shoeBoxHighRes() = checkClean(Scenes.shoeBox(), 320, 240, 2)

    @Test
    fun courierBoxLowRes() = checkClean(Scenes.courierBox(), 160, 120, 1)

    @Test
    fun courierBoxHighRes() = checkClean(Scenes.courierBox(), 320, 240, 2)

    @Test
    fun rotatedBoxLowRes() = checkClean(Scenes.rotatedBox(), 160, 120, 1)

    @Test
    fun rotatedBoxHighRes() = checkClean(Scenes.rotatedBox(), 320, 240, 2)

    @Test
    fun rotatedBoxOtherYaws() {
        for (yaw in listOf(0.0, 15.0, 45.0, 60.0, 80.0)) checkClean(Scenes.rotatedBox(yaw), 160, 120, 1)
    }

    @Test
    fun tallBoxLowRes() = checkClean(Scenes.tallBox(), 160, 120, 1)

    @Test
    fun tallBoxHighRes() = checkClean(Scenes.tallBox(), 320, 240, 2)

    @Test
    fun smallBoxLowRes() = checkClean(Scenes.smallBox(), 160, 120, 1)

    @Test
    fun smallBoxHighRes() = checkClean(Scenes.smallBox(), 320, 240, 2)

    @Test
    fun allScenesDefaultStrideHighRes() {
        for (case in Scenes.all()) checkClean(case, 320, 240, 2)
    }

    @Test
    fun allScenesWithNoiseAndDropout() {
        for (case in Scenes.all()) {
            val m = measure(case, 160, 120, 1, noise = 0.003, dropout = 0.05)
            assertDims("${case.name} noisy", m.dimensions, case.expected, 0.015, 0.05)
        }
    }

    @Test
    fun footprintLiesOnGroundAndTopAtHeight() {
        val case = Scenes.courierBox()
        val m = measure(case, 160, 120, 1)
        for (c in m.footprint) assertWithMessage("footprint y").that(c.y).isWithin(0.003).of(0.0)
        for (c in m.topCorners) assertWithMessage("top y").that(c.y).isWithin(0.01).of(0.20)
        val center = m.footprint.reduce { a, b -> a + b } / 4.0
        assertNear(center, Vec3(0.0, 0.0, 0.0), 0.01)
        assertWithMessage("confidence").that(m.confidence).isGreaterThan(0.5)
    }

    @Test
    fun twoBoxesSeedSelectsRequestedBox() {
        val a = SyntheticBox(Vec3(-0.25, 0.0, 0.0), 0.20, 0.15, 0.10)
        val b = SyntheticBox(Vec3(0.25, 0.0, 0.0), 0.30, 0.20, 0.15, Math.toRadians(20.0))
        val case = SceneCase(
            name = "twoBoxes",
            scene = SyntheticScene(boxes = listOf(a, b)),
            cameraToWorld = CameraRigs.orbit(Vec3(0.0, 0.05, 0.0), 1.0, 50.0, 10.0),
            expected = BoxDimensions(0.30, 0.20, 0.15)
        )
        val onB = measure(case, 160, 120, 1, seed = b.topCenter())
        assertDims("seed on B", onB.dimensions, BoxDimensions(0.30, 0.20, 0.15), 0.01, 0.05)
        val onA = measure(case, 160, 120, 1, seed = a.topCenter())
        assertDims("seed on A", onA.dimensions, BoxDimensions(0.20, 0.15, 0.10), 0.01, 0.05)
        val nearA = measure(case, 160, 120, 1, seed = Vec3(-0.6, 0.0, 0.1))
        assertDims("seed near A", nearA.dimensions, BoxDimensions(0.20, 0.15, 0.10), 0.01, 0.05)
    }
}
