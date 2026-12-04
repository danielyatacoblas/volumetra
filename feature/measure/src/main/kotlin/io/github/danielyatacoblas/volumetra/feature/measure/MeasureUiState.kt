package io.github.danielyatacoblas.volumetra.feature.measure

import io.github.danielyatacoblas.volumetra.frames.Affine2D
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import io.github.danielyatacoblas.volumetra.inference.Attempt
import io.github.danielyatacoblas.volumetra.inference.Detection
import io.github.danielyatacoblas.volumetra.inference.ModelStatus
import io.github.danielyatacoblas.volumetra.perf.GovernorDecision
import io.github.danielyatacoblas.volumetra.perf.PerfSnapshot
import io.github.danielyatacoblas.volumetra.spatial.BoxDimensions
import io.github.danielyatacoblas.volumetra.spatial.Intrinsics
import io.github.danielyatacoblas.volumetra.spatial.Plane
import io.github.danielyatacoblas.volumetra.spatial.Pose
import io.github.danielyatacoblas.volumetra.spatial.Vec2

/** On-screen hint. The UI maps each value to a localized string resource. */
enum class Guidance {
    STARTING,
    NO_TRACKING,
    NO_GROUND,
    NO_BOX,
    TOO_FAR,
    TOO_CLOSE,
    HOLD_STILL,
    READY,
    TAP_CORNERS,
    REFERENCE_CARD,
    THERMAL_PAUSE,
    FROZEN
}

/** Prism and detection projected into normalized VIEW coordinates (0..1), ready to draw. */
data class OverlayGeometry(
    val bottom: List<Vec2>,
    val top: List<Vec2>,
    val detection: List<Vec2>?,
    /** True when footprint edge 0→1 is the long side (where the "L" label goes). */
    val firstEdgeIsLength: Boolean = true
)

/** What a frozen frame needs for manual corner adjustment. */
data class FrameGeometry(
    val cameraToWorld: Pose,
    val imageIntrinsics: Intrinsics,
    val ground: Plane,
    val imageToView: Affine2D
)

/** Everything the measure screen shows. */
data class MeasureUiState(
    val kind: FrameSourceKind? = null,
    val dimensions: BoxDimensions? = null,
    val stable: Boolean = false,
    val volumetricKg: Double? = null,
    val divisor: Int = io.github.danielyatacoblas.volumetra.spatial.VolumetricWeight.DEFAULT_DIVISOR,
    val confidence: Double = 0.0,
    val detection: Detection? = null,
    val overlay: OverlayGeometry? = null,
    val guidance: Guidance = Guidance.STARTING,
    val perf: PerfSnapshot = PerfSnapshot.EMPTY,
    val governor: GovernorDecision? = null,
    val frozen: Boolean = false,
    val geometry: FrameGeometry? = null,
    val manual: Boolean = false,
    val modelStatus: ModelStatus = ModelStatus.NotLoaded,
    val attempts: List<Attempt> = emptyList(),
    val droppedFrames: Long = 0
)
