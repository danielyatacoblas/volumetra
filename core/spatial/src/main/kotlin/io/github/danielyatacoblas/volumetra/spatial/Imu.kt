package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.acos
import kotlin.math.sqrt

/**
 * Rotation-vector helpers matching Android's SensorManager math (device frame: X right,
 * Y up along the screen, Z out of the screen; world frame: X east, Y north, Z up).
 */
object RotationMath {
    /**
     * Row-major 3x3 device-to-world rotation from a rotation vector (x, y, z[, w]); the same math as
     * SensorManager.getRotationMatrixFromVector. When w is missing it is derived from x, y, z.
     */
    fun rotationMatrixFromVector(rv: FloatArray): DoubleArray {
        require(rv.size >= 3) { "Rotation vector needs at least 3 values" }
        val q1 = rv[0].toDouble()
        val q2 = rv[1].toDouble()
        val q3 = rv[2].toDouble()
        val q0 = if (rv.size >= 4) {
            rv[3].toDouble()
        } else {
            val w2 = 1.0 - q1 * q1 - q2 * q2 - q3 * q3
            if (w2 > 0.0) sqrt(w2) else 0.0
        }
        val sqQ1 = 2.0 * q1 * q1
        val sqQ2 = 2.0 * q2 * q2
        val sqQ3 = 2.0 * q3 * q3
        val q1q2 = 2.0 * q1 * q2
        val q3q0 = 2.0 * q3 * q0
        val q1q3 = 2.0 * q1 * q3
        val q2q0 = 2.0 * q2 * q0
        val q2q3 = 2.0 * q2 * q3
        val q1q0 = 2.0 * q1 * q0
        return doubleArrayOf(
            1.0 - sqQ2 - sqQ3,
            q1q2 - q3q0,
            q1q3 + q2q0,
            q1q2 + q3q0,
            1.0 - sqQ1 - sqQ3,
            q2q3 - q1q0,
            q1q3 - q2q0,
            q2q3 + q1q0,
            1.0 - sqQ1 - sqQ2
        )
    }

    /** Unit gravity ("down", world -Z) expressed in the device frame: R^T * (0, 0, -1). */
    fun gravityInDevice(r: DoubleArray): Vec3 {
        require(r.size >= 9) { "Rotation matrix needs 9 values" }
        return Vec3(-r[6], -r[7], -r[8]).normalized()
    }
}

/**
 * Gyro + accelerometer complementary filter estimating the unit "down" direction in the device
 * frame. Gyro integration is trusted with weight [alpha]; the accelerometer corrects drift.
 */
class ComplementaryFilter(private val alpha: Double = 0.98) {
    private var down: Vec3 = Vec3(0.0, 0.0, -1.0)
    private var initialized = false

    /**
     * [accel] is the raw accelerometer reading in m/s2 (Android convention: +g pointing up at rest),
     * [gyroRadS] the angular rate in the device frame and [dtS] the step. Returns the unit down vector.
     */
    fun update(accel: Vec3, gyroRadS: Vec3, dtS: Double): Vec3 {
        val measured = (-accel).normalized()
        if (!initialized) {
            if (measured != Vec3.ZERO) {
                down = measured
                initialized = true
            }
            return down
        }
        val angle = gyroRadS.norm() * dtS
        // A world-fixed vector seen from a frame rotating with w turns by -w * dt.
        val predicted = if (angle > 0.0) Quaternion.fromAxisAngle(gyroRadS, -angle).rotate(down) else down
        val blended = if (measured == Vec3.ZERO) predicted else predicted * alpha + measured * (1.0 - alpha)
        val next = blended.normalized()
        if (next != Vec3.ZERO) down = next
        return down
    }

    /** Forgets the state; the next update re-initializes from the accelerometer. */
    fun reset() {
        down = Vec3(0.0, 0.0, -1.0)
        initialized = false
    }
}

/**
 * Tilt checks for the back camera, which looks along device -Z.
 */
object Tilt {
    /** Angle in degrees between the back-camera axis and straight down (0 = pointing at the floor). */
    fun cameraTiltFromVerticalDeg(gravityDevice: Vec3): Double {
        val g = gravityDevice.normalized()
        if (g == Vec3.ZERO) return 90.0
        val cosAngle = (-g.z).coerceIn(-1.0, 1.0)
        return Math.toDegrees(acos(cosAngle))
    }

    /** True when the camera points down within [toleranceDeg], as needed for a top shot. */
    fun isLevelForTopShot(gravityDevice: Vec3, toleranceDeg: Double = 10.0): Boolean =
        cameraTiltFromVerticalDeg(gravityDevice) <= toleranceDeg
}
