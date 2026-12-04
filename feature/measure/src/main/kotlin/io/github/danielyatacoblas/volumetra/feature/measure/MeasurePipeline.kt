package io.github.danielyatacoblas.volumetra.feature.measure

import io.github.danielyatacoblas.volumetra.frames.CameraFrame
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import io.github.danielyatacoblas.volumetra.imaging.ModelInputPreprocessor
import io.github.danielyatacoblas.volumetra.imaging.RgbImage
import io.github.danielyatacoblas.volumetra.imaging.YuvToRgb
import io.github.danielyatacoblas.volumetra.inference.Detection
import io.github.danielyatacoblas.volumetra.inference.DetectionSelector
import io.github.danielyatacoblas.volumetra.inference.InferenceEngine
import io.github.danielyatacoblas.volumetra.inference.ModelStatus
import io.github.danielyatacoblas.volumetra.perf.AnalysisResolution
import io.github.danielyatacoblas.volumetra.perf.CpuHintSession
import io.github.danielyatacoblas.volumetra.perf.FpsCounter
import io.github.danielyatacoblas.volumetra.perf.GovernorDecision
import io.github.danielyatacoblas.volumetra.perf.ModelTier
import io.github.danielyatacoblas.volumetra.perf.NanoClock
import io.github.danielyatacoblas.volumetra.perf.NoOpHintSession
import io.github.danielyatacoblas.volumetra.perf.PerfSessionSample
import io.github.danielyatacoblas.volumetra.perf.PerfSnapshot
import io.github.danielyatacoblas.volumetra.perf.SessionRecorder
import io.github.danielyatacoblas.volumetra.perf.Stage
import io.github.danielyatacoblas.volumetra.perf.StageTimer
import io.github.danielyatacoblas.volumetra.perf.ThermalGovernor
import io.github.danielyatacoblas.volumetra.perf.ThermalReading
import io.github.danielyatacoblas.volumetra.spatial.BoxDimensions
import io.github.danielyatacoblas.volumetra.spatial.BoxMeasurement
import io.github.danielyatacoblas.volumetra.spatial.BoxMeasurer
import io.github.danielyatacoblas.volumetra.spatial.CameraModel
import io.github.danielyatacoblas.volumetra.spatial.DepthMap
import io.github.danielyatacoblas.volumetra.spatial.Intrinsics
import io.github.danielyatacoblas.volumetra.spatial.MeasurementStabilizer
import io.github.danielyatacoblas.volumetra.spatial.PixelRect
import io.github.danielyatacoblas.volumetra.spatial.Plane
import io.github.danielyatacoblas.volumetra.spatial.PlaneFitter
import io.github.danielyatacoblas.volumetra.spatial.PointCloud
import io.github.danielyatacoblas.volumetra.spatial.Pose
import io.github.danielyatacoblas.volumetra.spatial.Vec2
import io.github.danielyatacoblas.volumetra.spatial.Vec3
import io.github.danielyatacoblas.volumetra.spatial.VolumetricWeight
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

/**
 * The frame pipeline: capture → YUV→RGB → pre-process → inference (every N frames) →
 * depth + geometry → [state].
 *
 * [process] is synchronous and single-threaded; [launch] runs it on one dedicated dispatcher
 * with `conflate()`, so a slow frame makes the next ones drop instead of queueing.
 * Every stage is timed and traced through [timer].
 */
