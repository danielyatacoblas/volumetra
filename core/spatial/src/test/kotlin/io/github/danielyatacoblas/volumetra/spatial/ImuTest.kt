package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertThat
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Test

class ImuTest {
    private fun angleDeg(a: Vec3, b: Vec3): Double =
        Math.toDegrees(acos((a.normalized() dot b.normalized()).coerceIn(-1.0, 1.0)))

    private fun deviceTiltedAboutX(deg: Double): Vec3 {
        // Down vector seen by a device tilted from flat (screen up) by [deg] about its X axis.
        val r = Math.toRadians(deg)
        return Vec3(0.0, -sin(r), -cos(r))
    }

    @Test
    fun identityRotationVector() {
        val m = RotationMath.rotationMatrixFromVector(floatArrayOf(0f, 0f, 0f))
        val expected = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        for (i in 0 until 9) assertThat(m[i]).isWithin(1e-12).of(expected[i])
    }

    @Test
    fun rotationMatrixMatchesQuaternionMath() {
        val random = Random(50)
        repeat(20) {
            val q = randomQuaternion(random)
            val rv = floatArrayOf(q.x.toFloat(), q.y.toFloat(), q.z.toFloat(), q.w.toFloat())
            val m = RotationMath.rotationMatrixFromVector(rv)
            val ref = q.toRotationMatrix()
            for (i in 0 until 9) assertThat(m[i]).isWithin(1e-6).of(ref[i])
        }
    }

    @Test
    fun threeComponentVectorDerivesScalarPart() {
        val q = Quaternion.fromAxisAngle(Vec3(1.0, 2.0, 0.5), 0.9)
        val four = RotationMath.rotationMatrixFromVector(
            floatArrayOf(q.x.toFloat(), q.y.toFloat(), q.z.toFloat(), q.w.toFloat())
        )
        val three = RotationMath.rotationMatrixFromVector(floatArrayOf(q.x.toFloat(), q.y.toFloat(), q.z.toFloat()))
        for (i in 0 until 9) assertThat(three[i]).isWithin(1e-6).of(four[i])
    }

    @Test
    fun gravityInDeviceFlatAndUpright() {
        val flat = RotationMath.rotationMatrixFromVector(floatArrayOf(0f, 0f, 0f, 1f))
        assertNear(RotationMath.gravityInDevice(flat), Vec3(0.0, 0.0, -1.0), 1e-9)
        // Portrait, upright: device +Y points to the sky (90 degrees about device X).
        val q = Quaternion.fromAxisAngle(Vec3(1.0, 0.0, 0.0), Math.PI / 2.0)
        val upright = RotationMath.rotationMatrixFromVector(
            floatArrayOf(q.x.toFloat(), q.y.toFloat(), q.z.toFloat(), q.w.toFloat())
        )
        assertNear(RotationMath.gravityInDevice(upright), Vec3(0.0, -1.0, 0.0), 1e-6)
    }

    @Test
    fun complementaryFilterInitializesFromAccelerometer() {
        val filter = ComplementaryFilter()
        val g = filter.update(Vec3(0.0, 9.81, 0.0), Vec3.ZERO, 0.01)
        assertNear(g, Vec3(0.0, -1.0, 0.0), 1e-12)
    }

    @Test
    fun complementaryFilterConvergesDespiteGyroBias() {
        val filter = ComplementaryFilter(alpha = 0.98)
        val random = Random(51)
        var g = Vec3.ZERO
        repeat(3000) {
            val accel = Vec3(0.0, 0.0, 9.81) + randomVec3(random, 0.05)
            g = filter.update(accel, Vec3(0.01, -0.01, 0.002), 0.01)
        }
        assertThat(angleDeg(g, Vec3(0.0, 0.0, -1.0))).isLessThan(1.0)
        assertThat(g.norm()).isWithin(1e-9).of(1.0)
    }

    @Test
    fun complementaryFilterTracksRotationWithGyro() {
        val filter = ComplementaryFilter()
        val omega = Vec3(0.5, 0.0, 0.0)
        val dt = 0.01
        var trueDown = Vec3(0.0, 0.0, -1.0)
        filter.update(trueDown * -9.81, Vec3.ZERO, dt)
        var estimate = trueDown
        repeat(200) {
            trueDown = Quaternion.fromAxisAngle(omega, -omega.norm() * dt).rotate(trueDown)
            estimate = filter.update(trueDown * -9.81, omega, dt)
        }
        // After 2 s at 0.5 rad/s the device has turned ~57 degrees; the estimate follows.
        assertThat(angleDeg(trueDown, Vec3(0.0, 0.0, -1.0))).isWithin(0.5).of(57.3)
        assertThat(angleDeg(estimate, trueDown)).isLessThan(0.5)
    }

    @Test
    fun complementaryFilterResetReinitializes() {
        val filter = ComplementaryFilter()
        filter.update(Vec3(0.0, 0.0, 9.81), Vec3.ZERO, 0.01)
        filter.reset()
        val g = filter.update(Vec3(9.81, 0.0, 0.0), Vec3.ZERO, 0.01)
        assertNear(g, Vec3(-1.0, 0.0, 0.0), 1e-12)
    }

    @Test
    fun tiltFlatAndUpright() {
        assertThat(Tilt.cameraTiltFromVerticalDeg(Vec3(0.0, 0.0, -1.0))).isWithin(1e-9).of(0.0)
        assertThat(Tilt.cameraTiltFromVerticalDeg(Vec3(0.0, -1.0, 0.0))).isWithin(1e-9).of(90.0)
        assertThat(Tilt.isLevelForTopShot(Vec3(0.0, 0.0, -1.0))).isTrue()
        assertThat(Tilt.isLevelForTopShot(Vec3(0.0, -1.0, 0.0))).isFalse()
    }

    @Test
    fun tiltToleranceBoundary() {
        assertThat(Tilt.cameraTiltFromVerticalDeg(deviceTiltedAboutX(8.0))).isWithin(1e-9).of(8.0)
        assertThat(Tilt.isLevelForTopShot(deviceTiltedAboutX(8.0))).isTrue()
        assertThat(Tilt.isLevelForTopShot(deviceTiltedAboutX(12.0))).isFalse()
        assertThat(Tilt.isLevelForTopShot(deviceTiltedAboutX(12.0), toleranceDeg = 15.0)).isTrue()
    }
}
