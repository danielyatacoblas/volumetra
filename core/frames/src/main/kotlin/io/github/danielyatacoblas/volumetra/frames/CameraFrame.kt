package io.github.danielyatacoblas.volumetra.frames

import io.github.danielyatacoblas.volumetra.imaging.YuvPlanes
import io.github.danielyatacoblas.volumetra.spatial.DepthMap
import io.github.danielyatacoblas.volumetra.spatial.Intrinsics
import io.github.danielyatacoblas.volumetra.spatial.Plane
import io.github.danielyatacoblas.volumetra.spatial.Pose
import io.github.danielyatacoblas.volumetra.spatial.Vec3

/** Where frames come from. Decides which measuring path the pipeline can use. */
enum class FrameSourceKind {
    /** ARCore with Depth API: full 3D measurement. */
    ARCORE_DEPTH,

    /** ARCore without Depth: plane hit tests + manual corners. */
    ARCORE_PLANE,

    /** CameraX only: reference card + IMU tilt. */
    CAMERAX,

    /** Synthetic scene (demo mode and tests). */
    SYNTHETIC
}

/**
 * One frame, independent of the source. Everything is copied out of the platform
 * `Image`, so the platform buffer is closed before any processing starts.
 *
 * @property image camera image in sensor orientation, or null when the source skipped the copy.
 * @property rotationDegrees clockwise rotation that makes [image] upright on screen.
 * @property cameraToWorld camera pose in the gravity-aligned world frame (+Y up), when tracked.
 * @property imageIntrinsics intrinsics for [image] size.
 * @property depth z-depth in millimeters aligned with [image] (lower resolution).
 * @property groundPlane lowest tracked horizontal plane, when the source tracks planes.
 * @property gravityDevice unit gravity ("down") in device coordinates, from the IMU.
 * @property imageToView maps normalized image coordinates to normalized view coordinates.
 */
class CameraFrame(
    val timestampNanos: Long,
    val kind: FrameSourceKind,
    val image: YuvPlanes? = null,
    val rotationDegrees: Int = 0,
    val cameraToWorld: Pose? = null,
    val imageIntrinsics: Intrinsics? = null,
    val depth: DepthMap? = null,
    val groundPlane: Plane? = null,
    val gravityDevice: Vec3? = null,
    val imageToView: Affine2D = Affine2D.IDENTITY,
    val tracking: Boolean = cameraToWorld != null
) {
    /** Intrinsics scaled to the depth map resolution (same field of view, lower resolution). */
    val depthIntrinsics: Intrinsics?
        get() {
            val k = imageIntrinsics ?: return null
            val d = depth ?: return null
            return k.scaledTo(d.width, d.height)
        }
}
