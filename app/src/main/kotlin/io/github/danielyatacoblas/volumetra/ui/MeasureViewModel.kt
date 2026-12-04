package io.github.danielyatacoblas.volumetra.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Build
import android.os.Process
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.danielyatacoblas.volumetra.VolumetraApp
import io.github.danielyatacoblas.volumetra.demo.SyntheticFrameSource
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasureMode
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasurementRecord
import io.github.danielyatacoblas.volumetra.feature.measure.EngineHolder
import io.github.danielyatacoblas.volumetra.feature.measure.MeasurePipeline
import io.github.danielyatacoblas.volumetra.feature.measure.MeasureUiState
import io.github.danielyatacoblas.volumetra.frames.ArCoreFrameSource
import io.github.danielyatacoblas.volumetra.frames.CameraXFrameSource
import io.github.danielyatacoblas.volumetra.frames.FrameSource
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import io.github.danielyatacoblas.volumetra.frames.ImuGravitySensor
import io.github.danielyatacoblas.volumetra.imaging.RgbImage
import io.github.danielyatacoblas.volumetra.inference.Accelerator
import io.github.danielyatacoblas.volumetra.inference.FakeInferenceEngine
import io.github.danielyatacoblas.volumetra.inference.InferenceEngineFactory
import io.github.danielyatacoblas.volumetra.inference.ModelSpec
import io.github.danielyatacoblas.volumetra.perf.AndroidTracer
import io.github.danielyatacoblas.volumetra.perf.CpuHintSession
import io.github.danielyatacoblas.volumetra.perf.FpsCounter
import io.github.danielyatacoblas.volumetra.perf.NoOpHintSession
import io.github.danielyatacoblas.volumetra.perf.PipelinePolicy
import io.github.danielyatacoblas.volumetra.perf.StageTimer
import io.github.danielyatacoblas.volumetra.perf.SystemNanoClock
import io.github.danielyatacoblas.volumetra.perf.ThermalGovernor
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Wires one measuring session: frame source → pipeline (single analysis thread) ←
 * thermal governor, ADPF hint session and the inference engine.
 */
