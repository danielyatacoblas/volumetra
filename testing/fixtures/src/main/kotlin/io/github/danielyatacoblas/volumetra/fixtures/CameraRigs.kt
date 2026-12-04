package io.github.danielyatacoblas.volumetra.fixtures

import io.github.danielyatacoblas.volumetra.spatial.Pose
import io.github.danielyatacoblas.volumetra.spatial.Quaternion
import io.github.danielyatacoblas.volumetra.spatial.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Camera pose helpers (camera-to-world, OpenGL camera convention).
 */
object CameraRigs {
    /** Pose at [eye] whose -Z axis points at [target] and whose +Y is as close as possible to [up]. */
    fun lookAt(eye: Vec3, target: Vec3, up: Vec3 = Vec3.UP): Pose {
        val forward = (target - eye).normalized()
        require(forward != Vec3.ZERO) { "eye and target must differ" }
        var right = (forward cross up).normalized()
        if (right == Vec3.ZERO) {
            val alt = if (abs(forward.z) < 0.9) Vec3(0.0, 0.0, -1.0) else Vec3(1.0, 0.0, 0.0)
            right = (forward cross alt).normalized()
        }
        val back = -forward
        val camUp = back cross right
        // Columns are the camera axes in world coordinates (row-major storage).
        val m = DoubleArray(9)
        val columns = listOf(right, camUp, back)
        for (c in 0 until 3) {
            m[c] = columns[c].x
            m[3 + c] = columns[c].y
            m[6 + c] = columns[c].z
        }
        return Pose(eye, Quaternion.fromRotationMatrix(m))
    }

    /**
     * Camera on a sphere around [target]: [elevationDeg] above the horizon (so it looks down by that
     * angle) and [azimuthDeg] measured from +Z towards +X.
     */
    fun orbit(target: Vec3, distanceM: Double, elevationDeg: Double, azimuthDeg: Double): Pose {
        val el = Math.toRadians(elevationDeg)
        val az = Math.toRadians(azimuthDeg)
        val offset = Vec3(cos(el) * sin(az), sin(el), cos(el) * cos(az)) * distanceM
        return lookAt(target + offset, target)
    }
}
