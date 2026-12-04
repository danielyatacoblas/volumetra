package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Small rounded status label. */
@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(VRadius.chip))
            .padding(horizontal = VSpace.s, vertical = VSpace.xxs + 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VSpace.xs + 2.dp)
    ) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
        Text(text, color = color, style = MaterialTheme.typography.labelSmall)
    }
}

/** Discreet HUD readout: colored dot + monospace-ish text, on glass. */
@Composable
fun HudChip(text: String, dot: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(VColors.Glass, RoundedCornerShape(VRadius.chip))
            .border(1.dp, VColors.Line, RoundedCornerShape(VRadius.chip))
            .padding(horizontal = VSpace.m, vertical = VSpace.s - 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VSpace.s)
    ) {
        Box(Modifier.size(7.dp).background(dot, CircleShape))
        Text(text, color = VColors.TextPrimary, style = MaterialTheme.typography.labelMedium)
    }
}

/** Single-choice segmented chips (e.g. divisors). */
@Composable
fun <T> SegmentedChips(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .background(VColors.Graphite3, RoundedCornerShape(VRadius.chip))
            .padding(VSpace.xxs + 1.dp),
        horizontalArrangement = Arrangement.spacedBy(VSpace.xxs)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val bg by animateColorAsState(if (isSelected) VColors.Lime else Color.Transparent, label = "seg-bg")
            val fg by animateColorAsState(if (isSelected) VColors.OnLime else VColors.TextSecondary, label = "seg-fg")
            Text(
                label(option),
                color = fg,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .background(bg, RoundedCornerShape(VRadius.chip))
                    .clickable { onSelect(option) }
                    .padding(horizontal = VSpace.m, vertical = VSpace.xs + 2.dp)
            )
        }
    }
}

/** Small overline label ("VOLUMEN", "PESO VOL."). */
@Composable
fun Overline(text: String, modifier: Modifier = Modifier, color: Color = VColors.TextSecondary) {
    Text(text.uppercase(), color = color, style = MaterialTheme.typography.labelSmall, modifier = modifier)
}