class MeasurePipeline(
    private val engines: (ModelTier) -> InferenceEngine?,
    private val timer: StageTimer,
    private val fps: FpsCounter,
    private val governor: ThermalGovernor,
    private val clock: NanoClock,
    private val hint: CpuHintSession = NoOpHintSession,
    private val measurer: BoxMeasurer = BoxMeasurer(),
    // 2 % relative std per axis (~4 mm on a 20 cm side): raw depth is noisy, 1 % rarely settles.
    private val stabilizer: MeasurementStabilizer = MeasurementStabilizer(stableRelStd = STABLE_REL_STD),
    private val sessionRecorder: SessionRecorder = SessionRecorder()
) {
    private val _state = MutableStateFlow(MeasureUiState(governor = governor.decisions.value))
    val state: StateFlow<MeasureUiState> = _state.asStateFlow()

    private var frameIndex = 0L
    private var rgbBuffer: IntArray? = null
    private var preprocessor: ModelInputPreprocessor? = null
    private var lastDetection: Detection? = null
    private var lastDetectionFrame = -1L
    private var frozen = false
    private var sessionStartNanos = -1L
    private var modelStatusProvider: () -> ModelStatus = { ModelStatus.NotLoaded }
    private var droppedProvider: () -> Long = { 0L }

    /** Last RGB image converted for inference (for the history photo). Pipeline thread only. */
    @Volatile
    var lastRgb: RgbImage? = null
        private set

    @Volatile
    var lastRotationDegrees: Int = 0
        private set

    fun setDivisor(divisor: Int) {
        _state.update { s -> s.copy(divisor = divisor, volumetricKg = s.dimensions?.let { kg(it, divisor) }) }
    }

    fun setStatusProviders(modelStatus: () -> ModelStatus, dropped: () -> Long) {
        modelStatusProvider = modelStatus
        droppedProvider = dropped
    }

    /** Freezes (or unfreezes) the last measurement, e.g. before saving or adjusting. */
    fun setFrozen(value: Boolean) {
        frozen = value
        _state.update { it.copy(frozen = value, guidance = if (value) Guidance.FROZEN else it.guidance) }
    }

    /** Result from the manual corner / reference card flows. */
    fun setManualResult(dimensions: BoxDimensions) {
        frozen = true
        _state.update {
            it.copy(
                dimensions = dimensions,
                stable = true,
                manual = true,
                frozen = true,
                volumetricKg = kg(dimensions, it.divisor),
                guidance = Guidance.READY
            )
        }
    }

    fun reset() {
        frozen = false
        stabilizer.reset()
        lastDetection = null
        _state.update {
            it.copy(dimensions = null, stable = false, manual = false, frozen = false, overlay = null)
        }
    }

    fun onThermalReading(reading: ThermalReading): GovernorDecision {
        val decision = governor.onReading(reading)
        if (decision.policy.preferPowerEfficiency) hint.setPreferPowerEfficiency(true)
        hint.updateTargetWorkDuration(NANOS_PER_SECOND / decision.policy.targetFps)
        val now = clock.nanos()
        if (sessionStartNanos < 0) sessionStartNanos = now
        val infer = timer.stats(Stage.INFER)
        sessionRecorder.add(
            PerfSessionSample(
                elapsedMs = (now - sessionStartNanos) / NANOS_PER_MS,
                thermalStatus = reading.status,
                headroom10s = reading.headroom10s,
                mode = decision.mode,
                inputSize = decision.policy.inputSize,
                inferEveryNFrames = decision.policy.inferEveryNFrames,
                targetFps = decision.policy.targetFps,
                fps = fps.fps(),
                inferP50Ms = infer.p50Ms,
                inferP95Ms = infer.p95Ms,
                accelerator = _state.value.perf.accelerator
            )
        )
        _state.update { it.copy(governor = decision, perf = it.perf.copy(thermal = reading)) }
        return decision
    }

    fun sessionCsv(): String = sessionRecorder.toCsv()

    /** Collects [frames] on [dispatcher] (one thread), dropping frames while busy. */
    fun launch(frames: Flow<CameraFrame>, scope: CoroutineScope, dispatcher: CoroutineDispatcher): Job = frames
        .conflate()
        .onEach { process(it) }
        .flowOn(dispatcher)
        .launchIn(scope)

    /** Processes one frame and publishes the new state. */
    fun process(frame: CameraFrame): MeasureUiState {
        val start = clock.nanos()
        fps.tick()
        frameIndex++
        val decision = governor.decisions.value
        val policy = decision.policy
        val base = _state.value.copy(
            kind = frame.kind,
            governor = decision,
            modelStatus = modelStatusProvider(),
            droppedFrames = droppedProvider()
        )
        if (policy.paused || frozen) {
            val paused = base.copy(
                frozen = true,
                guidance = if (policy.paused) Guidance.THERMAL_PAUSE else Guidance.FROZEN,
                perf = snapshot(base, decision, null)
            )
            _state.value = paused
            return paused
        }

        val engine = engines(policy.modelTier)
        if (engine != null && frame.image != null && frameIndex % policy.inferEveryNFrames == 0L) {
            detect(frame, engine)
        }
        if (frameIndex - lastDetectionFrame > DETECTION_MAX_AGE_FRAMES) lastDetection = null

        val result = when (frame.kind) {
            FrameSourceKind.ARCORE_DEPTH, FrameSourceKind.SYNTHETIC -> measureDepth(frame, base, policy.resolution)

            FrameSourceKind.ARCORE_PLANE -> base.copy(
                guidance = if (frame.tracking) Guidance.TAP_CORNERS else Guidance.NO_TRACKING,
                geometry = geometryOf(frame, frame.groundPlane)
            )

            FrameSourceKind.CAMERAX -> base.copy(guidance = Guidance.REFERENCE_CARD)
        }
        val withPerf = result.copy(
            detection = lastDetection,
            perf = snapshot(result, decision, engine),
            attempts = engine?.attempts ?: result.attempts
        )
        _state.value = withPerf
        hint.reportActualWorkDuration(clock.nanos() - start)
        return withPerf
    }

    private fun detect(frame: CameraFrame, engine: InferenceEngine) {
        val image = frame.image ?: return
        val pixels = image.width * image.height
        val buffer = rgbBuffer?.takeIf { it.size == pixels } ?: IntArray(pixels).also { rgbBuffer = it }
        val rgb = timer.measure(Stage.YUV) {
            YuvToRgb.convert(image, buffer)
            RgbImage(image.width, image.height, buffer)
        }
        lastRgb = rgb
        lastRotationDegrees = frame.rotationDegrees
        val size = engine.spec.inputSize
        val pre = preprocessor?.takeIf { it.inputSize == size && it.format == engine.spec.format }
            ?: ModelInputPreprocessor(size, engine.spec.format).also { preprocessor = it }
        val input = timer.measure(Stage.PRE) { pre.process(rgb) }
        val detections = timer.measure(Stage.INFER) { engine.detect(input) }
        val target = timer.measure(Stage.POST) { DetectionSelector.pickTarget(detections) }
        if (target != null) {
            lastDetection = target
            lastDetectionFrame = frameIndex
        }
    }

    private fun measureDepth(frame: CameraFrame, base: MeasureUiState, resolution: AnalysisResolution): MeasureUiState {
        val depth = frame.depth
        val pose = frame.cameraToWorld
        val dk = frame.depthIntrinsics
        if (!frame.tracking || pose == null || depth == null || dk == null) {
            return base.copy(guidance = Guidance.NO_TRACKING)
        }
        return timer.measure(Stage.DEPTH) { measureFromDepth(frame, base, depth, dk, pose, resolution) }
    }

    private fun measureFromDepth(
        frame: CameraFrame,
        base: MeasureUiState,
        depth: DepthMap,
        dk: Intrinsics,
        pose: Pose,
        resolution: AnalysisResolution
    ): MeasureUiState {
        val stride = if (resolution == AnalysisResolution.HIGH) 2 else 3
        val ground = frame.groundPlane ?: fitGround(depth, dk, pose)
            ?: return base.copy(guidance = Guidance.NO_GROUND)
        val roi = roiFor(depth)
        val seed = seedPoint(depth, dk, pose, roi)
        val distance = seed?.let { (it - pose.translation).norm() }
        if (distance != null && distance > MAX_DISTANCE_M) return base.copy(guidance = Guidance.TOO_FAR)
        if (distance != null && distance < MIN_DISTANCE_M) return base.copy(guidance = Guidance.TOO_CLOSE)
        val points = PointCloud.fromDepth(depth, dk, pose, roi, stride = stride, minConfidence = MIN_CONFIDENCE)
        val measurement = measurer.measure(points, ground, seed)
            ?: return base.copy(guidance = Guidance.NO_BOX, geometry = geometryOf(frame, ground), overlay = null)
        val stabilized = stabilizer.add(measurement.dimensions)
        return base.copy(
            dimensions = stabilized.dimensions,
            stable = stabilized.isStable,
            confidence = measurement.confidence,
            volumetricKg = kg(stabilized.dimensions, base.divisor),
            guidance = if (stabilized.isStable) Guidance.READY else Guidance.HOLD_STILL,
            overlay = overlayFor(frame, measurement),
            geometry = geometryOf(frame, ground),
            manual = false
        )
    }

    private fun fitGround(depth: DepthMap, dk: Intrinsics, pose: Pose): Plane? {
        val all = PointCloud.fromDepth(depth, dk, pose, null, stride = GROUND_STRIDE, minConfidence = MIN_CONFIDENCE)
        return PlaneFitter.fitGround(all)?.plane
    }

    /** Detection box (expanded so the floor around the box is included) or the central reticle. */
    private fun roiFor(depth: DepthMap): PixelRect {
        val det = lastDetection
        val w = depth.width
        val h = depth.height
        if (det == null) {
            return PixelRect.centered(w / 2, h / 2, (w * RETICLE_HALF).toInt(), (h * RETICLE_HALF).toInt())
        }
        val b = det.box
        val padX = (b.right - b.left) * ROI_PADDING
        val padY = (b.bottom - b.top) * ROI_PADDING
        return PixelRect(
            ((b.left - padX) * w).toInt(),
            ((b.top - padY) * h).toInt(),
            ((b.right + padX) * w).toInt(),
            ((b.bottom + padY) * h).toInt()
        ).clampTo(w, h)
    }

    private fun seedPoint(depth: DepthMap, dk: Intrinsics, pose: Pose, roi: PixelRect): Vec3? {
        val cx = (roi.left + roi.right) / 2
        val cy = (roi.top + roi.bottom) / 2
        var best: Vec3? = null
        // Nearest valid depth around the ROI center.
        for (r in 0..SEED_SEARCH_RADIUS) {
            for (dy in -r..r) {
                for (dx in -r..r) {
                    val x = cx + dx
                    val y = cy + dy
                    if (x !in 0 until depth.width || y !in 0 until depth.height) continue
                    val mm = depth.depthMmAt(x, y)
                    if (mm <= 0) continue
                    val local = CameraModel.unproject(x + 0.5, y + 0.5, mm / MM_PER_M, dk)
                    best = pose.transformPoint(local)
                    break
                }
                if (best != null) break
            }
            if (best != null) break
        }
        return best
    }

    private fun overlayFor(frame: CameraFrame, m: BoxMeasurement): OverlayGeometry? {
        val pose = frame.cameraToWorld ?: return null
        val k = frame.imageIntrinsics ?: return null
        val worldToCamera = pose.inverse()
        fun toView(p: Vec3): Vec2? {
            val px = CameraModel.project(worldToCamera.transformPoint(p), k) ?: return null
            val (x, y) = frame.imageToView.map(px.x / k.width, px.y / k.height)
            return Vec2(x, y)
        }
        val bottom = m.footprint.mapNotNull(::toView)
        val top = m.topCorners.mapNotNull(::toView)
        if (bottom.size != CORNERS || top.size != CORNERS) return null
        val detection = lastDetection?.box?.let { b ->
            listOf(
                b.left.toDouble() to b.top.toDouble(),
                b.right.toDouble() to b.top.toDouble(),
                b.right.toDouble() to b.bottom.toDouble(),
                b.left.toDouble() to b.bottom.toDouble()
            ).map { (x, y) ->
                val (vx, vy) = frame.imageToView.map(x, y)
                Vec2(vx, vy)
            }
        }
        val f = m.footprint
        val firstIsLength = (f[1] - f[0]).norm() >= (f[2] - f[1]).norm()
        return OverlayGeometry(bottom, top, detection, firstIsLength)
    }

    private fun geometryOf(frame: CameraFrame, ground: Plane?): FrameGeometry? {
        val pose = frame.cameraToWorld ?: return null
        val k = frame.imageIntrinsics ?: return null
        val g = ground ?: return null
        return FrameGeometry(pose, k, g, frame.imageToView)
    }

    private fun snapshot(state: MeasureUiState, decision: GovernorDecision, engine: InferenceEngine?) = PerfSnapshot(
        fps = fps.fps(),
        stages = timer.snapshot(),
        accelerator = engine?.activeAccelerator?.name ?: state.perf.accelerator,
        thermal = state.perf.thermal,
        mode = decision.mode,
        reductions = decision.reductions
    )

    private fun kg(d: BoxDimensions, divisor: Int) = VolumetricWeight.kg(d, divisor)

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000L
        const val STABLE_REL_STD = 0.02
        const val NANOS_PER_MS = 1_000_000L
        const val MM_PER_M = 1000.0
        const val DETECTION_MAX_AGE_FRAMES = 30
        const val RETICLE_HALF = 0.3
        const val ROI_PADDING = 0.25f
        const val SEED_SEARCH_RADIUS = 6
        const val GROUND_STRIDE = 4
        const val MIN_CONFIDENCE = 40
        const val MAX_DISTANCE_M = 2.5
        const val MIN_DISTANCE_M = 0.25
        const val CORNERS = 4
    }
}
