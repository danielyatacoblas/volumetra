package io.github.danielyatacoblas.volumetra.feature.measure.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.danielyatacoblas.volumetra.designsystem.GhostButton
import io.github.danielyatacoblas.volumetra.designsystem.GlassPanel
import io.github.danielyatacoblas.volumetra.designsystem.HudChip
import io.github.danielyatacoblas.volumetra.designsystem.IsoBoxIllustration
import io.github.danielyatacoblas.volumetra.designsystem.MinTouchTarget
import io.github.danielyatacoblas.volumetra.designsystem.PrimaryButton
import io.github.danielyatacoblas.volumetra.designsystem.SegmentedChips
import io.github.danielyatacoblas.volumetra.designsystem.StatusPill
import io.github.danielyatacoblas.volumetra.designsystem.VFormat
import io.github.danielyatacoblas.volumetra.designsystem.VSpace
import io.github.danielyatacoblas.volumetra.designsystem.VolumeChip
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraDarkSurface
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme
import io.github.danielyatacoblas.volumetra.designsystem.currentLocale
import io.github.danielyatacoblas.volumetra.designsystem.readoutDescription
import io.github.danielyatacoblas.volumetra.feature.debugoverlay.DebugOverlay
import io.github.danielyatacoblas.volumetra.feature.debugoverlay.rememberDebugStrings
import io.github.danielyatacoblas.volumetra.feature.measure.Guidance
import io.github.danielyatacoblas.volumetra.feature.measure.ManualCornerSolver
import io.github.danielyatacoblas.volumetra.feature.measure.MeasureUiState
import io.github.danielyatacoblas.volumetra.feature.measure.R
import io.github.danielyatacoblas.volumetra.feature.measure.ReferenceFlow
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import io.github.danielyatacoblas.volumetra.inference.Accelerator
import io.github.danielyatacoblas.volumetra.perf.GovernorMode
import io.github.danielyatacoblas.volumetra.spatial.BoxDimensions
import io.github.danielyatacoblas.volumetra.spatial.Vec2

/** Callbacks from the measure screen to its host. */
interface MeasureActions {
    fun onSave()
    fun onFreeze(frozen: Boolean)
    fun onReset()
    fun onManualResult(dimensions: BoxDimensions)
    fun onForceAccelerator(accelerator: Accelerator?)
    fun onExportSession()
    fun onDivisorChange(divisor: Int)
}

private enum class TapMode { NONE, AR_CORNERS, REFERENCE }

/** Common courier divisors (cm³/kg): 5000 (most couriers), 6000 (some air/road services), 4000. */
private val DIVISORS = listOf(4000, 5000, 6000)

/**
 * Camera-first measure screen: full-bleed preview, lime prism with dimension tags, a HUD
 * (mode, thermal state, accelerator, FPS) and a glass result panel with the volume chip.
 * Manual flows (AR corners, ID-1 reference card) run on taps.
 */
@Composable
fun MeasureScreen(
    state: MeasureUiState,
    forcedAccelerator: Accelerator?,
    actions: MeasureActions,
    preview: @Composable () -> Unit
) {
    // The camera view always uses the dark palette, whatever theme the user picked (ADR 0006).
    VolumetraDarkSurface { MeasureScreenContent(state, forcedAccelerator, actions, preview) }
}

