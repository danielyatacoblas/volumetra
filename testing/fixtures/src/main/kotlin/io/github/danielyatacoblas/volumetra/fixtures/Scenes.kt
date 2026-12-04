package io.github.danielyatacoblas.volumetra.fixtures

import io.github.danielyatacoblas.volumetra.spatial.BoxDimensions
import io.github.danielyatacoblas.volumetra.spatial.Pose
import io.github.danielyatacoblas.volumetra.spatial.Vec3

/**
 * A ready-to-render test case: scene, camera pose and the expected dimensions of the main box.
 */
data class SceneCase(
    val name: String,
    val scene: SyntheticScene,
    val cameraToWorld: Pose,
    val expected: BoxDimensions
)

/**
 * Preset scenes: one box on the floor at the origin, camera 0.55-1.0 m away looking down 40-55
 * degrees so that the top, two sides and plenty of floor are visible.
 */
object Scenes {
    /** 33 x 19 x 12 cm shoe box, oblique view from ~0.8 m. */
    fun shoeBox(): SceneCase = single("shoeBox", 0.33, 0.19, 0.12, 0.0, 0.80, 50.0, 35.0)

    /** 40 x 30 x 20 cm courier box. */
    fun courierBox(): SceneCase = single("courierBox", 0.40, 0.30, 0.20, 0.0, 0.95, 45.0, 30.0)

    /** 35 x 25 x 15 cm box rotated by [yawDeg] about the vertical. */
    fun rotatedBox(yawDeg: Double = 30.0): SceneCase =
        single("rotatedBox($yawDeg)", 0.35, 0.25, 0.15, yawDeg, 0.85, 48.0, 20.0)

    /** 25 x 25 x 45 cm tall box. */
    fun tallBox(): SceneCase = single("tallBox", 0.25, 0.25, 0.45, 10.0, 1.00, 42.0, 40.0)

    /** 12 x 9 x 6 cm small box seen from close. */
    fun smallBox(): SceneCase = single("smallBox", 0.12, 0.09, 0.06, 15.0, 0.55, 55.0, 30.0)

    /** Every preset. */
    fun all(): List<SceneCase> = listOf(shoeBox(), courierBox(), rotatedBox(), tallBox(), smallBox())

    private fun single(
        name: String,
        lengthM: Double,
        widthM: Double,
        heightM: Double,
        yawDeg: Double,
        distanceM: Double,
        elevationDeg: Double,
        azimuthDeg: Double
    ): SceneCase {
        val box = SyntheticBox(Vec3.ZERO, lengthM, widthM, heightM, Math.toRadians(yawDeg))
        val target = Vec3(0.0, heightM / 2.0, 0.0)
        return SceneCase(
            name = name,
            scene = SyntheticScene(floorY = 0.0, boxes = listOf(box)),
            cameraToWorld = CameraRigs.orbit(target, distanceM, elevationDeg, azimuthDeg),
            expected = BoxDimensions(lengthM, widthM, heightM)
        )
    }
}
