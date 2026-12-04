package io.github.danielyatacoblas.volumetra.feature.history.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.danielyatacoblas.volumetra.designsystem.GhostButton
import io.github.danielyatacoblas.volumetra.designsystem.IsoBoxIllustration
import io.github.danielyatacoblas.volumetra.designsystem.NumberStyle
import io.github.danielyatacoblas.volumetra.designsystem.Overline
import io.github.danielyatacoblas.volumetra.designsystem.PackageCard
import io.github.danielyatacoblas.volumetra.designsystem.PrimaryButton
import io.github.danielyatacoblas.volumetra.designsystem.VFormat
import io.github.danielyatacoblas.volumetra.designsystem.VSpace
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme
import io.github.danielyatacoblas.volumetra.feature.history.data.HistorySummary
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasureMode
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasurementRecord
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Package history: totals header, one card per package (photo, dimensions, volumetric
 * weight, export status) and CSV export through the share sheet. No network.
 */
@Composable
fun HistoryScreen(
    records: List<MeasurementRecord>,
    lastExportMs: Long,
    onOpen: (String) -> Unit,
    onExportCsv: () -> Unit,
    onLoadDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier.fillMaxSize().testTag("history-list"),
        contentPadding = PaddingValues(VSpace.l),
        verticalArrangement = Arrangement.spacedBy(VSpace.s)
    ) {
        item {
            Column(Modifier.padding(bottom = VSpace.m), verticalArrangement = Arrangement.spacedBy(VSpace.m)) {
                Overline("Paquetes medidos", color = VolumetraTheme.colors.accent)
                Text(
                    "Historial",
                    style = MaterialTheme.typography.headlineLarge,
                    color = VolumetraTheme.colors.textPrimary
                )
                if (records.isNotEmpty()) SummaryRow(HistorySummary.of(records, lastExportMs))
                PrimaryButton(
                    "Exportar CSV",
                    onExportCsv,
                    Modifier.fillMaxWidth(),
                    enabled = records.isNotEmpty()
                )
            }
        }
        if (records.isEmpty()) {
            item { EmptyHistory(onLoadDemo) }
        }
        items(records, key = { it.id }) { record ->
            val thumb = rememberThumbnail(record.photoPath)
            val exported = record.timestampMs <= lastExportMs
            PackageCard(
                title = "#" + record.id.take(SHORT_ID).uppercase() + " · " + modeLabel(record.mode),
                dims = VFormat.dims(record.lengthCm, record.widthCm, record.heightCm) + " cm",
                volumetricKg = VFormat.kg(record.volumetricKg) + " vol.",
                subtitle = DateFormat.getDateTimeInstance(
                    DateFormat.SHORT,
                    DateFormat.SHORT
                ).format(Date(record.timestampMs)),
                status = if (exported) "Exportado" else "Pendiente",
                statusColor = if (exported) VolumetraTheme.colors.textSecondary else VolumetraTheme.colors.accent,
                thumbnail = thumb,
                onClick = { onOpen(record.id) }
            )
        }
    }
}

@Composable
private fun SummaryRow(summary: HistorySummary) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(VSpace.l)) {
        Stat("Paquetes", summary.count.toString(), Modifier.weight(1f))
        Stat("Volumen", VFormat.volume(summary.totalVolumeCm3), Modifier.weight(1f))
        Stat("Peso vol.", VFormat.kg(summary.totalVolumetricKg), Modifier.weight(1f))
        Stat("Pendientes", summary.pending.toString(), Modifier.weight(1f))
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Overline(label)
        Text(value, style = NumberStyle.copy(fontSize = 17.sp), color = VolumetraTheme.colors.textPrimary, maxLines = 1)
    }
}

@Composable
private fun EmptyHistory(onLoadDemo: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = VSpace.xxl).testTag("history-empty"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VSpace.m)
    ) {
        IsoBoxIllustration(Modifier.size(160.dp))
        Text(
            "Aún no hay paquetes",
            style = MaterialTheme.typography.titleLarge,
            color = VolumetraTheme.colors.textPrimary
        )
        Text(
            "Mide una caja y guárdala: aquí verás sus medidas, su peso volumétrico y si ya se exportó.",
            style = MaterialTheme.typography.bodyMedium,
            color = VolumetraTheme.colors.textSecondary
        )
        GhostButton("Cargar paquetes de ejemplo", onLoadDemo)
    }
}

@Composable
private fun rememberThumbnail(path: String?): ImageBitmap? {
    var bitmap by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) {
        if (path != null) {
            bitmap = withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(
                    path,
                    BitmapFactory.Options().apply {
                        inSampleSize = THUMB_SAMPLE
                    }
                )?.asImageBitmap()
            }
        }
    }
    return bitmap
}

/** Short Spanish label for a measuring mode. */
fun modeLabel(mode: MeasureMode): String = when (mode) {
    MeasureMode.AR_DEPTH -> "AR depth"
    MeasureMode.AR_PLANE -> "Manual"
    MeasureMode.REFERENCE_CARD -> "Tarjeta"
    MeasureMode.DEMO -> "Demo"
}

private const val THUMB_SAMPLE = 2
private const val SHORT_ID = 6
