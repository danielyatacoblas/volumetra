package io.github.danielyatacoblas.volumetra.feature.history.data

import io.github.danielyatacoblas.volumetra.spatial.BoxDimensions
import io.github.danielyatacoblas.volumetra.spatial.VolumetricWeight

/** Totals for the history header. A record is pending until an export at or after its time. */
data class HistorySummary(val count: Int, val totalVolumeCm3: Double, val totalVolumetricKg: Double, val pending: Int) {
    companion object {
        fun of(records: List<MeasurementRecord>, lastExportMs: Long): HistorySummary = HistorySummary(
            count = records.size,
            totalVolumeCm3 = records.sumOf { it.volumeCm3 },
            totalVolumetricKg = records.sumOf { it.volumetricKg },
            pending = records.count { it.timestampMs > lastExportMs }
        )
    }
}

/** Everything the receipt screen shows for one package. Pure, unit-tested. */
data class TicketData(
    val code: String,
    val record: MeasurementRecord,
    val volumetricByDivisor: List<Pair<Int, Double>>
) {
    companion object {
        val DIVISORS = listOf(4000, 5000, 6000)
        private const val CODE_LENGTH = 8
        private const val CM_PER_M = 100.0

        fun of(record: MeasurementRecord): TicketData {
            val dims = BoxDimensions(record.lengthCm / CM_PER_M, record.widthCm / CM_PER_M, record.heightCm / CM_PER_M)
            return TicketData(
                code = "VOL-" + record.id.filter { it.isLetterOrDigit() }.take(CODE_LENGTH).uppercase(),
                record = record,
                volumetricByDivisor = DIVISORS.map { it to VolumetricWeight.kg(dims, it) }
            )
        }
    }
}
