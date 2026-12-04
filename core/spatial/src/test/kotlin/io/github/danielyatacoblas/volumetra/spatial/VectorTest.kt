package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertThat
import kotlin.math.sqrt
import org.junit.Test

class VectorTest {
    @Test
    fun vec3ArithmeticOperators() {
        val a = Vec3(1.0, 2.0, 3.0)
        val b = Vec3(-4.0, 0.5, 2.0)
        assertThat(a + b).isEqualTo(Vec3(-3.0, 2.5, 5.0))
        assertThat(a - b).isEqualTo(Vec3(5.0, 1.5, 1.0))
        assertThat(a * 2.0).isEqualTo(Vec3(2.0, 4.0, 6.0))
        assertThat(a / 2.0).isEqualTo(Vec3(0.5, 1.0, 1.5))
        assertThat(-a).isEqualTo(Vec3(-1.0, -2.0, -3.0))
    }

    @Test
    fun vec3DotProduct() {
        assertThat(Vec3(1.0, 2.0, 3.0) dot Vec3(4.0, -5.0, 6.0)).isWithin(1e-12).of(12.0)
    }

    @Test
    fun vec3CrossIsRightHandedAndOrthogonal() {
        val x = Vec3(1.0, 0.0, 0.0)
        val y = Vec3(0.0, 1.0, 0.0)
        assertThat(x cross y).isEqualTo(Vec3(0.0, 0.0, 1.0))
        val a = Vec3(0.3, -1.2, 2.0)
        val b = Vec3(1.5, 0.4, -0.7)
        val c = a cross b
        assertThat(c dot a).isWithin(1e-12).of(0.0)
        assertThat(c dot b).isWithin(1e-12).of(0.0)
    }

    @Test
    fun vec3NormAndNormalized() {
        val v = Vec3(3.0, 4.0, 12.0)
        assertThat(v.norm()).isWithin(1e-12).of(13.0)
        assertThat(v.normalized().norm()).isWithin(1e-12).of(1.0)
        assertNear(v.normalized(), Vec3(3.0 / 13.0, 4.0 / 13.0, 12.0 / 13.0))
    }

    @Test
    fun vec3NormalizedZeroStaysZero() {
        assertThat(Vec3.ZERO.normalized()).isEqualTo(Vec3.ZERO)
    }

    @Test
    fun vec3ConstantsAndDistance() {
        assertThat(Vec3.UP).isEqualTo(Vec3(0.0, 1.0, 0.0))
        assertThat(Vec3(1.0, 1.0, 1.0).distanceTo(Vec3.ZERO)).isWithin(1e-12).of(sqrt(3.0))
    }

    @Test
    fun vec2Algebra() {
        val a = Vec2(1.0, 2.0)
        val b = Vec2(3.0, -1.0)
        assertThat(a + b).isEqualTo(Vec2(4.0, 1.0))
        assertThat(a - b).isEqualTo(Vec2(-2.0, 3.0))
        assertThat(a * 3.0).isEqualTo(Vec2(3.0, 6.0))
        assertThat(a / 2.0).isEqualTo(Vec2(0.5, 1.0))
        assertThat(a dot b).isWithin(1e-12).of(1.0)
        assertThat(Vec2(3.0, 4.0).norm()).isWithin(1e-12).of(5.0)
        assertThat(Vec2(0.0, 5.0).normalized()).isEqualTo(Vec2(0.0, 1.0))
    }

    @Test
    fun vec2CrossSignGivesOrientation() {
        val x = Vec2(1.0, 0.0)
        val y = Vec2(0.0, 1.0)
        assertThat(x cross y).isWithin(1e-12).of(1.0)
        assertThat(y cross x).isWithin(1e-12).of(-1.0)
        assertThat(x cross Vec2(2.0, 0.0)).isWithin(1e-12).of(0.0)
    }
}
