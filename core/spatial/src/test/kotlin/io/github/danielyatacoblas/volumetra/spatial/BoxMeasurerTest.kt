package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertThat
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Test

class BoxMeasurerTest {
    /** Top-face grid plus two side faces of a box centered at (cx, cz), yawed by [yawDeg]. */
    private fun boxPoints(
        cx: Double,
        cz: Double,
        length: Double,
        width: Double,
        height: Double,
        yawDeg: Double,
        step: Double = 0.005
    ): List<Vec3> {
        val yaw = Math.toRadians(yawDeg)
        val ex = Vec3(cos(yaw), 0.0, -sin(yaw))
        val ez = Vec3(sin(yaw), 0.0, cos(yaw))
        val center = Vec3(cx, 0.0, cz)
        fun at(a: Double, y: Double, b: Double): Vec3 = center + ex * a + ez * b + Vec3(0.0, y, 0.0)
        val pts = ArrayList<Vec3>()
        val nl = (length / step).toInt()
        val nw = (width / step).toInt()
        val nh = (height / step).toInt()
        for (i in 0..nl) {
            for (j in 0..nw) pts.add(at(-length / 2 + length * i / nl, height, -width / 2 + width * j / nw))
        }
        for (i in 0..nl) {
            for (k in 0..nh) pts.add(at(-length / 2 + length * i / nl, height * k / nh, width / 2))
        }
        for (j in 0..nw) {
            for (k in 0..nh) pts.add(at(length / 2, height * k / nh, -width / 2 + width * j / nw))
        }
        return pts
    }

    private fun floorPoints(): List<Vec3> {
        val pts = ArrayList<Vec3>()
        for (i in -40..40) {
            for (j in -40..40) pts.add(Vec3(i * 0.02, 0.0, j * 0.02))
        }
        return pts
    }

    @Test
    fun dimensionsNormalizeLengthAndWidth() {
        val d = BoxDimensions(0.2, 0.5, 0.1)
        assertThat(d.lengthM).isEqualTo(0.5)
        assertThat(d.widthM).isEqualTo(0.2)
        assertThat(d).isEqualTo(BoxDimensions(0.5, 0.2, 0.1))
        val (l, w, h) = d
        assertThat(l).isEqualTo(0.5)
        assertThat(w).isEqualTo(0.2)
        assertThat(h).isEqualTo(0.1)
        assertThat(d.copy(widthM = 0.9).lengthM).isEqualTo(0.9)
    }

    @Test
    fun dimensionUnitConversions() {
        val d = BoxDimensions(0.40, 0.30, 0.20)
        assertThat(d.lengthCm).isWithin(1e-9).of(40.0)
        assertThat(d.widthCm).isWithin(1e-9).of(30.0)
        assertThat(d.heightCm).isWithin(1e-9).of(20.0)
        assertThat(d.volumeM3).isWithin(1e-12).of(0.024)
        assertThat(d.volumeCm3).isWithin(1e-6).of(24000.0)
    }

    @Test
    fun measuresSyntheticBoxOnFloor() {
        val pts = floorPoints() + boxPoints(0.1, -0.05, 0.40, 0.30, 0.20, yawDeg = 20.0)
        val m = BoxMeasurer().measure(pts, Plane.horizontalAt(0.0))!!
        assertThat(m.dimensions.lengthM).isWithin(0.006).of(0.40)
        assertThat(m.dimensions.widthM).isWithin(0.006).of(0.30)
        assertThat(m.dimensions.heightM).isWithin(0.002).of(0.20)
        assertThat(m.footprint).hasSize(4)
        assertThat(m.topCorners).hasSize(4)
        for (c in m.footprint) assertThat(c.y).isWithin(1e-9).of(0.0)
        for (c in m.topCorners) assertThat(c.y).isWithin(0.002).of(0.20)
        val center = m.footprint.reduce { a, b -> a + b } / 4.0
        assertNear(center, Vec3(0.1, 0.0, -0.05), 0.006)
        assertThat(m.confidence).isGreaterThan(0.8)
    }

    @Test
    fun groundPlaneWithDownwardNormalIsHandled() {
        val pts = boxPoints(0.0, 0.0, 0.30, 0.20, 0.10, yawDeg = 0.0)
        val m = BoxMeasurer().measure(pts, Plane.horizontalAt(0.0).flipped())!!
        assertThat(m.dimensions.heightM).isWithin(0.002).of(0.10)
        assertThat(m.dimensions.lengthM).isWithin(0.006).of(0.30)
    }

    @Test
    fun seedSelectsRequestedCluster() {
        val small = boxPoints(-0.4, 0.0, 0.20, 0.10, 0.10, yawDeg = 0.0)
        val big = boxPoints(0.4, 0.0, 0.40, 0.30, 0.20, yawDeg = 0.0)
        val pts = small + big
        val measurer = BoxMeasurer()
        val noSeed = measurer.measure(pts, Plane.horizontalAt(0.0))!!
        assertThat(noSeed.dimensions.lengthM).isWithin(0.006).of(0.40)
        val seeded = measurer.measure(pts, Plane.horizontalAt(0.0), seed = Vec3(-0.4, 0.1, 0.0))!!
        assertThat(seeded.dimensions.lengthM).isWithin(0.006).of(0.20)
        val nearSeed = measurer.measure(pts, Plane.horizontalAt(0.0), seed = Vec3(-0.75, 0.0, 0.3))!!
        assertThat(nearSeed.dimensions.heightM).isWithin(0.002).of(0.10)
    }

    @Test
    fun onlyFloorOrTooFewPointsReturnsNull() {
        assertThat(BoxMeasurer().measure(floorPoints(), Plane.horizontalAt(0.0))).isNull()
        val few = boxPoints(0.0, 0.0, 0.05, 0.05, 0.05, yawDeg = 0.0, step = 0.025)
        assertThat(BoxMeasurer().measure(few, Plane.horizontalAt(0.0))).isNull()
    }
}
