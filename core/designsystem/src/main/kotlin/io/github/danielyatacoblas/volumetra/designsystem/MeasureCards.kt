package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

/**
 * Animated number (tabular), e.g. a dimension that settles while the stabilizer converges.
 * With reduced motion the value jumps straight to [target].
 */
@Composable
fun animatedValue(target: Double, durationMs: Int = 350): Double {
    val spec: AnimationSpec<Float> = if (LocalReducedMotion.current) snap() else tween(durationMs)
    val v by animateFloatAsState(target.toFloat(), animationSpec = spec, label = "value")
    return v.toDouble()
}

/**
 * Big result: L × W × H headline plus the lime volume / volumetric-weight chip.
 * Accessibility services read it as one item, built from the target values (not the
 * animated ones): "40.0 by 30.2 by 20.1 centimetres, 4.86 kilograms volumetric".
 */
@Composable
fun VolumeChip(
    lengthCm: Double,
    widthCm: Double,
    heightCm: Double,
    volumeCm3: Double,
    volumetricKg: Double?,
    modifier: Modifier = Modifier
) {
    val l = animatedValue(lengthCm)
    val w = animatedValue(widthCm)
    val h = animatedValue(heightCm)
    val locale = currentLocale()
    val description = readoutDescription(lengthCm, widthCm, heightCm, volumetricKg)
    Column(
        modifier.semantics(mergeDescendants = true) { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(VSpace.s)
    ) {
        // One text, so a large font wraps the line instead of pushing the unit out of view.
        val unitStyle = MaterialTheme.typography.titleMedium
        val unitSpan = SpanStyle(
            fontSize = unitStyle.fontSize,
            fontFamily = unitStyle.fontFamily,
            color = VolumetraTheme.colors.textSecondary
        )
        Text(
            buildAnnotatedString {
                append(VFormat.dims(l, w, h, locale))
                withStyle(unitSpan) {
                    append(" cm")
                }
            },
            style = NumberStyle.copy(fontSize = 30.sp, lineHeight = 34.sp),
            color = VolumetraTheme.colors.textPrimary
        )
        FlowRow(
            Modifier.background(
                VolumetraTheme.colors.accentFill,
                RoundedCornerShape(VRadius.m)
            ).padding(horizontal = VSpace.l, vertical = VSpace.m),
            horizontalArrangement = Arrangement.spacedBy(VSpace.xl),
            verticalArrangement = Arrangement.spacedBy(VSpace.s)
        ) {
            val overlineColor = VolumetraTheme.colors.onAccentFill.copy(alpha = 0.7f)
            Column {
                Overline(stringResource(R.string.ds_volume), color = overlineColor)
                Text(
                    VFormat.volume(volumeCm3, locale),
                    style = NumberStyle.copy(fontSize = 22.sp),
                    color = VolumetraTheme.colors.onAccentFill
                )
            }
            if (volumetricKg != null) {
                Column {
                    Overline(stringResource(R.string.ds_volumetric_weight), color = overlineColor)
                    Text(
                        VFormat.kg(animatedValue(volumetricKg), locale),
                        style = NumberStyle.copy(fontSize = 22.sp),
                        color = VolumetraTheme.colors.onAccentFill
                    )
                }
            }
        }
    }
}

/** Localized spoken readout, see [ReadoutDescription]. */
@Composable
fun readoutDescription(lengthCm: Double, widthCm: Double, heightCm: Double, volumetricKg: Double?): String =
    ReadoutDescription.of(
        lengthCm,
        widthCm,
        heightCm,
        volumetricKg,
        currentLocale(),
        withWeight = stringResource(R.string.ds_readout),
        withoutWeight = stringResource(R.string.ds_readout_no_weight)
    )

/** Label + value pair used in tickets and summaries; read as one item ("Length, 40.0 cm"). */
@Composable
fun MetricRow(label: String, value: String, modifier: Modifier = Modifier, emphasize: Boolean = false) {
    Row(modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = VolumetraTheme.colors.textSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = if (emphasize) NumberStyle.copy(fontSize = 18.sp) else NumberStyle.copy(fontSize = 15.sp),
            color = if (emphasize) VolumetraTheme.colors.accent else VolumetraTheme.colors.textPrimary
        )
    }
}
