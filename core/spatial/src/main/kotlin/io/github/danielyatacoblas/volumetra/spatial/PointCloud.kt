package io.github.danielyatacoblas.volumetra.spatial

/**
 * Converts depth images into world-space point clouds.
 */
object PointCloud {
    /**
     * Unprojects every [stride]-th valid pixel (pixel centers, x + 0.5) inside [roi] to world space.
     * [intrinsics] must describe the depth image; if its size differs it is rescaled to the depth size.
     */
    fun fromDepth(
        depth: DepthMap,
        intrinsics: Intrinsics,
        cameraToWorld: Pose,
        roi: PixelRect? = null,
        stride: Int = 2,
        minConfidence: Int = 0,
        minDepthM: Double = 0.1,
        maxDepthM: Double = 5.0
    ): List<Vec3> {
        require(stride >= 1) { "stride must be >= 1" }
        val k = if (intrinsics.width == depth.width && intrinsics.height == depth.height) {
            intrinsics
        } else {
            intrinsics.scaledTo(depth.width, depth.height)
        }
        val rect = (roi ?: PixelRect(0, 0, depth.width, depth.height)).clampTo(depth.width, depth.height)
        if (rect.isEmpty) return emptyList()
        val out = ArrayList<Vec3>()
        var y = rect.top
        while (y < rect.bottom) {
            var x = rect.left
            while (x < rect.right) {
                val mm = depth.depthMmAt(x, y)
                if (mm > 0 && depth.confidenceAt(x, y) >= minConfidence) {
                    val d = mm / 1000.0
                    if (d >= minDepthM && d <= maxDepthM) {
                        val pc = CameraModel.unproject(x + 0.5, y + 0.5, d, k)
                        out.add(cameraToWorld.transformPoint(pc))
                    }
                }
                x += stride
            }
            y += stride
        }
        return out
    }
}
