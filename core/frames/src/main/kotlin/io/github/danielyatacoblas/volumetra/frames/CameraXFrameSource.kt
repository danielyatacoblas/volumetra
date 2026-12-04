package io.github.danielyatacoblas.volumetra.frames

import android.content.Context
import android.os.Trace
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * CameraX `ImageAnalysis` source for the no-AR mode.
 *
 * `STRATEGY_KEEP_ONLY_LATEST` + a one-slot `DROP_OLDEST` flow: slow consumers drop frames,
 * nothing is queued. The `ImageProxy` is closed right after the copy.
 */
class CameraXFrameSource(
    private val context: Context,
    private val imu: ImuGravitySensor?
) : FrameSource {
    override val kind: FrameSourceKind = FrameSourceKind.CAMERAX

    private val _frames = MutableSharedFlow<CameraFrame>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val frames: Flow<CameraFrame> = _frames.asSharedFlow()

    private val dropped = AtomicLong()
    override val droppedFrames: Long get() = dropped.get()

    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "volumetra-analysis")
    }

    /** Thread id of the analysis thread, for the ADPF hint session. */
    @Volatile
    var analysisThreadId: Int = 0
        private set

    private var provider: ProcessCameraProvider? = null

    /**
     * Binds preview + analysis to [owner]. Call again with another [analysisSize] when the
     * thermal governor changes the analysis resolution.
     */
    fun bind(owner: LifecycleOwner, surfaceProvider: Preview.SurfaceProvider?, analysisSize: Size) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val cameraProvider = future.get()
            provider = cameraProvider
            val selector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(analysisSize, ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
                )
                .build()
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(selector)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build()
            analysis.setAnalyzer(analysisExecutor, ::analyze)
            val preview = surfaceProvider?.let { sp -> Preview.Builder().build().also { it.surfaceProvider = sp } }
            cameraProvider.unbindAll()
            val useCases = listOfNotNull(preview, analysis).toTypedArray()
            cameraProvider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, *useCases)
        }, ContextCompat.getMainExecutor(context))
    }

    fun unbind() {
        provider?.unbindAll()
    }

    fun shutdown() {
        unbind()
        analysisExecutor.shutdown()
    }

    @OptIn(ExperimentalGetImage::class)
    private fun analyze(proxy: ImageProxy) {
        analysisThreadId = android.os.Process.myTid()
        try {
            Trace.beginSection("vol:capture")
            val image = proxy.image ?: return
            val planes = ImageCopy.yuv(image)
            val frame = CameraFrame(
                timestampNanos = proxy.imageInfo.timestamp,
                kind = kind,
                image = planes,
                rotationDegrees = proxy.imageInfo.rotationDegrees,
                gravityDevice = imu?.gravity?.value
            )
            if (!_frames.tryEmit(frame)) dropped.incrementAndGet()
        } finally {
            proxy.close()
            Trace.endSection()
        }
    }
}