@Composable
private fun MeasureScreenContent(
    state: MeasureUiState,
    forcedAccelerator: Accelerator?,
    actions: MeasureActions,
    preview: @Composable () -> Unit
) {
    var showDebug by remember { mutableStateOf(false) }
    var tapMode by remember { mutableStateOf(TapMode.NONE) }
    val taps = remember { mutableStateListOf<Vec2>() }
    val reference = remember { ReferenceFlow() }
    var referenceStep by remember { mutableStateOf(reference.step) }

    fun finishManual() {
        tapMode = TapMode.NONE
        taps.clear()
    }

    fun startManual() {
        taps.clear()
        reference.reset()
        referenceStep = reference.step
        actions.onFreeze(true)
        tapMode = if (state.kind == FrameSourceKind.CAMERAX) TapMode.REFERENCE else TapMode.AR_CORNERS
    }

    fun onTap(p: Vec2) {
        when (tapMode) {
            TapMode.NONE -> Unit

            TapMode.AR_CORNERS -> {
                taps += p
                val geometry = state.geometry
                if (taps.size == ManualCornerSolver.TAPS_NEEDED && geometry != null) {
                    ManualCornerSolver.solve(taps, geometry)?.let(actions::onManualResult)
                    finishManual()
                }
            }

            TapMode.REFERENCE -> {
                taps += p
                referenceStep = reference.tap(p)
                if (reference.currentPoints.isEmpty()) taps.clear()
                if (referenceStep == ReferenceFlow.Step.DONE) {
                    reference.result?.let(actions::onManualResult)
                    finishManual()
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(VolumetraTheme.colors.background)) {
        preview()
        // Readability scrims at top and bottom of the camera feed.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.45f),
                    0.18f to Color.Transparent,
                    0.62f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.6f)
                )
            )
        )
        MeasureOverlay(
            overlay = state.overlay.takeIf { tapMode == TapMode.NONE },
            dimensions = state.dimensions.takeIf { tapMode == TapMode.NONE },
            taps = taps,
            showReticle = tapMode == TapMode.NONE && state.kind != FrameSourceKind.CAMERAX && state.overlay == null,
            modifier = Modifier
                .testTag("measure-overlay")
                .pointerInput(tapMode) {
                    detectTapGestures { o -> onTap(Vec2(o.x.toDouble() / size.width, o.y.toDouble() / size.height)) }
                }
        )
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(VSpace.l)) {
            Hud(state, onToggleDebug = { showDebug = !showDebug })
            AnimatedVisibility(
                showDebug,
                enter = fadeIn() + slideInVertically(),
                exit =
                    fadeOut() + slideOutVertically()
            ) {
                DebugOverlay(
                    perf = state.perf,
                    attempts = state.attempts,
                    modelStatus = state.modelStatus,
                    droppedFrames = state.droppedFrames,
                    forcedAccelerator = forcedAccelerator,
                    onForceAccelerator = actions::onForceAccelerator,
                    onExportSession = actions::onExportSession
                )
            }
            Spacer(Modifier.weight(1f))
            val prompt = when (tapMode) {
                TapMode.NONE -> null

                TapMode.AR_CORNERS -> stringResource(
                    if (taps.size == ManualCornerSolver.TAPS_NEEDED - 1) {
                        R.string.measure_tap_corner_top
                    } else {
                        R.string.measure_tap_corner_base
                    },
                    taps.size + 1,
                    ManualCornerSolver.TAPS_NEEDED
                )

                TapMode.REFERENCE -> stringResource(referenceStep.promptRes())
            }
            ResultPanel(
                state = state,
                prompt = prompt,
                manualActive = tapMode != TapMode.NONE,
                onManual = { if (tapMode == TapMode.NONE) startManual() else finishManual() },
                onFreeze = {
                    finishManual()
                    if (state.frozen) actions.onReset() else actions.onFreeze(true)
                },
                actions = actions
            )
        }
    }
}

@Composable
private fun ColumnScope.Hud(state: MeasureUiState, onToggleDebug: () -> Unit) {
    // Wraps onto two lines when the text is large instead of overlapping.
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(VSpace.xs),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        HudChip(
            stringResource(modeLabelRes(state.kind)),
            dot = VolumetraTheme.colors.accent,
            modifier = Modifier.testTag("mode-chip")
        )
        val mode = state.governor?.mode ?: GovernorMode.NORMAL
        val color = when (mode) {
            GovernorMode.NORMAL -> VolumetraTheme.colors.accent
            GovernorMode.SAVER -> VolumetraTheme.colors.amber
            GovernorMode.CRITICAL -> VolumetraTheme.colors.red
        }
        val acc = state.perf.accelerator ?: "—"
        val fps = String.format(currentLocale(), "%.0f", state.perf.fps)
        // The chip is small; the clickable box around it gives a 48 dp touch target.
        Box(
            Modifier
                .testTag("thermal-chip")
                .heightIn(min = MinTouchTarget)
                .clickable(
                    onClickLabel = stringResource(R.string.measure_hud_open_debug),
                    role = Role.Button,
                    onClick = onToggleDebug
                ),
            contentAlignment = Alignment.Center
        ) {
            HudChip(
                stringResource(R.string.measure_hud_status, stringResource(mode.labelRes()), acc, fps),
                dot = color
            )
        }
    }
    val reductions = state.governor?.reductions.orEmpty()
    if (reductions.isNotEmpty()) {
        val strings = rememberDebugStrings()
        Text(
            strings.format(
                strings.reduced,
                reductions.joinToString(" · ") { strings.reductions.text(it, strings.locale) }
            ),
            style = MaterialTheme.typography.labelSmall,
            color = VolumetraTheme.colors.amber,
            modifier = Modifier.padding(top = VSpace.xs).align(Alignment.End)
        )
    }
}

