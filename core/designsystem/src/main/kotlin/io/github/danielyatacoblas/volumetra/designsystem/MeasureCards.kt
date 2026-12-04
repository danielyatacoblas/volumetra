package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.sp

/** Animated number (tabular), e.g. a dimension that settles while the stabilizer converges. */
@Composable
fun animatedValue(target: Double, durationMs: Int = 350): Double {
    val v by animateFloatAsState(target.toFloat(), animationSpec = tween(durationMs), label = "value")
    return v.toDouble()
}

/**
 * Big result: L × W × H headline plus the lime volume / volumetric-weight chip.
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
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VSpace.s)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                VFormat.dims(l, w, h, locale),
                style = NumberStyle.copy(fontSize = 30.sp, lineHeight = 32.sp),
                color = VolumetraTheme.colors.textPrimary
            )
            Text(
                " cm",
                style = MaterialTheme.typography.titleMedium,
                color = VolumetraTheme.colors.textSecondary,
                modifier = Modifier.padding(bottom = VSpace.xxs)
            )
        }
        Row(
            Modifier.background(
                VolumetraTheme.colors.accentFill,
                RoundedCornerShape(VRadius.m)
            ).padding(horizontal = VSpace.l, vertical = VSpace.m),
            horizontalArrangement = Arrangement.spacedBy(VSpace.xl)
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

/** Label + value pair used in tickets and summaries. */
@Composable
fun MetricRow(label: String, value: String, modifier: Modifier = Modifier, emphasize: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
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
