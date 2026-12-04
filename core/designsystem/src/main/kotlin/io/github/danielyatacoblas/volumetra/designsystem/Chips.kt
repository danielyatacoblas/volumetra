package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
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
            .background(VolumetraTheme.colors.glass, RoundedCornerShape(VRadius.chip))
            .border(1.dp, VolumetraTheme.colors.line, RoundedCornerShape(VRadius.chip))
            .padding(horizontal = VSpace.m, vertical = VSpace.s - 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VSpace.s)
    ) {
        Box(Modifier.size(7.dp).background(dot, CircleShape))
        Text(text, color = VolumetraTheme.colors.textPrimary, style = MaterialTheme.typography.labelMedium)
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
            .background(VolumetraTheme.colors.surfaceVariant, RoundedCornerShape(VRadius.chip))
            .selectableGroup()
            .padding(VSpace.xxs + 1.dp),
        horizontalArrangement = Arrangement.spacedBy(VSpace.xxs)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val bg by animateColorAsState(
                if (isSelected) VolumetraTheme.colors.accentFill else Color.Transparent,
                label = "seg-bg"
            )
            val fg by animateColorAsState(
                if (isSelected) VolumetraTheme.colors.onAccentFill else VolumetraTheme.colors.textSecondary,
                label = "seg-fg"
            )
            Text(
                label(option),
                color = fg,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .background(bg, RoundedCornerShape(VRadius.chip))
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(option) }
                    .padding(horizontal = VSpace.m, vertical = VSpace.xs + 2.dp)
            )
        }
    }
}

/** Small overline label ("VOLUME", "VOLUMETRIC WEIGHT"), upper-cased for the current locale. */
@Composable
fun Overline(text: String, modifier: Modifier = Modifier, color: Color = VolumetraTheme.colors.textSecondary) {
    Text(
        text.uppercase(currentLocale()),
        color = color,
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier
    )
}