@Composable
private fun ResultPanel(
    state: MeasureUiState,
    prompt: String?,
    manualActive: Boolean,
    onManual: () -> Unit,
    onFreeze: () -> Unit,
    actions: MeasureActions
) {
    GlassPanel(Modifier.fillMaxWidth().testTag("result-card"), strong = true) {
        Column(verticalArrangement = Arrangement.spacedBy(VSpace.m)) {
            val (text, color) = when {
                prompt != null -> prompt to VolumetraTheme.colors.accent

                state.guidance == Guidance.READY ->
                    stringResource(state.guidance.textRes()) to VolumetraTheme.colors.accent

                state.guidance == Guidance.THERMAL_PAUSE ->
                    stringResource(state.guidance.textRes()) to VolumetraTheme.colors.red

                else -> stringResource(state.guidance.textRes()) to VolumetraTheme.colors.amber
            }
            StatusPill(text, color, Modifier.testTag("guidance"))
            val d = state.dimensions
            StableAnnouncement(state)
            AnimatedContent(d != null, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "result") { has ->
                if (has && d != null) {
                    VolumeChip(d.lengthCm, d.widthCm, d.heightCm, d.volumeCm3, state.volumetricKg)
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(VSpace.m)
                    ) {
                        IsoBoxIllustration(Modifier.size(56.dp), progress = 1f, showLabels = false)
                        Column {
                            Text(
                                stringResource(R.string.measure_point_at_box),
                                style = MaterialTheme.typography.titleMedium,
                                color = VolumetraTheme.colors.textPrimary
                            )
                            Text(
                                stringResource(R.string.measure_include_floor),
                                style = MaterialTheme.typography.bodySmall,
                                color = VolumetraTheme.colors.textSecondary
                            )
                        }
                    }
                }
            }
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(VSpace.xs),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                SegmentedChips(DIVISORS, state.divisor, VFormat::divisor, actions::onDivisorChange)
                val confidence = if (state.dimensions != null) {
                    stringResource(R.string.measure_confidence, VFormat.percent(state.confidence, currentLocale()))
                } else {
                    ""
                }
                Text(
                    confidence,
                    style = MaterialTheme.typography.labelSmall,
                    color = VolumetraTheme.colors.textSecondary
                )
            }
            // Buttons wrap to a second line at large font sizes.
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VSpace.s),
                verticalArrangement = Arrangement.spacedBy(VSpace.s)
            ) {
                PrimaryButton(
                    stringResource(R.string.measure_save),
                    actions::onSave,
                    Modifier.weight(1f),
                    enabled = state.dimensions != null
                )
                GhostButton(
                    stringResource(if (manualActive) R.string.measure_cancel else R.string.measure_adjust),
                    onManual
                )
                GhostButton(
                    stringResource(if (state.frozen) R.string.measure_resume else R.string.measure_freeze),
                    onFreeze
                )
            }
        }
    }
}

/**
 * Polite live region that speaks the readout once, when the measurement becomes stable.
 * Its text changes only on that transition, so TalkBack does not read every frame.
 */
@Composable
private fun StableAnnouncement(state: MeasureUiState) {
    val d = state.dimensions
    val stableText = if (state.stable && d != null) {
        readoutDescription(d.lengthCm, d.widthCm, d.heightCm, state.volumetricKg)
    } else {
        null
    }
    val latest by rememberUpdatedState(stableText)
    var announced by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(stableText != null) {
        if (latest != null) announced = latest
    }
    Box(
        Modifier
            .size(1.dp)
            .testTag("stable-announcement")
            .semantics {
                liveRegion = LiveRegionMode.Polite
                announced?.let { contentDescription = it }
            }
    )
}
