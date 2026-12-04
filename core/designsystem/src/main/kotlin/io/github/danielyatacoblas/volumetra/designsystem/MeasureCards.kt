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
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VSpace.s)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                VFormat.dims(l, w, h),
                style = NumberStyle.copy(fontSize = 30.sp, lineHeight = 32.sp),
                color = VColors.TextPrimary
            )
            Text(
                " cm",
                style = MaterialTheme.typography.titleMedium,
                color = VColors.TextSecondary,
                modifier = Modifier.padding(bottom = VSpace.xxs)
            )
        }
        Row(
            Modifier.background(
                VColors.Lime,
                RoundedCornerShape(VRadius.m)
            ).padding(horizontal = VSpace.l, vertical = VSpace.m),
            horizontalArrangement = Arrangement.spacedBy(VSpace.xl)
        ) {
            Column {
                Overline("Volumen", color = VColors.OnLime.copy(alpha = 0.7f))
                Text(VFormat.volume(volumeCm3), style = NumberStyle.copy(fontSize = 22.sp), color = VColors.OnLime)
            }
            if (volumetricKg != null) {
                Column {
                    Overline("Peso volumétrico", color = VColors.OnLime.copy(alpha = 0.7f))
                    Text(
                        VFormat.kg(animatedValue(volumetricKg)),
                        style = NumberStyle.copy(fontSize = 22.sp),
                        color = VColors.OnLime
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
            color = VColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = if (emphasize) NumberStyle.copy(fontSize = 18.sp) else NumberStyle.copy(fontSize = 15.sp),
            color = if (emphasize) VColors.Lime else VColors.TextPrimary
        )
    }
}
