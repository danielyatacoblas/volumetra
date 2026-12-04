package io.github.danielyatacoblas.volumetra.feature.history.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
    onNewMeasurement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val r = ticket.record
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(VSpace.l).testTag("ticket"),
        verticalArrangement = Arrangement.spacedBy(VSpace.l)
    ) {
        Overline("Resumen de medición", color = VolumetraTheme.colors.accent)
        TicketCard(
            top = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "VOLUMETRA",
                            style = MaterialTheme.typography.labelSmall,
                            color = VolumetraTheme.colors.accent
                        )
                        Text(
                            ticket.code,
                            style = NumberStyle.copy(fontSize = 20.sp),
                            color = VolumetraTheme.colors.textPrimary
                        )
                    }
                    StatusPill(
                        if (exported) "Exportado" else "Pendiente",
                        if (exported) VolumetraTheme.colors.textSecondary else VolumetraTheme.colors.accent
                    )
                }
                Text(
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(r.timestampMs)) +
                        " · " + modeLabel(r.mode),
                    style = MaterialTheme.typography.bodySmall,
                    color = VolumetraTheme.colors.textSecondary,
                    modifier = Modifier.padding(top = VSpace.xxs, bottom = VSpace.m)
                )
                val photo = rememberPhoto(r.photoPath)
                if (photo != null) {
                    Image(
                        photo,
                        contentDescription = "Foto del paquete",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(VRadius.m))
                    )
                }
                Column(Modifier.padding(top = VSpace.m), verticalArrangement = Arrangement.spacedBy(VSpace.s)) {
                    MetricRow("Largo", VFormat.cm(r.lengthCm) + " cm")
                    MetricRow("Ancho", VFormat.cm(r.widthCm) + " cm")
                    MetricRow("Alto", VFormat.cm(r.heightCm) + " cm")
                    MetricRow("Volumen", VFormat.volume(r.volumeCm3))
                }
            },
            bottom = {
                Overline("Peso volumétrico")
                Column(Modifier.padding(top = VSpace.s), verticalArrangement = Arrangement.spacedBy(VSpace.s)) {
                    ticket.volumetricByDivisor.forEach { (divisor, kg) ->
                        MetricRow(
                            "Divisor ${VFormat.divisor(divisor)}",
                            VFormat.kg(kg),
                            emphasize =
                                divisor == r.divisor
                        )
                    }
                }
                Text(
                    "Se cobra el mayor entre peso real y volumétrico.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VolumetraTheme.colors.textTertiary,
                    modifier = Modifier.padding(top = VSpace.m)
                )
                r.accelerator?.let {
                    Text(
                        "Medido en el teléfono · acelerador $it" + (
                            r.thermalStatus?.let { t ->
                                " · térmica $t"
                            } ?: ""
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = VolumetraTheme.colors.textTertiary
                    )
                }
            }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(VSpace.s)) {
            PrimaryButton("Compartir CSV", onShare, Modifier.weight(1f))
            GhostButton("Nueva medición", onNewMeasurement)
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
