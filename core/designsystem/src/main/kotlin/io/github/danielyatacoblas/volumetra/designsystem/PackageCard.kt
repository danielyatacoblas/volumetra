package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One measured package in the history list. The whole card is one tappable item for
 * accessibility services; the thumbnail is decorative (the text already says what it is).
 */
@Composable
fun PackageCard(
    title: String,
    dims: String,
    volumetricKg: String,
    subtitle: String,
    status: String,
    statusColor: Color,
    thumbnail: ImageBitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(VRadius.m)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(VolumetraTheme.colors.surface)
            .border(1.dp, VolumetraTheme.colors.line, shape)
            .clickable(onClick = onClick)
            .padding(VSpace.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VSpace.m)
    ) {
        Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(VRadius.s)).background(VolumetraTheme.colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnail != null) {
                Image(
                    thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(72.dp)
                )
            } else {
                IsoBoxIllustration(Modifier.size(44.dp), progress = 1f, showLabels = false)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VSpace.xxs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    color = VolumetraTheme.colors.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(status, statusColor)
            }
            Text(dims, style = NumberStyle.copy(fontSize = 18.sp), color = VolumetraTheme.colors.textPrimary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(VSpace.s),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(volumetricKg, style = NumberStyle.copy(fontSize = 14.sp), color = VolumetraTheme.colors.accent)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VolumetraTheme.colors.textTertiary)
            }
        }
    }
}
