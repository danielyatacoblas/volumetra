package io.github.danielyatacoblas.volumetra.feature.history.data

import java.time.Instant
import java.util.Locale

/**
 * RFC 4180 CSV export: CRLF after every row (header included), fields with comma, quote, CR or LF
 * are quoted with doubled quotes, null → empty, ISO-8601 UTC timestamps, Locale.ROOT numbers
 * (1 decimal for cm and cm³, 3 for kg).
 */
object CsvExporter {
    const val HEADER = "id,timestamp_utc,length_cm,width_cm,height_cm,volume_cm3,volumetric_kg," +
        "divisor,mode,accelerator,thermal_status,photo,note"
    private const val CRLF = "\r\n"

    fun export(records: List<MeasurementRecord>): String = buildString {
        append(HEADER).append(CRLF)
        records.forEach { append(row(it)).append(CRLF) }
    }

    private fun row(r: MeasurementRecord): String = listOf(
        quote(r.id),
        Instant.ofEpochMilli(r.timestampMs).toString(),
        oneDecimal(r.lengthCm),
        oneDecimal(r.widthCm),
        oneDecimal(r.heightCm),
        oneDecimal(r.volumeCm3),
        "%.3f".format(Locale.ROOT, r.volumetricKg),
        r.divisor.toString(),
        r.mode.name,
        quote(r.accelerator.orEmpty()),
        quote(r.thermalStatus.orEmpty()),
        quote(r.photoPath.orEmpty()),
        quote(r.note.orEmpty())
    ).joinToString(",")

    private fun oneDecimal(value: Double): String = "%.1f".format(Locale.ROOT, value)

    private fun quote(value: String): String = if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
        "\"" + value.replace("\"", "\"\"") + "\""
    } else {
        value
    }
}