class MeasureViewModel(app: Application, val kind: FrameSourceKind) : AndroidViewModel(app) {
    private val container = (app as VolumetraApp).container
    private val analysisExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "volumetra-pipeline") }
    private val analysisDispatcher = analysisExecutor.asCoroutineDispatcher()

    val imu = ImuGravitySensor(app)
    val synthetic: SyntheticFrameSource? = if (kind == FrameSourceKind.SYNTHETIC) SyntheticFrameSource() else null
    val arSource: ArCoreFrameSource? =
        if (kind == FrameSourceKind.ARCORE_DEPTH || kind == FrameSourceKind.ARCORE_PLANE) {
            ArCoreFrameSource(app, imu)
        } else {
            null
        }
    val cameraXSource: CameraXFrameSource? = if (kind == FrameSourceKind.CAMERAX) CameraXFrameSource(app, imu) else null
    private val source: FrameSource = synthetic ?: arSource ?: cameraXSource!!

    private val engineFactory: InferenceEngineFactory = synthetic?.let { demo ->
        InferenceEngineFactory { spec, forced ->
            FakeInferenceEngine(spec.copy(assetPath = "detector sintético (demo)"), forced ?: Accelerator.CPU) {
                demo.currentDetections
            }
        }
    } ?: container.engineFactory
    private val engines = EngineHolder(
        factory = engineFactory,
        specFor = container::specFor,
        modelAvailable = { spec: ModelSpec -> synthetic != null || container.modelAvailable(spec) }
    )
    private val timer = StageTimer(SystemNanoClock, AndroidTracer())
    private val governor = ThermalGovernor(SystemNanoClock, Build.VERSION.SDK_INT)
    private var hint: CpuHintSession = NoOpHintSession

    val pipeline = MeasurePipeline(
        engines = { tier -> engines.current(tier) },
        timer = timer,
        fps = FpsCounter(SystemNanoClock),
        governor = governor,
        clock = SystemNanoClock
    )
    val state: StateFlow<MeasureUiState> = pipeline.state

    private val _forced = MutableStateFlow<Accelerator?>(null)
    val forcedAccelerator: StateFlow<Accelerator?> = _forced.asStateFlow()

    private val _policy = MutableStateFlow(governor.decisions.value.policy)

    /** Current pipeline policy; the CameraX preview rebinds when the resolution changes. */
    val policy: StateFlow<PipelinePolicy> = _policy.asStateFlow()

    init {
        pipeline.setStatusProviders(modelStatus = { engines.status }, dropped = { source.droppedFrames })
        imu.start()
        synthetic?.start(viewModelScope)
        viewModelScope.launch {
            val tid = withContext(analysisDispatcher) { Process.myTid() }
            val tids = listOfNotNull(tid, arSource?.glThreadId?.takeIf { it > 0 }).toIntArray()
            hint = container.hintSessions.create(tids, NANOS_PER_SECOND / _policy.value.targetFps)
            pipeline.launch(source.frames, viewModelScope, analysisDispatcher)
        }
        viewModelScope.launch {
            container.thermalMonitor.readings.collect { reading ->
                val decision = withContext(analysisDispatcher) { pipeline.onThermalReading(reading) }
                _policy.value = decision.policy
                arSource?.minFrameIntervalNanos = NANOS_PER_SECOND / decision.policy.targetFps
            }
        }
    }

    fun forceAccelerator(accelerator: Accelerator?) {
        _forced.value = accelerator
        viewModelScope.launch(analysisDispatcher) { engines.forcedAccelerator = accelerator }
    }

    fun save(onSaved: (String) -> Unit) {
        val s = state.value
        val d = s.dimensions ?: return
        viewModelScope.launch {
            val id = UUID.randomUUID().toString()
            val photo = snapshotPhoto(id)
            container.historyStore.add(
                MeasurementRecord(
                    id = id,
                    timestampMs = System.currentTimeMillis(),
                    lengthCm = d.lengthCm,
                    widthCm = d.widthCm,
                    heightCm = d.heightCm,
                    volumetricKg = s.volumetricKg ?: 0.0,
                    divisor = s.divisor,
                    mode = modeOf(s),
                    accelerator = s.perf.accelerator,
                    thermalStatus = s.perf.thermal?.status?.name,
                    photoPath = photo?.absolutePath
                )
            )
            onSaved(id)
        }
    }

    /** JPEG of the last analyzed frame, upright. The pixel copy runs on the pipeline thread (it owns the buffer). */
    private suspend fun snapshotPhoto(id: String): File? {
        val (rgb, rotation) = withContext(analysisDispatcher) {
            pipeline.lastRgb?.let { RgbImage(it.width, it.height, it.argb.copyOf()) } to pipeline.lastRotationDegrees
        }
        if (rgb == null) return null
        return withContext(Dispatchers.IO) { writeJpeg(id, rgb, rotation) }
    }

    private fun writeJpeg(id: String, rgb: RgbImage, rotation: Int): File {
        val bitmap = Bitmap.createBitmap(rgb.argb, rgb.width, rgb.height, Bitmap.Config.ARGB_8888)
        val upright = if (rotation == 0) {
            bitmap
        } else {
            val m = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
        }
        return File(container.photosDir, "$id.jpg").also { f ->
            f.outputStream().use { upright.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        }
    }

    private fun modeOf(s: MeasureUiState): MeasureMode = when {
        kind == FrameSourceKind.SYNTHETIC -> MeasureMode.DEMO
        kind == FrameSourceKind.CAMERAX -> MeasureMode.REFERENCE_CARD
        s.manual || kind == FrameSourceKind.ARCORE_PLANE -> MeasureMode.AR_PLANE
        else -> MeasureMode.AR_DEPTH
    }

    fun sessionCsv(): String = pipeline.sessionCsv()

    override fun onCleared() {
        imu.stop()
        arSource?.close()
        cameraXSource?.shutdown()
        hint.close()
        analysisExecutor.execute { engines.close() }
        analysisExecutor.shutdown()
    }

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000L
        const val JPEG_QUALITY = 85
    }
}
