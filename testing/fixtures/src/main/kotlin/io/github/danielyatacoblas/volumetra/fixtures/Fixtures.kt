package io.github.danielyatacoblas.volumetra.fixtures

import io.github.danielyatacoblas.volumetra.spatial.Intrinsics

/**
 * Canonical camera intrinsics for tests (horizontal FOV ~65 degrees, principal point at center).
 */
object Fixtures {
    private const val FOCAL_PER_WIDTH = 0.78

    /** Depth-image intrinsics (ARCore depth is typically 160x120). */
    fun depthIntrinsics(width: Int = 160, height: Int = 120): Intrinsics = pinhole(width, height)

    /** Color-image intrinsics of the same camera. */
    fun imageIntrinsics(width: Int = 640, height: Int = 480): Intrinsics = pinhole(width, height)

    private fun pinhole(width: Int, height: Int): Intrinsics {
        val f = FOCAL_PER_WIDTH * width
        return Intrinsics(f, f, width / 2.0, height / 2.0, width, height)
    }
}
