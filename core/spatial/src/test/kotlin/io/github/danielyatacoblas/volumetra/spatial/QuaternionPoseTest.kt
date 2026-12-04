package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertThat
import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Test

class QuaternionPoseTest {
    @Test
    fun identityLeavesVectorsUnchanged() {
        val v = Vec3(0.3, -2.0, 5.0)
        assertNear(Quaternion.IDENTITY.rotate(v), v)
    }

    @Test
    fun axisAngleAboutYRotatesXToMinusZ() {
        val q = Quaternion.fromAxisAngle(Vec3.UP, PI / 2.0)
        assertNear(q.rotate(Vec3(1.0, 0.0, 0.0)), Vec3(0.0, 0.0, -1.0), 1e-12)
        assertNear(q.rotate(Vec3(0.0, 0.0, 1.0)), Vec3(1.0, 0.0, 0.0), 1e-12)
    }

    @Test
    fun axisAngleNormalizesAxisAndReportsAngle() {
        val q = Quaternion.fromAxisAngle(Vec3(0.0, 0.0, 5.0), 0.7)
        assertThat(q.norm()).isWithin(1e-12).of(1.0)
        assertThat(q.angle()).isWithin(1e-12).of(0.7)
        assertThat(Quaternion.fromAxisAngle(Vec3.ZERO, 1.0)).isEqualTo(Quaternion.IDENTITY)
    }

    @Test
    fun productComposesRotations() {
        val random = Random(1)
        repeat(20) {
            val a = randomQuaternion(random)
            val b = randomQuaternion(random)
            val v = randomVec3(random)
            assertNear((a * b).rotate(v), a.rotate(b.rotate(v)), 1e-9)
        }
    }

    @Test
    fun inverseUndoesRotationEvenWhenNotUnit() {
        val random = Random(2)
        repeat(20) {
            val q = randomQuaternion(random)
            val v = randomVec3(random, 3.0)
            assertNear(q.inverse().rotate(q.rotate(v)), v, 1e-9)
            val scaled = Quaternion(q.x * 2.0, q.y * 2.0, q.z * 2.0, q.w * 2.0)
            val product = scaled * scaled.inverse()
            assertThat(product.w).isWithin(1e-12).of(1.0)
        }
    }

    @Test
    fun normalizedHasUnitNorm() {
        val q = Quaternion(1.0, 2.0, 3.0, 4.0).normalized()
        assertThat(q.norm()).isWithin(1e-12).of(1.0)
        assertThat(q.w).isWithin(1e-12).of(4.0 / sqrt(30.0))
    }

    @Test
    fun rotationMatrixMatchesRotateAndRoundTrips() {
        val random = Random(3)
        repeat(20) {
            val q = randomQuaternion(random)
            val m = q.toRotationMatrix()
            val v = randomVec3(random)
            val mv = Vec3(
                m[0] * v.x + m[1] * v.y + m[2] * v.z,
                m[3] * v.x + m[4] * v.y + m[5] * v.z,
                m[6] * v.x + m[7] * v.y + m[8] * v.z
            )
            assertNear(mv, q.rotate(v), 1e-9)
            assertNear(Quaternion.fromRotationMatrix(m).rotate(v), q.rotate(v), 1e-9)
        }
    }

    @Test
    fun poseTransformAndInverseRoundTrip() {
        val random = Random(4)
        repeat(20) {
            val pose = Pose(randomVec3(random, 2.0), randomQuaternion(random))
            val p = randomVec3(random, 5.0)
            assertNear(pose.inverse().transformPoint(pose.transformPoint(p)), p, 1e-9)
        }
    }

    @Test
    fun poseComposeEqualsSequentialTransforms() {
        val random = Random(5)
        repeat(20) {
            val a = Pose(randomVec3(random, 2.0), randomQuaternion(random))
            val b = Pose(randomVec3(random, 2.0), randomQuaternion(random))
            val p = randomVec3(random)
            assertNear(a.compose(b).transformPoint(p), a.transformPoint(b.transformPoint(p)), 1e-9)
        }
    }

    @Test
    fun poseComposedWithInverseIsIdentity() {
        val pose = Pose(Vec3(1.0, -2.0, 0.5), Quaternion.fromAxisAngle(Vec3(1.0, 1.0, 0.0), 1.1))
        val id = pose.compose(pose.inverse())
        assertNear(id.translation, Vec3.ZERO, 1e-12)
        assertThat(id.rotation.angle()).isWithin(1e-7).of(0.0)
        assertNear(Pose.IDENTITY.transformPoint(Vec3(1.0, 2.0, 3.0)), Vec3(1.0, 2.0, 3.0))
    }

    @Test
    fun rotateVectorIgnoresTranslation() {
        val pose = Pose(Vec3(10.0, 20.0, 30.0), Quaternion.fromAxisAngle(Vec3.UP, PI))
        assertNear(pose.rotateVector(Vec3(1.0, 0.0, 0.0)), Vec3(-1.0, 0.0, 0.0), 1e-12)
        assertNear(pose.transformPoint(Vec3(1.0, 0.0, 0.0)), Vec3(9.0, 20.0, 30.0), 1e-12)
    }

    @Test
    fun fromArCoreConvertsFloatsAndNormalizes() {
        // 90 degrees about +Y, slightly non-unit as floats often are.
        val pose = Pose.fromArCore(1f, 2f, 3f, 0f, 0.7072f, 0f, 0.7072f)
        assertThat(pose.rotation.norm()).isWithin(1e-12).of(1.0)
        assertNear(pose.translation, Vec3(1.0, 2.0, 3.0), 1e-6)
        // Camera forward (-Z) rotated 90 degrees about +Y looks along -X.
        assertNear(pose.rotateVector(Vec3(0.0, 0.0, -1.0)), Vec3(-1.0, 0.0, 0.0), 1e-6)
    }
}
