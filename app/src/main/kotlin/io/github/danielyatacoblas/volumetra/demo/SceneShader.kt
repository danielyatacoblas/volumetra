package io.github.danielyatacoblas.volumetra.demo

import io.github.danielyatacoblas.volumetra.fixtures.SyntheticBox
import io.github.danielyatacoblas.volumetra.fixtures.SyntheticScene
import io.github.danielyatacoblas.volumetra.spatial.CameraModel
import io.github.danielyatacoblas.volumetra.spatial.Intrinsics
import io.github.danielyatacoblas.volumetra.spatial.Pose
import io.github.danielyatacoblas.volumetra.spatial.Quaternion
import io.github.danielyatacoblas.volumetra.spatial.Ray
import io.github.danielyatacoblas.volumetra.spatial.Vec3
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Ray-traced still of a parcel on a warehouse floor, good enough for demo captures:
 * kraft cardboard with packing tape and a shipping label, Lambert lighting, a cast
 * shadow plus contact shadow, concrete floor with noise and a soft vignette.
 */
object SceneShader {
    private const val EPS = 1e-3
    private const val TAPE_HALF_M = 0.024
    private val LIGHT = Vec3(0.45, 1.0, 0.55).normalized()

    fun render(scene: SyntheticScene, k: Intrinsics, pose: Pose): IntArray {
        val out = IntArray(k.width * k.height)
        val cx = k.width / 2.0
        val cy = k.height / 2.0
        val maxR = sqrt(cx * cx + cy * cy)
        for (v in 0 until k.height) {
            for (u in 0 until k.width) {
                val ray = CameraModel.pixelRay(u + 0.5, v + 0.5, k, pose)
                val t = scene.raycast(ray)
                val rgb = if (t ==
                    null
                ) {
                    floatArrayOf(0.12f, 0.13f, 0.14f)
                } else {
                    shade(scene, ray.origin + ray.direction * t)
                }
                val r = sqrt((u - cx) * (u - cx) + (v - cy) * (v - cy)) / maxR
                val vignette = (1.0 - 0.38 * r * r).toFloat()
                out[v * k.width + u] = argb(rgb[0] * vignette, rgb[1] * vignette, rgb[2] * vignette)
            }
        }
        return out
    }

    private fun shade(scene: SyntheticScene, p: Vec3): FloatArray {
        val box = scene.boxes.firstOrNull()
        if (box == null || abs(p.y - scene.floorY) < EPS) return floorColor(scene, box, p)
        return cardboard(box, p)
    }

    private fun floorColor(scene: SyntheticScene, box: SyntheticBox?, p: Vec3): FloatArray {
        val n = 0.06 * (noise(p.x * 18, p.z * 18) - 0.5) + 0.03 * (noise(p.x * 90, p.z * 90) - 0.5)
        // Expansion joints every 1.2 m.
        val joint = if (frac(p.x / 1.2) < 0.004 || frac(p.z / 1.2) < 0.004) -0.08 else 0.0
        var base = 0.40 + n + joint
        if (box != null) {
            val toLight = Ray(p + Vec3(0.0, EPS * 5, 0.0), LIGHT)
            if (scene.raycast(toLight) != null) base *= 0.58
            val d = outsideDistance(box, p)
            base *= 1.0 - 0.35 * exp(-d / 0.035)
        }
        val g = base.toFloat()
        return floatArrayOf(g * 0.98f, g, g * 1.03f)
    }

    private fun cardboard(box: SyntheticBox, p: Vec3): FloatArray {
        val q = local(box, p)
        val hl = box.lengthM / 2
        val hw = box.widthM / 2
        val faces = listOf(
            abs(q.y - box.heightM) to Vec3(0.0, 1.0, 0.0),
            abs(q.x - hl) to Vec3(1.0, 0.0, 0.0),
            abs(q.x + hl) to Vec3(-1.0, 0.0, 0.0),
            abs(q.z - hw) to Vec3(0.0, 0.0, 1.0),
            abs(q.z + hw) to Vec3(0.0, 0.0, -1.0)
        )
        val normalLocal = faces.minBy { it.first }.second
        val normal = Quaternion.fromAxisAngle(Vec3.UP, box.yawRad).rotate(normalLocal)
        val light = 0.42 + 0.58 * max(0.0, normal.dot(LIGHT))
        val fiber = 0.05 * (noise(q.x * 60 + q.y * 7, q.z * 60 + q.y * 31) - 0.5)
        var color = doubleArrayOf(0.78 + fiber, 0.60 + fiber, 0.39 + fiber)

        val onTop = normalLocal.y > 0.5
        val onEndFace = abs(normalLocal.x) > 0.5
        // Packing tape: along the top centre line and down both end faces.
        if ((onTop || onEndFace) && abs(q.z) < TAPE_HALF_M) {
            val gloss = if (onTop) 0.06 else 0.0
            color = doubleArrayOf(0.86 + gloss, 0.80 + gloss, 0.66 + gloss)
        }
        // Shipping label on the +z side.
        if (normalLocal.z > 0.5) {
            val lx = q.x + hl * 0.55
            val ly = q.y - box.heightM * 0.25
            if (lx in 0.0..0.16 && ly in 0.0..(box.heightM * 0.5).coerceAtMost(0.10)) {
                color = doubleArrayOf(0.94, 0.94, 0.92)
                val barcode = lx in 0.015..0.10 && ly in 0.012..0.04 && (floor(lx * 900).toInt() * 7 % 5) < 2
                val textLine = lx in 0.015..0.13 && (ly in 0.055..0.06 || ly in 0.07..0.075)
                if (barcode || textLine) color = doubleArrayOf(0.12, 0.12, 0.13)
            }
        }
        // Darken edges slightly to suggest folds.
        val edge = minOf(hl - abs(q.x), hw - abs(q.z), box.heightM - q.y)
        val fold = if (edge < 0.004) 0.85 else 1.0
        return floatArrayOf(
            (color[0] * light * fold).toFloat(),
            (color[1] * light * fold).toFloat(),
            (color[2] * light * fold).toFloat()
        )
    }

    private fun local(box: SyntheticBox, p: Vec3): Vec3 =
        Quaternion.fromAxisAngle(Vec3.UP, -box.yawRad).rotate(p - box.centerOnFloor)

    private fun outsideDistance(box: SyntheticBox, p: Vec3): Double {
        val q = local(box, p)
        val dx = max(0.0, abs(q.x) - box.lengthM / 2)
        val dz = max(0.0, abs(q.z) - box.widthM / 2)
        return sqrt(dx * dx + dz * dz)
    }

    private fun frac(x: Double) = x - floor(x)

    /** Smooth value noise in 0..1. */
    private fun noise(x: Double, y: Double): Double {
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        val fx = smooth(x - xi)
        val fy = smooth(y - yi)
        val a = hash(xi, yi)
        val b = hash(xi + 1, yi)
        val c = hash(xi, yi + 1)
        val d = hash(xi + 1, yi + 1)
        return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy
    }

    private fun smooth(t: Double) = t * t * (3 - 2 * t)

    private fun hash(x: Int, y: Int): Double {
        var h = x * 374_761_393 + y * 668_265_263
        h = (h xor (h ushr 13)) * 1_274_126_177
        return ((h xor (h ushr 16)) and 0xFFFF) / 65_535.0
    }

    private fun argb(r: Float, g: Float, b: Float): Int {
        fun c(x: Float) = (x.coerceIn(0f, 1f) * 255f).toInt()
        return (0xFF shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)
    }
}
