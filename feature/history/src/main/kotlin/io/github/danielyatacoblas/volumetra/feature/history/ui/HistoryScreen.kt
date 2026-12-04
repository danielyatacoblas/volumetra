package io.github.danielyatacoblas.volumetra.feature.history.ui

import android.graphics.BitmapFactory
import androidx.annotation.StringRes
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import io.github.danielyatacoblas.volumetra.designsystem.currentLocale
import io.github.danielyatacoblas.volumetra.feature.history.R
import io.github.danielyatacoblas.volumetra.feature.history.data.HistorySummary
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasureMode
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasurementRecord
import java.text.DateFormat
import java.util.Date
import java.util.Locale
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
    val locale = currentLocale()
    LazyColumn(
        modifier.fillMaxSize().testTag("history-list"),
        contentPadding = PaddingValues(VSpace.l),
        verticalArrangement = Arrangement.spacedBy(VSpace.s)
    ) {
        item {
            Column(Modifier.padding(bottom = VSpace.m), verticalArrangement = Arrangement.spacedBy(VSpace.m)) {
                Overline(stringResource(R.string.history_overline), color = VolumetraTheme.colors.accent)
                Text(
                    stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = VolumetraTheme.colors.textPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                if (records.isNotEmpty()) SummaryRow(HistorySummary.of(records, lastExportMs))
                PrimaryButton(
                    stringResource(R.string.history_export_csv),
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
                title = stringResource(
                    R.string.history_card_title,
                    record.id.take(SHORT_ID).uppercase(Locale.ROOT),
                    stringResource(modeLabelRes(record.mode))
                ),
                dims = stringResource(
                    R.string.history_value_cm,
                    VFormat.dims(record.lengthCm, record.widthCm, record.heightCm, locale)
                ),
                volumetricKg = stringResource(
                    R.string.history_volumetric_short,
                    VFormat.kg(record.volumetricKg, locale)
                ),
                subtitle = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale)
                    .format(Date(record.timestampMs)),
                status = stringResource(exportStatusRes(exported)),
                statusColor = if (exported) VolumetraTheme.colors.textSecondary else VolumetraTheme.colors.accent,
                thumbnail = thumb,
                onClick = { onOpen(record.id) }
            )
        }
    }
}

@Composable
private fun SummaryRow(summary: HistorySummary) {
    val locale = currentLocale()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(VSpace.l)) {
        Stat(stringResource(R.string.history_stat_parcels), "%d".format(locale, summary.count), Modifier.weight(1f))
        Stat(
            stringResource(R.string.history_stat_volume),
            VFormat.volume(summary.totalVolumeCm3, locale),
            Modifier.weight(1f)
        )
        Stat(
            stringResource(R.string.history_stat_volumetric),
            VFormat.kg(summary.totalVolumetricKg, locale),
            Modifier.weight(1f)
        )
        Stat(stringResource(R.string.history_stat_pending), "%d".format(locale, summary.pending), Modifier.weight(1f))
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    // One item per stat ("Parcels, 3"); the value may wrap at large font sizes instead of clipping.
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Overline(label)
        Text(value, style = NumberStyle.copy(fontSize = 17.sp), color = VolumetraTheme.colors.textPrimary)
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
            stringResource(R.string.history_empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = VolumetraTheme.colors.textPrimary,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            stringResource(R.string.history_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = VolumetraTheme.colors.textSecondary
        )
        GhostButton(stringResource(R.string.history_load_demo), onLoadDemo)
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

/** Short localized label for a measuring mode. */
@StringRes
fun modeLabelRes(mode: MeasureMode): Int = when (mode) {
    MeasureMode.AR_DEPTH -> R.string.history_mode_ar_depth
    MeasureMode.AR_PLANE -> R.string.history_mode_manual
    MeasureMode.REFERENCE_CARD -> R.string.history_mode_card
    MeasureMode.DEMO -> R.string.history_mode_demo
}

private const val THUMB_SAMPLE = 2
private const val SHORT_ID = 6

/** "Exported" or "Pending" for a record or ticket. */
@StringRes
internal fun exportStatusRes(exported: Boolean): Int =
    if (exported) R.string.history_status_exported else R.string.history_status_pending
