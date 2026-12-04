package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertThat
import kotlin.random.Random
import org.junit.Test

/**
 * Tap-based and reference-card measurement paths.
 */
class ManualMeasureTest {
    private val ground = Plane.horizontalAt(0.0)
    private val camera = Vec3(1.0, 1.0, 1.5)

    @Test
    fun heightFromRayThroughTopCorner() {
        val base = Vec3(0.4, 0.0, 0.3)
        val top = Vec3(0.4, 0.2, 0.3)
        val ray = Ray(camera, top - camera)
        assertThat(PlaneTapMeasurer.heightFromRay(base, ray)!!).isWithin(1e-9).of(0.2)
    }

    @Test
    fun heightFromRayClosestPointWhenRayMissesSlightly() {
        val base = Vec3(0.0, 0.0, 0.0)
        // Horizontal ray at y = 0.3 passing 5 cm beside the vertical line.
        val ray = Ray(Vec3(-1.0, 0.3, 0.05), Vec3(1.0, 0.0, 0.0))
        assertThat(PlaneTapMeasurer.heightFromRay(base, ray)!!).isWithin(1e-9).of(0.3)
    }

    @Test
    fun heightFromRayDegenerateCasesAreNull() {
        val base = Vec3(0.0, 0.0, 0.0)
        assertThat(PlaneTapMeasurer.heightFromRay(base, Ray(Vec3(0.5, 1.0, 0.0), Vec3(0.0, -1.0, 0.0)))).isNull()
        val away = Ray(camera, camera - Vec3(0.0, 0.2, 0.0))
        assertThat(PlaneTapMeasurer.heightFromRay(base, away)).isNull()
    }

    @Test
    fun fromCornersMeasuresBox() {
        val a = Vec3(0.0, 0.002, 0.0)
        val b = Vec3(0.4, -0.001, 0.0)
        val c = Vec3(0.4, 0.0, 0.3)
        val ray = Ray(camera, Vec3(0.4, 0.2, 0.3) - camera)
        val d = PlaneTapMeasurer.fromCorners(a, b, c, ray, ground)!!
        assertThat(d.lengthM).isWithin(1e-9).of(0.4)
        assertThat(d.widthM).isWithin(1e-9).of(0.3)
        assertThat(d.heightM).isWithin(1e-9).of(0.2)
        assertThat(PlaneTapMeasurer.fromCorners(a, b, c, null, ground)!!.heightM).isEqualTo(0.0)
    }

    @Test
    fun fromCornersDegenerateEdgeIsNull() {
        val a = Vec3(0.0, 0.0, 0.0)
        assertThat(PlaneTapMeasurer.fromCorners(a, a, Vec3(0.3, 0.0, 0.0), null, ground)).isNull()
    }

    @Test
    fun rayHitGroundReprojectsToSamePixel() {
        val k = Intrinsics(500.0, 500.0, 320.0, 240.0, 640, 480)
        val target = Vec3(0.2, 0.0, -0.1)
        val pose = lookAt(Vec3(0.5, 1.2, 0.9), target)
        val hit = PlaneTapMeasurer.rayHitGround(320.0, 240.0, k, pose, ground)!!
        assertNear(hit, target, 1e-9)
        val px = CameraModel.project(pose.inverse().transformPoint(hit), k)!!
        assertNear(px, Vec2(320.0, 240.0), 1e-6)
    }

