package io.github.danielyatacoblas.volumetra.feature.history.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.danielyatacoblas.volumetra.designsystem.GhostButton
import io.github.danielyatacoblas.volumetra.designsystem.MetricRow
import io.github.danielyatacoblas.volumetra.designsystem.NumberStyle
import io.github.danielyatacoblas.volumetra.designsystem.Overline
import io.github.danielyatacoblas.volumetra.designsystem.PrimaryButton
import io.github.danielyatacoblas.volumetra.designsystem.StatusPill
import io.github.danielyatacoblas.volumetra.designsystem.TicketCard
import io.github.danielyatacoblas.volumetra.designsystem.VFormat
import io.github.danielyatacoblas.volumetra.designsystem.VRadius
import io.github.danielyatacoblas.volumetra.designsystem.VSpace
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme
import io.github.danielyatacoblas.volumetra.designsystem.currentLocale
import io.github.danielyatacoblas.volumetra.feature.history.R
import io.github.danielyatacoblas.volumetra.feature.history.data.TicketData
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Receipt-style summary of one package, ready to share or attach to a shipment. */
@Composable
fun TicketScreen(
    ticket: TicketData,
    exported: Boolean,
    onShare: () -> Unit,
    onSharePdf: () -> Unit,
    onNewMeasurement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val r = ticket.record
    val locale = currentLocale()
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(VSpace.l).testTag("ticket"),
        verticalArrangement = Arrangement.spacedBy(VSpace.l)
    ) {
        Overline(
            stringResource(R.string.ticket_overline),
            color = VolumetraTheme.colors.accent,
            modifier = Modifier.semantics { heading() }
        )
        TicketCard(
            top = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.ticket_brand),
                            style = MaterialTheme.typography.labelSmall,
                            color = VolumetraTheme.colors.accent
                        )
                        Text(
                            ticket.code,
                            style = NumberStyle.copy(fontSize = 20.sp),
                            color = VolumetraTheme.colors.textPrimary,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                    StatusPill(
                        stringResource(exportStatusRes(exported)),
                        if (exported) VolumetraTheme.colors.textSecondary else VolumetraTheme.colors.accent
                    )
                }
                Text(
                    stringResource(
                        R.string.ticket_date_mode,
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
                            .format(Date(r.timestampMs)),
                        stringResource(modeLabelRes(r.mode))
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = VolumetraTheme.colors.textSecondary,
                    modifier = Modifier.padding(top = VSpace.xxs, bottom = VSpace.m)
                )
                val photo = rememberPhoto(r.photoPath)
                if (photo != null) {
                    Image(
                        photo,
                        contentDescription = stringResource(R.string.ticket_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(VRadius.m))
                    )
                }
                Column(Modifier.padding(top = VSpace.m), verticalArrangement = Arrangement.spacedBy(VSpace.s)) {
                    MetricRow(
                        stringResource(R.string.ticket_length),
                        stringResource(R.string.history_value_cm, VFormat.cm(r.lengthCm, locale))
                    )
                    MetricRow(
                        stringResource(R.string.ticket_width),
                        stringResource(R.string.history_value_cm, VFormat.cm(r.widthCm, locale))
                    )
                    MetricRow(
                        stringResource(R.string.ticket_height),
                        stringResource(R.string.history_value_cm, VFormat.cm(r.heightCm, locale))
                    )
                    MetricRow(stringResource(R.string.ticket_volume), VFormat.volume(r.volumeCm3, locale))
                }
            },
            bottom = {
                Overline(stringResource(R.string.ticket_volumetric_weight), Modifier.semantics { heading() })
                Column(Modifier.padding(top = VSpace.s), verticalArrangement = Arrangement.spacedBy(VSpace.s)) {
                    ticket.volumetricByDivisor.forEach { (divisor, kg) ->
                        MetricRow(
                            stringResource(R.string.ticket_divisor, VFormat.divisor(divisor)),
                            VFormat.kg(kg, locale),
                            emphasize =
                                divisor == r.divisor
                        )
                    }
                }
                Text(
                    stringResource(R.string.ticket_billing_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = VolumetraTheme.colors.textTertiary,
                    modifier = Modifier.padding(top = VSpace.m)
                )
                r.accelerator?.let {
                    Text(
                        r.thermalStatus?.let { t -> stringResource(R.string.ticket_measured_on_device_thermal, it, t) }
                            ?: stringResource(R.string.ticket_measured_on_device, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = VolumetraTheme.colors.textTertiary
                    )
                }
            }
        )
        // Both shares side by side, the new measurement below; rows wrap further at large font sizes.
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(VSpace.s),
            verticalArrangement = Arrangement.spacedBy(VSpace.s),
            maxItemsInEachRow = 2
        ) {
            PrimaryButton(stringResource(R.string.ticket_share_csv), onShare, Modifier.weight(1f))
            PrimaryButton(
                stringResource(R.string.ticket_share_pdf),
                onSharePdf,
                Modifier.weight(1f).testTag("share-pdf")
            )
            GhostButton(stringResource(R.string.ticket_new_measurement), onNewMeasurement, Modifier.weight(1f))
        }
    }
}

@Composable
private fun rememberPhoto(path: String?): ImageBitmap? {
    var bitmap by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) {
        if (path != null) bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(path)?.asImageBitmap() }
    }
    return bitmap
}
