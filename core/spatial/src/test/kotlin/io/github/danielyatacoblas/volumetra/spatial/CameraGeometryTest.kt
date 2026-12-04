package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertThat
import kotlin.math.PI
import kotlin.random.Random
import org.junit.Assert.assertThrows
import org.junit.Test

class CameraGeometryTest {
    private val k = Intrinsics(fx = 500.0, fy = 480.0, cx = 320.0, cy = 240.0, width = 640, height = 480)

    @Test
    fun unprojectPrincipalPointLooksAlongMinusZ() {
        assertNear(CameraModel.unproject(320.0, 240.0, 2.0, k), Vec3(0.0, 0.0, -2.0))
    }

    @Test
    fun unprojectSignsFollowOpenGlConvention() {
        val p = CameraModel.unproject(420.0, 140.0, 1.0, k)
        assertThat(p.x).isWithin(1e-12).of(0.2)
        assertThat(p.y).isWithin(1e-12).of(100.0 / 480.0)
        assertThat(p.z).isWithin(1e-12).of(-1.0)
    }

    @Test
    fun projectUnprojectRoundTrip() {
        val random = Random(10)
        repeat(50) {
            val u = random.nextDouble() * 640.0
            val v = random.nextDouble() * 480.0
            val d = 0.2 + random.nextDouble() * 4.0
            val p = CameraModel.unproject(u, v, d, k)
            val back = CameraModel.project(p, k)
            assertNear(back!!, Vec2(u, v), 1e-9)
        }
    }

    @Test
    fun projectBehindOrOnCameraPlaneIsNull() {
        assertThat(CameraModel.project(Vec3(0.0, 0.0, 1.0), k)).isNull()
        assertThat(CameraModel.project(Vec3(0.1, 0.1, 0.0), k)).isNull()
    }

    @Test
    fun pixelRayUsesPoseRotationAndTranslation() {
        val pose = Pose(Vec3(1.0, 2.0, 3.0), Quaternion.fromAxisAngle(Vec3.UP, PI / 2.0))
        val ray = CameraModel.pixelRay(320.0, 240.0, k, pose)
        assertNear(ray.origin, Vec3(1.0, 2.0, 3.0))
        assertNear(ray.direction, Vec3(-1.0, 0.0, 0.0), 1e-12)
    }

    @Test
    fun pixelRayPassesThroughUnprojectedWorldPoint() {
        val random = Random(11)
        val pose = Pose(Vec3(0.2, 1.4, -0.3), Quaternion.fromAxisAngle(Vec3(1.0, 0.3, 0.0), -0.8))
        repeat(20) {
            val u = random.nextDouble() * 640.0
            val v = random.nextDouble() * 480.0
            val world = pose.transformPoint(CameraModel.unproject(u, v, 1.7, k))
            val ray = CameraModel.pixelRay(u, v, k, pose)
            val t = (world - ray.origin) dot ray.direction
            assertNear(ray.pointAt(t), world, 1e-9)
        }
    }

    @Test
    fun scaledToScalesAllParameters() {
        val s = k.scaledTo(160, 120)
        assertThat(s).isEqualTo(Intrinsics(125.0, 120.0, 80.0, 60.0, 160, 120))
    }

    @Test
    fun rayDirectionIsNormalized() {
        val ray = Ray(Vec3.ZERO, Vec3(0.0, 3.0, 4.0))
        assertNear(ray.direction, Vec3(0.0, 0.6, 0.8), 1e-12)
        assertThat(ray).isEqualTo(ray.copy())
        assertThat(ray.pointAt(5.0).z).isWithin(1e-12).of(4.0)
    }

    @Test
    fun rayWithZeroDirectionThrows() {
        assertThrows(IllegalArgumentException::class.java) { Ray(Vec3.ZERO, Vec3.ZERO) }
    }

    @Test
    fun planeSignedDistanceAndProjection() {
        val plane = Plane.horizontalAt(0.5)
        assertThat(plane.signedDistance(Vec3(3.0, 2.0, -1.0))).isWithin(1e-12).of(1.5)
        assertThat(plane.signedDistance(Vec3(0.0, 0.0, 0.0))).isWithin(1e-12).of(-0.5)
        assertNear(plane.project(Vec3(3.0, 2.0, -1.0)), Vec3(3.0, 0.5, -1.0), 1e-12)
    }

    @Test
    fun fromPointNormalNormalizesNormal() {
        val plane = Plane.fromPointNormal(Vec3(1.0, 1.0, 1.0), Vec3(0.0, 0.0, 10.0))
        assertNear(plane.normal, Vec3(0.0, 0.0, 1.0))
        assertThat(plane.d).isWithin(1e-12).of(-1.0)
        assertThat(plane.signedDistance(Vec3(5.0, -3.0, 1.0))).isWithin(1e-12).of(0.0)
    }

    @Test
    fun intersectHitsPlaneInFront() {
        val plane = Plane.horizontalAt(0.0)
        val hit = plane.intersect(Ray(Vec3(0.0, 2.0, 0.0), Vec3(1.0, -1.0, 0.0)))
        assertNear(hit!!, Vec3(2.0, 0.0, 0.0), 1e-12)
    }

    @Test
    fun intersectParallelRayIsNull() {
        val plane = Plane.horizontalAt(0.0)
        assertThat(plane.intersect(Ray(Vec3(0.0, 1.0, 0.0), Vec3(1.0, 0.0, 0.0)))).isNull()
    }

    @Test
    fun intersectPlaneBehindOriginIsNull() {
        val plane = Plane.horizontalAt(0.0)
        assertThat(plane.intersect(Ray(Vec3(0.0, 1.0, 0.0), Vec3(0.0, 1.0, 0.0)))).isNull()
    }
}
