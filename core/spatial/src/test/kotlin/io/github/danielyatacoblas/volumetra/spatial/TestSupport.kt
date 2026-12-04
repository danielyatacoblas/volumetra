package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertWithMessage
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal fun assertNear(actual: Vec3, expected: Vec3, tol: Double = 1e-9) {
    assertWithMessage("distance between $actual and $expected")
        .that(actual.distanceTo(expected))
        .isAtMost(tol)
}

internal fun assertNear(actual: Vec2, expected: Vec2, tol: Double = 1e-9) {
    assertWithMessage("distance between $actual and $expected")
        .that(actual.distanceTo(expected))
        .isAtMost(tol)
}

internal fun randomVec3(random: Random, scale: Double = 1.0): Vec3 = Vec3(
    (random.nextDouble() * 2.0 - 1.0) * scale,
    (random.nextDouble() * 2.0 - 1.0) * scale,
    (random.nextDouble() * 2.0 - 1.0) * scale
)

internal fun randomQuaternion(random: Random): Quaternion {
    val axis = randomVec3(random)
    val safeAxis = if (axis.norm() < 1e-3) Vec3.UP else axis
    return Quaternion.fromAxisAngle(safeAxis, random.nextDouble() * 6.0 - 3.0)
}

/** Uniform grid filling a rectangle of [length] x [width] centered at [center], rotated by [angleRad]. */
internal fun rectGrid(
    center: Vec2,
    length: Double,
    width: Double,
    angleRad: Double,
    nLength: Int = 80,
    nWidth: Int = 40
): List<Vec2> {
    val e1 = Vec2(cos(angleRad), sin(angleRad))
    val e2 = Vec2(-sin(angleRad), cos(angleRad))
    val out = ArrayList<Vec2>()
    for (i in 0 until nLength) {
        for (j in 0 until nWidth) {
            val a = -length / 2.0 + length * i / (nLength - 1)
            val b = -width / 2.0 + width * j / (nWidth - 1)
            out.add(center + e1 * a + e2 * b)
        }
    }
    return out
}

/** Smallest angle between two undirected axes, in degrees (0..90). */
internal fun axisAngleDiffDeg(a: Double, b: Double): Double {
    var d = Math.toDegrees(a - b) % 180.0
    if (d < 0.0) d += 180.0
    return if (d > 90.0) 180.0 - d else d
}
