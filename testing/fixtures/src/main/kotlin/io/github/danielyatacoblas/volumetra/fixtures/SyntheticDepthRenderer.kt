package io.github.danielyatacoblas.volumetra.fixtures

import io.github.danielyatacoblas.volumetra.spatial.CameraModel
import io.github.danielyatacoblas.volumetra.spatial.DepthMap
import io.github.danielyatacoblas.volumetra.spatial.Intrinsics
import io.github.danielyatacoblas.volumetra.spatial.Pose
import io.github.danielyatacoblas.volumetra.spatial.Ray
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Ray-casts a [SyntheticScene] into an ARCore-like depth image (Z-depth in mm, 0 = no data).
 */
object SyntheticDepthRenderer {
    private const val FULL_CONFIDENCE: Byte = -1 // 255 unsigned

    /**
     * Renders one depth image of size [intrinsics] width x height. Each pixel center (x + 0.5, y + 0.5)
     * is cast; the hit distance is converted to Z-depth, optionally perturbed by Gaussian
     * [noiseStdM], and dropped (depth 0, confidence 0) with probability [dropoutRate].
     */
    fun render(
        scene: SyntheticScene,
        intrinsics: Intrinsics,
        cameraToWorld: Pose,
        noiseStdM: Double = 0.0,
        dropoutRate: Double = 0.0,
        random: Random = Random(7)
    ): DepthMap {
        val w = intrinsics.width
        val h = intrinsics.height
        val depth = ShortArray(w * h)
        val confidence = ByteArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dirCam = CameraModel.pixelDirection(x + 0.5, y + 0.5, intrinsics)
                val ray = Ray(cameraToWorld.translation, cameraToWorld.rotateVector(dirCam))
                val dist = scene.raycast(ray) ?: continue
                var z = dist / dirCam.norm()
                if (noiseStdM > 0.0) z += noiseStdM * gaussian(random)
                if (dropoutRate > 0.0 && random.nextDouble() < dropoutRate) continue
                val mm = (z * 1000.0).roundToInt().coerceIn(0, 65535)
                if (mm == 0) continue
                val idx = y * w + x
                depth[idx] = mm.toShort()
                confidence[idx] = FULL_CONFIDENCE
            }
        }
        return DepthMap(w, h, depth, confidence)
    }

    private fun gaussian(random: Random): Double {
        val u1 = 1.0 - random.nextDouble()
        val u2 = random.nextDouble()
        return sqrt(-2.0 * ln(u1)) * cos(2.0 * PI * u2)
    }
}
