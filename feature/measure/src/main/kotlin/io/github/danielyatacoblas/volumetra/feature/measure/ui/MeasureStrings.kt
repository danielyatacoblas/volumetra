package io.github.danielyatacoblas.volumetra.feature.measure.ui

import androidx.annotation.StringRes
import io.github.danielyatacoblas.volumetra.feature.measure.Guidance
import io.github.danielyatacoblas.volumetra.feature.measure.R
import io.github.danielyatacoblas.volumetra.feature.measure.ReferenceFlow
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import io.github.danielyatacoblas.volumetra.perf.GovernorMode

/** String resource for each guidance hint. */
@StringRes
internal fun Guidance.textRes(): Int = when (this) {
    Guidance.STARTING -> R.string.measure_guidance_starting
    Guidance.NO_TRACKING -> R.string.measure_guidance_no_tracking
    Guidance.NO_GROUND -> R.string.measure_guidance_no_ground
    Guidance.NO_BOX -> R.string.measure_guidance_no_box
    Guidance.TOO_FAR -> R.string.measure_guidance_too_far
    Guidance.TOO_CLOSE -> R.string.measure_guidance_too_close
    Guidance.HOLD_STILL -> R.string.measure_guidance_hold_still
    Guidance.READY -> R.string.measure_guidance_ready
    Guidance.TAP_CORNERS -> R.string.measure_guidance_tap_corners
    Guidance.REFERENCE_CARD -> R.string.measure_guidance_reference_card
    Guidance.THERMAL_PAUSE -> R.string.measure_guidance_thermal_pause
    Guidance.FROZEN -> R.string.measure_guidance_frozen
}

/** String resource for each step of the ID-1 card flow. */
@StringRes
internal fun ReferenceFlow.Step.promptRes(): Int = when (this) {
    ReferenceFlow.Step.TOP_CARD -> R.string.measure_reference_top_card
    ReferenceFlow.Step.TOP_FACE -> R.string.measure_reference_top_face
    ReferenceFlow.Step.SIDE_CARD -> R.string.measure_reference_side_card
    ReferenceFlow.Step.SIDE_FACE -> R.string.measure_reference_side_face
    ReferenceFlow.Step.DONE -> R.string.measure_reference_done
    ReferenceFlow.Step.FAILED -> R.string.measure_reference_failed
}

/** HUD label for the frame source; null while the camera starts. */
@StringRes
internal fun modeLabelRes(kind: FrameSourceKind?): Int = when (kind) {
    FrameSourceKind.ARCORE_DEPTH -> R.string.measure_mode_ar_depth
    FrameSourceKind.ARCORE_PLANE -> R.string.measure_mode_ar_plane
    FrameSourceKind.CAMERAX -> R.string.measure_mode_camera_card
    FrameSourceKind.SYNTHETIC -> R.string.measure_mode_demo
    null -> R.string.measure_mode_starting
}

@StringRes
internal fun GovernorMode.labelRes(): Int = when (this) {
    GovernorMode.NORMAL -> R.string.measure_governor_normal
    GovernorMode.SAVER -> R.string.measure_governor_saver
    GovernorMode.CRITICAL -> R.string.measure_governor_critical
}
