package io.github.danielyatacoblas.volumetra.spatial

/**
 * Pinhole intrinsics in pixels for an image of [width] x [height].
 */
data class Intrinsics(
    val fx: Double,
    val fy: Double,
    val cx: Double,
    val cy: Double,
    val width: Int,
    val height: Int
) {
    /** Intrinsics for the same camera resampled to [newWidth] x [newHeight]. */
    fun scaledTo(newWidth: Int, newHeight: Int): Intrinsics {
        val sx = newWidth.toDouble() / width
        val sy = newHeight.toDouble() / height
        return Intrinsics(fx * sx, fy * sy, cx * sx, cy * sy, newWidth, newHeight)
    }
}

/**
 * OpenGL/ARCore pinhole model: camera +X right, +Y up, looks along -Z; pixels u right, v down.
 */
object CameraModel {
    /** Camera-frame point for pixel (u, v) with Z-depth [depthM] (distance along -Z). */
    fun unproject(u: Double, v: Double, depthM: Double, k: Intrinsics): Vec3 = Vec3(
        (u - k.cx) / k.fx * depthM,
        -(v - k.cy) / k.fy * depthM,
        -depthM
    )

    /** Pixel of camera-frame point [p]; null when the point is not in front of the camera. */
    fun project(p: Vec3, k: Intrinsics): Vec2? {
        if (p.z >= 0.0) return null
        val d = -p.z
        return Vec2(k.cx + k.fx * p.x / d, k.cy - k.fy * p.y / d)
    }

    /** Camera-frame (unnormalized, z = -1) direction through pixel (u, v). */
    fun pixelDirection(u: Double, v: Double, k: Intrinsics): Vec3 = Vec3((u - k.cx) / k.fx, -(v - k.cy) / k.fy, -1.0)

    /** World-space ray through pixel (u, v) for a camera with pose [cameraToWorld]. */
    fun pixelRay(u: Double, v: Double, k: Intrinsics, cameraToWorld: Pose): Ray =
        Ray(cameraToWorld.translation, cameraToWorld.rotateVector(pixelDirection(u, v, k)))
}
