package io.github.danielyatacoblas.volumetra.frames

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.Trace
import android.util.Log
import com.google.ar.core.Config
import com.google.ar.core.Coordinates2d
import com.google.ar.core.Frame
import com.google.ar.core.Plane
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.NotYetAvailableException
import io.github.danielyatacoblas.volumetra.imaging.YuvPlanes
import io.github.danielyatacoblas.volumetra.spatial.Intrinsics
import io.github.danielyatacoblas.volumetra.spatial.Plane as GeoPlane
import io.github.danielyatacoblas.volumetra.spatial.Pose
import io.github.danielyatacoblas.volumetra.spatial.Vec3
import java.util.concurrent.atomic.AtomicLong
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * ARCore source: ARCore owns the camera; each GL frame gives image + pose + depth aligned.
 *
 * It is also the [GLSurfaceView.Renderer] that draws the camera background, so ARCore's
 * `update()` runs on the GL thread as ARCore requires. Frames are emitted at most every
 * [minFrameIntervalNanos] (set by the thermal governor) into a one-slot, drop-oldest flow.
 */
class ArCoreFrameSource(
    private val context: Context,
    private val imu: ImuGravitySensor?
) : FrameSource, GLSurfaceView.Renderer {

    private val _frames = MutableSharedFlow<CameraFrame>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val frames: Flow<CameraFrame> = _frames.asSharedFlow()

    private val dropped = AtomicLong()
    override val droppedFrames: Long get() = dropped.get()

    override var kind: FrameSourceKind = FrameSourceKind.ARCORE_PLANE
        private set

    @Volatile
    var minFrameIntervalNanos: Long = 0L

    /** Thread id of the GL thread (capture work), for the ADPF hint session. */
    @Volatile
    var glThreadId: Int = 0
        private set

    /** Last ARCore problem, shown on screen (e.g. "Mueve el teléfono"). */
    @Volatile
    var lastStatus: String = ""
        private set

    private var session: Session? = null
    private val background = ArBackgroundRenderer()
    private var lastEmitNanos = 0L
    private var yuvReuse: YuvPlanes? = null
    private var viewWidth = 1
    private var viewHeight = 1
    private val viewCoords = FloatArray(6)

    /** Creates and configures the session. Call after the CAMERA permission is granted. */
    fun open(preferRawDepth: Boolean = true) {
        if (session != null) return
        val s = Session(context)
        val config = Config(s).apply {
            depthMode = when {
                preferRawDepth && s.isDepthModeSupported(Config.DepthMode.RAW_DEPTH_ONLY) ->
                    Config.DepthMode.RAW_DEPTH_ONLY

                s.isDepthModeSupported(Config.DepthMode.AUTOMATIC) -> Config.DepthMode.AUTOMATIC

                else -> Config.DepthMode.DISABLED
            }
            planeFindingMode = Config.PlaneFindingMode.HORIZONTAL
            focusMode = Config.FocusMode.AUTO
            updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
        }
        s.configure(config)
        kind = if (config.depthMode == Config.DepthMode.DISABLED) {
            FrameSourceKind.ARCORE_PLANE
        } else {
            FrameSourceKind.ARCORE_DEPTH
        }
        session = s
    }

    fun resume() {
        session?.resume()
    }

    fun pause() {
        session?.pause()
    }

    fun close() {
        session?.close()
        session = null
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        background.createOnGlThread()
        session?.setCameraTextureName(background.textureId)
        glThreadId = android.os.Process.myTid()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        viewWidth = width
        viewHeight = height
        val rotation = context.display?.rotation ?: 0
        session?.setDisplayGeometry(rotation, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val s = session ?: return
        val frame = try {
            s.setCameraTextureName(background.textureId)
            s.update()
        } catch (e: Exception) {
            Log.w(TAG, "ARCore update failed", e)
            lastStatus = e.message ?: "ARCore error"
            return
        }
        background.draw(frame)
        val camera = frame.camera
        if (camera.trackingState != TrackingState.TRACKING) {
            lastStatus = "Tracking: ${camera.trackingFailureReason}"
            return
        }
        lastStatus = ""
        val now = frame.timestamp
        if (now - lastEmitNanos < minFrameIntervalNanos) return
        lastEmitNanos = now
        Trace.beginSection("vol:capture")
        try {
            emit(frame, s)
        } finally {
            Trace.endSection()
        }
    }

    private fun emit(frame: Frame, s: Session) {
        val camera = frame.camera
        val image = try {
            frame.acquireCameraImage().use { img -> ImageCopy.yuv(img, yuvReuse).also { yuvReuse = it } }
        } catch (_: NotYetAvailableException) {
            null
        }
        val depth = if (kind == FrameSourceKind.ARCORE_DEPTH) acquireDepth(frame) else null
        val p = camera.pose
        val pose = Pose.fromArCore(p.tx(), p.ty(), p.tz(), p.qx(), p.qy(), p.qz(), p.qw())
        val k = camera.imageIntrinsics
        val focal = k.focalLength
        val pp = k.principalPoint
        val dims = k.imageDimensions
        val intrinsics = Intrinsics(
            focal[0].toDouble(),
            focal[1].toDouble(),
            pp[0].toDouble(),
            pp[1].toDouble(),
            dims[0],
            dims[1]
        )
        val cameraFrame = CameraFrame(
            timestampNanos = frame.timestamp,
            kind = kind,
            image = image,
            rotationDegrees = 0,
            cameraToWorld = pose,
            imageIntrinsics = intrinsics,
            depth = depth,
            groundPlane = lowestHorizontalPlane(s),
            gravityDevice = imu?.gravity?.value,
            imageToView = imageToView(frame)
        )
        if (!_frames.tryEmit(cameraFrame)) dropped.incrementAndGet()
    }

    private fun acquireDepth(frame: Frame) = try {
        frame.acquireRawDepthImage16Bits().use { depthImage ->
            val confidence = runCatching { frame.acquireRawDepthConfidenceImage() }.getOrNull()
            try {
                ImageCopy.depth(depthImage, confidence)
            } finally {
                confidence?.close()
            }
        }
    } catch (_: NotYetAvailableException) {
        null
    } catch (_: IllegalStateException) {
        // Raw depth disabled: fall back to smoothed depth.
        runCatching { frame.acquireDepthImage16Bits().use { ImageCopy.depth(it, null) } }.getOrNull()
    }

    private fun imageToView(frame: Frame): Affine2D {
        val src = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f)
        frame.transformCoordinates2d(Coordinates2d.IMAGE_NORMALIZED, src, Coordinates2d.VIEW_NORMALIZED, viewCoords)
        return Affine2D.fromUnitTriangle(
            viewCoords[0].toDouble(),
            viewCoords[1].toDouble(),
            viewCoords[2].toDouble(),
            viewCoords[3].toDouble(),
            viewCoords[4].toDouble(),
            viewCoords[5].toDouble()
        )
    }

    private fun lowestHorizontalPlane(s: Session): GeoPlane? = s.getAllTrackables(Plane::class.java)
        .filter { it.trackingState == TrackingState.TRACKING && it.type == Plane.Type.HORIZONTAL_UPWARD_FACING }
        .minByOrNull { it.centerPose.ty() }
        ?.let { plane ->
            val c = plane.centerPose
            val up = FloatArray(3).also { c.getTransformedAxis(1, 1f, it, 0) }
            GeoPlane.fromPointNormal(
                Vec3(c.tx().toDouble(), c.ty().toDouble(), c.tz().toDouble()),
                Vec3(up[0].toDouble(), up[1].toDouble(), up[2].toDouble()).normalized()
            )
        }

    private companion object {
        const val TAG = "ArCoreFrameSource"
    }
}
