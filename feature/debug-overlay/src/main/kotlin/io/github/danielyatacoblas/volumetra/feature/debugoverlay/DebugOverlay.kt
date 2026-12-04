package io.github.danielyatacoblas.volumetra.feature.debugoverlay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import io.github.danielyatacoblas.volumetra.designsystem.GlassPanel
import io.github.danielyatacoblas.volumetra.designsystem.Overline
import io.github.danielyatacoblas.volumetra.designsystem.SegmentedChips
import io.github.danielyatacoblas.volumetra.designsystem.VRadius
import io.github.danielyatacoblas.volumetra.designsystem.VSpace
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme
import io.github.danielyatacoblas.volumetra.inference.Accelerator
import io.github.danielyatacoblas.volumetra.inference.Attempt
import io.github.danielyatacoblas.volumetra.inference.ModelStatus
import io.github.danielyatacoblas.volumetra.perf.PerfSnapshot

/**
 * Foldable debug HUD: FPS, p50/p95 per stage, active accelerator (the real one),
 * fallback attempts, thermal status + headroom, and a selector to force an accelerator.
 */
@Composable
fun DebugOverlay(
    perf: PerfSnapshot,
    attempts: List<Attempt>,
    modelStatus: ModelStatus?,
    droppedFrames: Long,
    forcedAccelerator: Accelerator?,
    onForceAccelerator: (Accelerator?) -> Unit,
    onExportSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mono =
        TextStyle(
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            color = VolumetraTheme.colors.textPrimary
        )
    GlassPanel(
        modifier.padding(top = VSpace.s).fillMaxWidth().testTag("debug-overlay"),
        radius = VRadius.m,
        strong = true
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VSpace.xs)) {
            Overline(stringResource(R.string.debug_title), color = VolumetraTheme.colors.accent)
            val strings = rememberDebugStrings()
            DebugFormat.lines(perf, attempts, modelStatus, droppedFrames, strings).forEach { Text(it, style = mono) }
            Row(Modifier.padding(top = VSpace.xs), verticalAlignment = Alignment.CenterVertically) {
                val options: List<Accelerator?> = listOf(null) + Accelerator.entries
                val auto = stringResource(R.string.debug_auto)
                SegmentedChips(options, forcedAccelerator, { it?.name ?: auto }, onForceAccelerator)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onExportSession) {
                    Text(stringResource(R.string.debug_export_csv), color = VolumetraTheme.colors.accent)
                }
            }
        }
    }
}
