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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.danielyatacoblas.volumetra.designsystem.GhostButton
import io.github.danielyatacoblas.volumetra.designsystem.GlassPanel
import io.github.danielyatacoblas.volumetra.designsystem.HudChip
import io.github.danielyatacoblas.volumetra.designsystem.IsoBoxIllustration
import io.github.danielyatacoblas.volumetra.designsystem.PrimaryButton
import io.github.danielyatacoblas.volumetra.designsystem.SegmentedChips
import io.github.danielyatacoblas.volumetra.designsystem.StatusPill
import io.github.danielyatacoblas.volumetra.designsystem.VFormat
import io.github.danielyatacoblas.volumetra.designsystem.VSpace
import io.github.danielyatacoblas.volumetra.designsystem.VolumeChip
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraDarkSurface
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme
import io.github.danielyatacoblas.volumetra.feature.debugoverlay.DebugOverlay
import io.github.danielyatacoblas.volumetra.feature.measure.Guidance
import io.github.danielyatacoblas.volumetra.feature.measure.ManualCornerSolver
import io.github.danielyatacoblas.volumetra.feature.measure.MeasureUiState
import io.github.danielyatacoblas.volumetra.feature.measure.ReferenceFlow
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import io.github.danielyatacoblas.volumetra.inference.Accelerator
import io.github.danielyatacoblas.volumetra.perf.GovernorMode
import io.github.danielyatacoblas.volumetra.spatial.BoxDimensions
import io.github.danielyatacoblas.volumetra.spatial.Vec2
import java.util.Locale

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

                TapMode.AR_CORNERS ->
                    "Toca esquina ${taps.size + 1} de ${ManualCornerSolver.TAPS_NEEDED}" +
                        if (taps.size == ManualCornerSolver.TAPS_NEEDED - 1) " · arista superior" else " · base"

                TapMode.REFERENCE -> referenceStep.prompt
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
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        HudChip(modeLabel(state.kind), dot = VolumetraTheme.colors.accent, modifier = Modifier.testTag("mode-chip"))
        Spacer(Modifier.weight(1f))
        val mode = state.governor?.mode ?: GovernorMode.NORMAL
        val (label, color) = when (mode) {
            GovernorMode.NORMAL -> "Normal" to VolumetraTheme.colors.accent
            GovernorMode.SAVER -> "Ahorro" to VolumetraTheme.colors.amber
            GovernorMode.CRITICAL -> "Crítico" to VolumetraTheme.colors.red
        }
        val acc = state.perf.accelerator ?: "—"
        val fps = String.format(Locale.ROOT, "%.0f fps", state.perf.fps)
        HudChip(
            "$label · $acc · $fps",
            dot = color,
            modifier = Modifier.testTag("thermal-chip").clickable(onClick = onToggleDebug)
        )
    }
    val reductions = state.governor?.reductions.orEmpty()
    if (reductions.isNotEmpty()) {
        Text(
            "Bajó: " + reductions.joinToString(" · "),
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
                state.guidance == Guidance.READY -> state.guidance.message to VolumetraTheme.colors.accent
                state.guidance == Guidance.THERMAL_PAUSE -> state.guidance.message to VolumetraTheme.colors.red
                else -> state.guidance.message to VolumetraTheme.colors.amber
            }
            StatusPill(text, color, Modifier.testTag("guidance"))
            val d = state.dimensions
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
                                "Apunta a una caja",
                                style = MaterialTheme.typography.titleMedium,
                                color = VolumetraTheme.colors.textPrimary
                            )
                            Text(
                                "Incluye un poco de suelo alrededor",
                                style = MaterialTheme.typography.bodySmall,
                                color = VolumetraTheme.colors.textSecondary
                            )
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                SegmentedChips(DIVISORS, state.divisor, VFormat::divisor, actions::onDivisorChange)
                Spacer(Modifier.weight(1f))
                val confidence = if (state.dimensions != null) {
                    String.format(Locale.ROOT, "%.0f %% conf.", state.confidence * PERCENT)
                } else {
                    ""
                }
                Text(
                    confidence,
                    style = MaterialTheme.typography.labelSmall,
                    color = VolumetraTheme.colors.textSecondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(VSpace.s)) {
                PrimaryButton("Guardar", actions::onSave, Modifier.weight(1f), enabled = state.dimensions != null)
                GhostButton(if (manualActive) "Cancelar" else "Ajustar", onManual)
                GhostButton(if (state.frozen) "Reanudar" else "Congelar", onFreeze)
            }
        }
    }
}

private fun modeLabel(kind: FrameSourceKind?): String = when (kind) {
    FrameSourceKind.ARCORE_DEPTH -> "AR · Depth"
    FrameSourceKind.ARCORE_PLANE -> "AR · Plano"
    FrameSourceKind.CAMERAX -> "Cámara · Tarjeta ID-1"
    FrameSourceKind.SYNTHETIC -> "Demo"
    null -> "Iniciando"
}

private const val PERCENT = 100.0
