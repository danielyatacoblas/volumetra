package io.github.danielyatacoblas.volumetra.demo

import io.github.danielyatacoblas.volumetra.fixtures.CameraRigs
import io.github.danielyatacoblas.volumetra.fixtures.SyntheticBox
import io.github.danielyatacoblas.volumetra.fixtures.SyntheticDepthRenderer
import io.github.danielyatacoblas.volumetra.fixtures.SyntheticScene
import io.github.danielyatacoblas.volumetra.frames.CameraFrame
import io.github.danielyatacoblas.volumetra.frames.FrameSource
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import io.github.danielyatacoblas.volumetra.inference.BoxF
import io.github.danielyatacoblas.volumetra.inference.Detection
import io.github.danielyatacoblas.volumetra.spatial.CameraModel
import io.github.danielyatacoblas.volumetra.spatial.Intrinsics
import io.github.danielyatacoblas.volumetra.spatial.Pose
import io.github.danielyatacoblas.volumetra.spatial.Vec3
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Demo mode: a 40 × 30 × 20 cm box on a floor, seen by a camera that orbits slowly.
 * Produces depth with sensor-like noise and dropout, a shaded RGB preview and the
 * "detection" a perfect detector would return. Works on the emulator.
 */
class SyntheticFrameSource(
    private val box: SyntheticBox = SyntheticBox(Vec3(0.0, 0.0, 0.0), 0.40, 0.30, 0.20, yawRad = 0.35),
    private val noiseStdM: Double = 0.004,
    private val dropoutRate: Double = 0.03,
    private val frameIntervalMs: Long = 66,
    /** false = still camera on a fixed, photo-like frame (demo captures); true = slow orbit. */
    private val orbit: Boolean = false
) : FrameSource {
    override val kind = FrameSourceKind.SYNTHETIC

    private val _frames = MutableSharedFlow<CameraFrame>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val frames: Flow<CameraFrame> = _frames.asSharedFlow()
    private val dropped = AtomicLong()
    override val droppedFrames: Long get() = dropped.get()

    private val _preview = MutableStateFlow<RgbFrame?>(null)

    /** Shaded preview of the scene for the screen (ARGB, [IMAGE_W] × [IMAGE_H]). */
    val preview: StateFlow<RgbFrame?> = _preview.asStateFlow()

    /** What a perfect detector sees in the latest frame. */
    @Volatile
    var currentDetections: List<Detection> = emptyList()
        private set

    val scene = SyntheticScene(boxes = listOf(box))
    val imageIntrinsics = Intrinsics(IMAGE_W * FOCAL, IMAGE_W * FOCAL, IMAGE_W / 2.0, IMAGE_H / 2.0, IMAGE_W, IMAGE_H)
    private val depthIntrinsics = imageIntrinsics.scaledTo(DEPTH_W, DEPTH_H)
    private val random = Random(SEED)

    fun start(scope: CoroutineScope): Job = scope.launch(Dispatchers.Default) {
        var t = 0.0
        var still: Pair<IntArray, io.github.danielyatacoblas.volumetra.imaging.YuvPlanes>? = null
        while (isActive) {
            val pose = poseAt(t)
            val depth = SyntheticDepthRenderer.render(scene, depthIntrinsics, pose, noiseStdM, dropoutRate, random)
            // Still mode renders the photo-like image once; the depth keeps its per-frame sensor noise.
            val (rgb, yuv) = still
                ?: SceneShader.render(scene, imageIntrinsics, pose).let {
                    it to YuvEncode.fromArgb(IMAGE_W, IMAGE_H, it)
                }
            if (!orbit) still = rgb to yuv
            if (_preview.value?.argb !== rgb) _preview.value = RgbFrame(IMAGE_W, IMAGE_H, rgb)
            currentDetections = listOfNotNull(projectBox(pose))
            val frame = CameraFrame(
                timestampNanos = System.nanoTime(),
                kind = kind,
                image = yuv,
                cameraToWorld = pose,
                imageIntrinsics = imageIntrinsics,
                depth = depth
            )
            if (!_frames.tryEmit(frame)) dropped.incrementAndGet()
            t += frameIntervalMs / MS_PER_S
            delay(frameIntervalMs)
        }
    }

    /** Camera orbits ±25° around the box at ~0.85 m, looking down ~45°. */
    fun poseAt(tSeconds: Double): Pose {
        val angle = if (orbit) ORBIT_AMPLITUDE * sin(tSeconds * ORBIT_SPEED) else STILL_ANGLE
        val eye = Vec3(sin(angle) * ORBIT_RADIUS, ORBIT_HEIGHT, cos(angle) * ORBIT_RADIUS)
        return CameraRigs.lookAt(eye, Vec3(0.0, box.heightM / 2, 0.0))
    }

    private fun projectBox(pose: Pose): Detection? {
        val worldToCamera = pose.inverse()
        val c = box.centerOnFloor
        val corners = buildList {
            for (sx in listOf(-0.5, 0.5)) {
                for (sz in listOf(-0.5, 0.5)) {
                    for (y in listOf(0.0, box.heightM)) {
                        val lx = sx * box.lengthM
                        val lz = sz * box.widthM
                        val x = lx * cos(box.yawRad) + lz * sin(box.yawRad)
                        val z = -lx * sin(box.yawRad) + lz * cos(box.yawRad)
                        add(Vec3(c.x + x, c.y + y, c.z + z))
                    }
                }
            }
        }
        val px = corners.mapNotNull { CameraModel.project(worldToCamera.transformPoint(it), imageIntrinsics) }
        if (px.size != corners.size) return null
        val box = BoxF(
            (px.minOf { it.x } / IMAGE_W).toFloat(),
            (px.minOf { it.y } / IMAGE_H).toFloat(),
            (px.maxOf { it.x } / IMAGE_W).toFloat(),
            (px.maxOf { it.y } / IMAGE_H).toFloat()
        ).clamp()
        return Detection(box, DEMO_SCORE, 0, "box")
    }

    /** ARGB pixels for the preview. */
    class RgbFrame(val width: Int, val height: Int, val argb: IntArray)

    companion object {
        // Phone-shaped (9:20) so the still fills a portrait screen without distortion.
        const val IMAGE_W = 360
        const val IMAGE_H = 800
        const val DEPTH_W = 108
        const val DEPTH_H = 240
        private const val FOCAL = 1.1
        private const val SEED = 11
        private const val MS_PER_S = 1000.0
        private const val ORBIT_AMPLITUDE = 0.45
        private const val STILL_ANGLE = 0.28
        private const val ORBIT_SPEED = 0.35
        private const val ORBIT_RADIUS = 0.62
        private const val ORBIT_HEIGHT = 0.80
        private const val DEMO_SCORE = 0.9f
    }
}
