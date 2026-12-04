package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.fixtures.Fixtures
import io.github.danielyatacoblas.volumetra.fixtures.Scenes
import io.github.danielyatacoblas.volumetra.fixtures.SyntheticDepthRenderer
import kotlin.math.abs
import kotlin.math.acos
import kotlin.random.Random
import org.junit.Test

class PlaneFitterTest {
    /** Floor grid on [plane] (around the origin) without the box footprint, plus a box top 25 cm above. */
    private fun floorAndBoxTop(
        floorStep: Double = 0.03,
        topStep: Double = 0.01,
        tilt: Quaternion = Quaternion.IDENTITY,
        noise: Double = 0.0,
        random: Random = Random(0)
    ): List<Vec3> {
        val pts = ArrayList<Vec3>()
        fun jitter(): Double = if (noise > 0.0) (random.nextDouble() * 2.0 - 1.0) * noise * 1.732 else 0.0
        var x = -0.6
        while (x <= 0.6) {
            var z = -0.6
            while (z <= 0.6) {
                if (abs(x) > 0.2 || abs(z) > 0.15) pts.add(tilt.rotate(Vec3(x, jitter(), z)))
                z += floorStep
            }
            x += floorStep
        }
        x = -0.2
        while (x <= 0.2) {
            var z = -0.15
            while (z <= 0.15) {
                pts.add(tilt.rotate(Vec3(x, 0.25 + jitter(), z)))
                z += topStep
            }
            x += topStep
        }
        return pts
    }

    private fun angleDeg(a: Vec3, b: Vec3): Double =
        Math.toDegrees(acos((a.normalized() dot b.normalized()).coerceIn(-1.0, 1.0)))

    @Test
    fun leastSquaresRecoversExactPlane() {
        val n = Vec3(0.2, 1.0, -0.3).normalized()
        val plane = Plane.fromPointNormal(Vec3(0.0, 0.7, 0.0), n)
        val random = Random(20)
        val pts = (0 until 200).map { plane.project(randomVec3(random, 2.0)) }
        val fit = PlaneFitter.fitLeastSquares(pts)!!
        assertThat(abs(fit.normal dot n)).isWithin(1e-9).of(1.0)
        for (p in pts.take(20)) assertThat(fit.signedDistance(p)).isWithin(1e-9).of(0.0)
    }

    @Test
    fun leastSquaresRejectsTooFewOrCollinearPoints() {
        assertThat(PlaneFitter.fitLeastSquares(listOf(Vec3.ZERO, Vec3.UP))).isNull()
        val line = (0 until 10).map { Vec3(it * 0.1, it * 0.2, it * 0.3) }
        assertThat(PlaneFitter.fitLeastSquares(line)).isNull()
    }

    @Test
    fun groundIsFloorNotBoxTop() {
        val fit = PlaneFitter.fitGround(floorAndBoxTop())!!
        assertThat(angleDeg(fit.plane.normal, Vec3.UP)).isLessThan(0.01)
        assertThat(fit.plane.signedDistance(Vec3.ZERO)).isWithin(1e-6).of(0.0)
        assertThat(fit.inlierRatio).isGreaterThan(0.1)
    }

    @Test
    fun groundIsFloorEvenWhenBoxTopHasMoreSupport() {
        // Dense top (~1270 points) and sparse floor (~560 points, still > 10 % of all).
        val pts = floorAndBoxTop(floorStep = 0.05, topStep = 0.01)
        val fit = PlaneFitter.fitGround(pts)!!
        assertThat(fit.plane.signedDistance(Vec3.ZERO)).isWithin(1e-6).of(0.0)
        assertThat(fit.plane.signedDistance(Vec3(0.0, 0.25, 0.0))).isWithin(1e-6).of(0.25)
    }

    @Test
    fun tiltedFloorWithinLimitIsAccepted() {
        val tilt = Quaternion.fromAxisAngle(Vec3(1.0, 0.0, 0.0), Math.toRadians(6.0))
        val fit = PlaneFitter.fitGround(floorAndBoxTop(tilt = tilt))!!
        val expectedNormal = tilt.rotate(Vec3.UP)
        assertThat(angleDeg(fit.plane.normal, expectedNormal)).isLessThan(0.01)
        assertThat(fit.plane.signedDistance(Vec3.ZERO)).isWithin(1e-6).of(0.0)
    }

    @Test
    fun floorTiltedBeyondLimitIsRejected() {
        val tilt = Quaternion.fromAxisAngle(Vec3(0.0, 0.0, 1.0), Math.toRadians(25.0))
        assertThat(PlaneFitter.fitGround(floorAndBoxTop(tilt = tilt))).isNull()
    }

    @Test
    fun noisyFloorIsRecovered() {
        val fit = PlaneFitter.fitGround(floorAndBoxTop(noise = 0.003, random = Random(5)))!!
        assertThat(angleDeg(fit.plane.normal, Vec3.UP)).isLessThan(1.0)
        assertThat(abs(fit.plane.signedDistance(Vec3.ZERO))).isLessThan(0.002)
    }

    @Test
    fun customUpVectorIsHonoured() {
        // Same scene in a frame where gravity points along -Z ("up" = +Z).
        val toZUp = Quaternion.fromAxisAngle(Vec3(1.0, 0.0, 0.0), Math.toRadians(90.0))
        val pts = floorAndBoxTop().map { toZUp.rotate(it) }
        val up = Vec3(0.0, 0.0, 1.0)
        val fit = PlaneFitter.fitGround(pts, up = up)!!
        assertThat(fit.plane.normal dot up).isGreaterThan(0.9999)
        assertThat(fit.plane.signedDistance(Vec3.ZERO)).isWithin(1e-6).of(0.0)
    }

    @Test
    fun tooFewPointsReturnsNull() {
        assertThat(PlaneFitter.fitGround(listOf(Vec3.ZERO, Vec3(1.0, 0.0, 0.0)))).isNull()
        assertThat(PlaneFitter.fitGround(emptyList())).isNull()
    }

    @Test
    fun verticalWallOnlyReturnsNull() {
        val wall = ArrayList<Vec3>()
        for (i in 0 until 30) {
            for (j in 0 until 30) wall.add(Vec3(i * 0.02, j * 0.02, 0.0))
        }
        assertThat(PlaneFitter.fitGround(wall)).isNull()
    }

    @Test
    fun renderedSceneGroundIsFloor() {
        val case = Scenes.courierBox()
        val k = Fixtures.depthIntrinsics()
        val depth = SyntheticDepthRenderer.render(case.scene, k, case.cameraToWorld)
        val cloud = PointCloud.fromDepth(depth, k, case.cameraToWorld)
        val fit = PlaneFitter.fitGround(cloud)!!
        assertThat(abs(fit.plane.signedDistance(Vec3.ZERO))).isLessThan(0.002)
        assertThat(angleDeg(fit.plane.normal, Vec3.UP)).isLessThan(0.5)
        // Sanity: the fitted normal is oriented upwards.
        assertThat(fit.plane.normal.y).isGreaterThan(0.999)
    }
}
