package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.fixtures.CameraRigs
import io.github.danielyatacoblas.volumetra.fixtures.Fixtures
import io.github.danielyatacoblas.volumetra.fixtures.SyntheticDepthRenderer
import io.github.danielyatacoblas.volumetra.fixtures.SyntheticScene
import kotlin.math.abs
import org.junit.Test

class PointCloudTest {
    private val k = Fixtures.depthIntrinsics()
    private val topDown = CameraRigs.lookAt(Vec3(0.0, 1.0, 0.0), Vec3.ZERO, up = Vec3(0.0, 0.0, -1.0))
    private val oblique = CameraRigs.lookAt(Vec3(0.4, 0.9, 0.8), Vec3.ZERO)
    private val floor = SyntheticScene()

    @Test
    fun obliqueFloorUnprojectsToFloorHeight() {
        val depth = SyntheticDepthRenderer.render(floor, k, oblique)
        val cloud = PointCloud.fromDepth(depth, k, oblique, stride = 1)
        assertThat(cloud.size).isEqualTo(160 * 120)
        assertThat(cloud.maxOf { abs(it.y) }).isLessThan(0.002)
    }

    @Test
    fun strideSubsamplesPixels() {
        val depth = SyntheticDepthRenderer.render(floor, k, topDown)
        assertThat(PointCloud.fromDepth(depth, k, topDown, stride = 2)).hasSize(80 * 60)
        assertThat(PointCloud.fromDepth(depth, k, topDown, stride = 4)).hasSize(40 * 30)
    }

    @Test
    fun roiRestrictsPointsToRegion() {
        val depth = SyntheticDepthRenderer.render(floor, k, topDown)
        val roi = PixelRect(70, 50, 90, 70)
        val cloud = PointCloud.fromDepth(depth, k, topDown, roi = roi, stride = 1)
        assertThat(cloud).hasSize(20 * 20)
        // Top-down camera 1 m high, ~0.0064 m per pixel: ROI spans at most 9.5 px = 7.6 cm from the center.
        assertThat(cloud.maxOf { abs(it.x) }).isLessThan(0.08)
        assertThat(cloud.maxOf { abs(it.z) }).isLessThan(0.08)
    }

    @Test
    fun invalidAndLowConfidencePixelsAreSkipped() {
        val depthMm = ShortArray(4) { 1000.toShort() }
        depthMm[0] = 0
        val conf = ByteArray(4) { 100.toByte() }
        conf[3] = 10
        val map = DepthMap(2, 2, depthMm, conf)
        val tiny = Intrinsics(2.0, 2.0, 1.0, 1.0, 2, 2)
        assertThat(PointCloud.fromDepth(map, tiny, Pose.IDENTITY, stride = 1)).hasSize(3)
        assertThat(PointCloud.fromDepth(map, tiny, Pose.IDENTITY, stride = 1, minConfidence = 50)).hasSize(2)
    }

    @Test
    fun depthRangeFiltersPoints() {
        val depth = SyntheticDepthRenderer.render(floor, k, topDown)
        assertThat(PointCloud.fromDepth(depth, k, topDown, maxDepthM = 0.5)).isEmpty()
        assertThat(PointCloud.fromDepth(depth, k, topDown, minDepthM = 1.5)).isEmpty()
    }

    @Test
    fun mismatchedIntrinsicsAreRescaledToDepthSize() {
        val depth = SyntheticDepthRenderer.render(floor, k, oblique)
        val cloud = PointCloud.fromDepth(depth, Fixtures.imageIntrinsics(), oblique, stride = 3)
        assertThat(cloud).isNotEmpty()
        assertThat(cloud.maxOf { abs(it.y) }).isLessThan(0.002)
    }
}
