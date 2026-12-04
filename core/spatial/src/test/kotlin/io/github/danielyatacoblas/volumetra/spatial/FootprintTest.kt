package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertThat
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Test

class FootprintTest {
    private fun signedArea(poly: List<Vec2>): Double {
        var acc = 0.0
        for (i in poly.indices) acc += poly[i] cross poly[(i + 1) % poly.size]
        return acc / 2.0
    }

    private fun assertRect(angleDeg: Double, length: Double = 0.4, width: Double = 0.2, tol: Double = 0.006) {
        val angle = Math.toRadians(angleDeg)
        val center = Vec2(1.5, -0.7)
        val rect = MinAreaRect.fit(rectGrid(center, length, width, angle))!!
        assertThat(rect.length).isWithin(tol).of(length)
        assertThat(rect.width).isWithin(tol).of(width)
        assertNear(rect.center, center, tol)
        assertThat(axisAngleDiffDeg(rect.angleRad, angle)).isLessThan(0.5)
    }

    @Test
    fun hullOfSquareIgnoresInteriorPointsAndIsCcw() {
        val random = Random(30)
        val pts = ArrayList<Vec2>()
        pts.add(Vec2(0.0, 0.0))
        pts.add(Vec2(1.0, 0.0))
        pts.add(Vec2(1.0, 1.0))
        pts.add(Vec2(0.0, 1.0))
        repeat(100) { pts.add(Vec2(0.05 + random.nextDouble() * 0.9, 0.05 + random.nextDouble() * 0.9)) }
        val hull = ConvexHull.of(pts.shuffled(random))
        assertThat(hull).hasSize(4)
        assertThat(hull).containsExactly(Vec2(0.0, 0.0), Vec2(1.0, 0.0), Vec2(1.0, 1.0), Vec2(0.0, 1.0))
        assertThat(signedArea(hull)).isWithin(1e-12).of(1.0)
    }

    @Test
    fun hullDropsCollinearEdgePoints() {
        val pts = listOf(Vec2(0.0, 0.0), Vec2(0.5, 0.0), Vec2(1.0, 0.0), Vec2(1.0, 1.0), Vec2(0.0, 1.0))
        assertThat(ConvexHull.of(pts)).hasSize(4)
    }

    @Test
    fun hullOfDegenerateInputs() {
        assertThat(ConvexHull.of(emptyList())).isEmpty()
        assertThat(ConvexHull.of(listOf(Vec2(1.0, 1.0), Vec2(1.0, 1.0)))).hasSize(1)
        val line = (0 until 5).map { Vec2(it.toDouble(), 2.0 * it) }
        assertThat(ConvexHull.of(line)).containsExactly(Vec2(0.0, 0.0), Vec2(4.0, 8.0))
    }

    @Test
    fun minAreaRectAxisAligned() = assertRect(0.0)

    @Test
    fun minAreaRectRotated17() = assertRect(17.0)

    @Test
    fun minAreaRectRotated45() = assertRect(45.0)

    @Test
    fun minAreaRectRotated89() = assertRect(89.0)

    @Test
    fun minAreaRectRotated123WithSquareishShape() = assertRect(123.0, length = 0.3, width = 0.25)

    @Test
    fun minAreaRectTrimsOutliers() {
        val angle = Math.toRadians(17.0)
        val pts = ArrayList(rectGrid(Vec2(0.0, 0.0), 0.4, 0.2, angle))
        val random = Random(31)
        repeat(20) {
            val far = 0.5 + random.nextDouble() * 0.5
            pts.add(Vec2(far * cos(angle), far * sin(angle)))
        }
        val rect = MinAreaRect.fit(pts)!!
        assertThat(rect.length).isWithin(0.006).of(0.4)
        assertThat(rect.width).isWithin(0.006).of(0.2)
        val untrimmed = MinAreaRect.fit(pts, trimFraction = 0.0)!!
        assertThat(untrimmed.length).isGreaterThan(0.9)
    }

    @Test
    fun minAreaRectDegenerateInputsReturnNull() {
        assertThat(MinAreaRect.fit(listOf(Vec2(0.0, 0.0), Vec2(1.0, 1.0)))).isNull()
        val line = (0 until 50).map { Vec2(it * 0.01, it * 0.02) }
        assertThat(MinAreaRect.fit(line)).isNull()
    }

    @Test
    fun minAreaRectCornersAreCcwAndConsistent() {
        val rect = MinAreaRect.fit(rectGrid(Vec2(0.2, 0.1), 0.5, 0.3, Math.toRadians(30.0)))!!
        assertThat(rect.corners).hasSize(4)
        assertThat(signedArea(rect.corners)).isWithin(1e-9).of(rect.length * rect.width)
        assertThat(rect.corners[0].distanceTo(rect.corners[1])).isWithin(1e-9).of(rect.length)
        assertThat(rect.corners[1].distanceTo(rect.corners[2])).isWithin(1e-9).of(rect.width)
        assertThat(rect.angleRad).isAtLeast(0.0)
        assertThat(rect.angleRad).isLessThan(Math.PI)
        assertThat(rect.area).isWithin(1e-12).of(rect.length * rect.width)
    }
}
