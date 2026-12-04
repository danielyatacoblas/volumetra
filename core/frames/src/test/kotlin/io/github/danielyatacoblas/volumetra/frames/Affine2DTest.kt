package io.github.danielyatacoblas.volumetra.frames

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class Affine2DTest {
    private val tol = 1e-9

    @Test
    fun identityMapsPointsToThemselves() {
        val (x, y) = Affine2D.IDENTITY.map(0.3, 0.7)
        assertThat(x).isWithin(tol).of(0.3)
        assertThat(y).isWithin(tol).of(0.7)
    }

    @Test
    fun fromUnitTriangleHitsTheThreeControlPoints() {
        val m = Affine2D.fromUnitTriangle(0.1, 0.2, 0.9, 0.25, 0.05, 0.8)
        assertThat(m.map(0.0, 0.0)).isEqualTo(0.1 to 0.2)
        val p1 = m.map(1.0, 0.0)
        assertThat(p1.first).isWithin(tol).of(0.9)
        assertThat(p1.second).isWithin(tol).of(0.25)
        val p2 = m.map(0.0, 1.0)
        assertThat(p2.first).isWithin(tol).of(0.05)
        assertThat(p2.second).isWithin(tol).of(0.8)
    }

    @Test
    fun inverseRoundTrip() {
        val m = Affine2D(2.0, 0.5, 0.1, -0.3, 1.5, 0.2)
        val inv = m.inverse()!!
        val (x, y) = m.map(0.37, 0.61)
        val (bx, by) = inv.map(x, y)
        assertThat(bx).isWithin(tol).of(0.37)
        assertThat(by).isWithin(tol).of(0.61)
    }

    @Test
    fun singularHasNoInverse() {
        assertThat(Affine2D(1.0, 2.0, 0.0, 2.0, 4.0, 0.0).inverse()).isNull()
    }

    @Test
    fun composeAppliesRightOperandFirst() {
        val scale = Affine2D(2.0, 0.0, 0.0, 0.0, 2.0, 0.0)
        val shift = Affine2D(1.0, 0.0, 1.0, 0.0, 1.0, 0.0)
        val (x, _) = shift.compose(scale).map(1.0, 0.0)
        assertThat(x).isWithin(tol).of(3.0)
        val (x2, _) = scale.compose(shift).map(1.0, 0.0)
        assertThat(x2).isWithin(tol).of(4.0)
    }

    @Test
    fun centerCropSameAspectIsIdentity() {
        val m = Affine2D.centerCrop(640, 480, 0, 1280, 960)
        val (x, y) = m.map(0.25, 0.75)
        assertThat(x).isWithin(tol).of(0.25)
        assertThat(y).isWithin(tol).of(0.75)
    }

    @Test
    fun centerCropWiderImageCropsSides() {
        // 4:3 image into a square view: horizontal overflow, center stays centered.
        val m = Affine2D.centerCrop(400, 300, 0, 300, 300)
        val (cx, cy) = m.map(0.5, 0.5)
        assertThat(cx).isWithin(tol).of(0.5)
        assertThat(cy).isWithin(tol).of(0.5)
        val (left, _) = m.map(0.0, 0.5)
        assertThat(left).isLessThan(0.0)
    }

    @Test
    fun centerCropRotation90MapsTopLeftToTopRight() {
        // Sensor landscape 640x480 shown in portrait 480x640 rotated 90° clockwise.
        val m = Affine2D.centerCrop(640, 480, 90, 480, 640)
        val (x, y) = m.map(0.0, 0.0)
        assertThat(x).isWithin(tol).of(1.0)
        assertThat(y).isWithin(tol).of(0.0)
        val (x2, y2) = m.map(1.0, 1.0)
        assertThat(x2).isWithin(tol).of(0.0)
        assertThat(y2).isWithin(tol).of(1.0)
    }

    @Test
    fun centerCropRotation180And270() {
        val m180 = Affine2D.centerCrop(640, 480, 180, 640, 480)
        assertThat(m180.map(0.0, 0.0).first).isWithin(tol).of(1.0)
        val m270 = Affine2D.centerCrop(640, 480, 270, 480, 640)
        val (x, y) = m270.map(0.0, 0.0)
        assertThat(x).isWithin(tol).of(0.0)
        assertThat(y).isWithin(tol).of(1.0)
    }

    @Test
    fun centerCropRejectsOddRotation() {
        assertThrows(IllegalArgumentException::class.java) { Affine2D.centerCrop(10, 10, 45, 10, 10) }
    }
}