    @Test
    fun homographyFromIdentityCorrespondences() {
        val pts = listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0), Vec2(1.0, 1.0), Vec2(0.0, 1.0))
        val h = Homography.fromCorrespondences(pts, pts)!!
        assertNear(h.map(Vec2(0.3, 0.7)), Vec2(0.3, 0.7), 1e-12)
    }

    @Test
    fun homographyRecoversKnownProjectiveMap() {
        val truth = Homography(doubleArrayOf(1.2, 0.1, 30.0, -0.05, 0.9, 12.0, 0.0004, -0.0002, 1.0))
        val src = listOf(Vec2(10.0, 20.0), Vec2(400.0, 35.0), Vec2(380.0, 300.0), Vec2(25.0, 280.0))
        val h = Homography.fromCorrespondences(src, src.map { truth.map(it) })!!
        val random = Random(40)
        repeat(20) {
            val p = Vec2(random.nextDouble() * 500.0, random.nextDouble() * 400.0)
            assertNear(h.map(p), truth.map(p), 1e-6)
        }
    }

    @Test
    fun homographyInverseRoundTrip() {
        val src = listOf(Vec2(0.0, 0.0), Vec2(2.0, 0.0), Vec2(2.0, 1.0), Vec2(0.0, 1.0))
        val dst = listOf(Vec2(100.0, 120.0), Vec2(380.0, 90.0), Vec2(400.0, 260.0), Vec2(80.0, 300.0))
        val h = Homography.fromCorrespondences(src, dst)!!
        for (i in 0 until 4) assertNear(h.map(src[i]), dst[i], 1e-9)
        val inv = h.inverse()!!
        val random = Random(41)
        repeat(20) {
            val p = Vec2(random.nextDouble() * 2.0, random.nextDouble())
            assertNear(inv.map(h.map(p)), p, 1e-9)
        }
    }

    @Test
    fun homographyDegenerateInputsAreNull() {
        val line = listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0), Vec2(2.0, 0.0), Vec2(3.0, 0.0))
        val square = listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0), Vec2(1.0, 1.0), Vec2(0.0, 1.0))
        assertThat(Homography.fromCorrespondences(line, square)).isNull()
        assertThat(Homography.fromCorrespondences(square.take(3), square.take(3))).isNull()
        assertThat(Homography(doubleArrayOf(1.0, 2.0, 3.0, 2.0, 4.0, 6.0, 0.0, 0.0, 1.0)).inverse()).isNull()
    }

    @Test
    fun referenceCardMeasuresTopFaceInPerspective() {
        val k = Intrinsics(624.0, 624.0, 320.0, 240.0, 640, 480)
        val h = 0.12
        val pose = lookAt(Vec3(0.30, 0.70, 0.55), Vec3(0.0, h, 0.0))
        val toPx = { p: Vec3 -> CameraModel.project(pose.inverse().transformPoint(p), k)!! }
        val tl = Vec3(-0.10, h, -0.05)
        val card = listOf(
            tl,
            tl + Vec3(0.0856, 0.0, 0.0),
            tl + Vec3(0.0856, 0.0, 0.05398),
            tl + Vec3(0.0, 0.0, 0.05398)
        ).map(toPx)
        // Face corners deliberately given in a scrambled order.
        val face = listOf(
            Vec3(0.165, h, 0.095),
            Vec3(-0.165, h, -0.095),
            Vec3(0.165, h, -0.095),
            Vec3(-0.165, h, 0.095)
        ).map(toPx)
        val size = ReferenceMeasurer.measureFace(card, face)!!
        assertThat(size.longM).isWithin(0.002).of(0.33)
        assertThat(size.shortM).isWithin(0.002).of(0.19)
    }

    @Test
    fun referenceMeasurerRejectsBadInput() {
        val sq = listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0), Vec2(1.0, 1.0), Vec2(0.0, 1.0))
        assertThat(ReferenceMeasurer.measureFace(sq.take(3), sq)).isNull()
        assertThat(ReferenceMeasurer.measureFace(sq, sq.take(2))).isNull()
    }

    @Test
    fun combineTopAndSideFaces() {
        val dims = ReferenceMeasurer.combine(FaceSize(0.33, 0.19), FaceSize(0.33, 0.12))
        assertThat(dims).isEqualTo(BoxDimensions(0.33, 0.19, 0.12))
        val sideOnShortEdge = ReferenceMeasurer.combine(FaceSize(0.33, 0.19), FaceSize(0.19, 0.12))
        assertThat(sideOnShortEdge.heightM).isEqualTo(0.12)
        val tall = ReferenceMeasurer.combine(FaceSize(0.25, 0.25), FaceSize(0.45, 0.25))
        assertThat(tall.heightM).isEqualTo(0.45)
    }

    /** Local look-at (spatial tests must not rely on fixtures for this simple helper). */
    private fun lookAt(eye: Vec3, target: Vec3): Pose {
        val back = (eye - target).normalized()
        val right = (Vec3.UP cross back).normalized()
        val up = back cross right
        val m = DoubleArray(9)
        val cols = listOf(right, up, back)
        for (c in 0 until 3) {
            m[c] = cols[c].x
            m[3 + c] = cols[c].y
            m[6 + c] = cols[c].z
        }
        return Pose(eye, Quaternion.fromRotationMatrix(m))
    }
}
