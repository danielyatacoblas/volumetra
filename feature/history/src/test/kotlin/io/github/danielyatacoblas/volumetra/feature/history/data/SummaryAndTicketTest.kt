package io.github.danielyatacoblas.volumetra.feature.history.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SummaryAndTicketTest {
    private fun rec(id: String, t: Long, l: Double = 40.0, w: Double = 30.0, h: Double = 20.0) =
        MeasurementRecord(id, t, l, w, h, l * w * h / 5000, 5000, MeasureMode.DEMO)

    @Test
    fun summaryTotalsAndPending() {
        val s = HistorySummary.of(listOf(rec("a", 10), rec("b", 20), rec("c", 30)), lastExportMs = 20)
        assertThat(s.count).isEqualTo(3)
        assertThat(s.totalVolumeCm3).isWithin(1e-6).of(72_000.0)
        assertThat(s.totalVolumetricKg).isWithin(1e-6).of(14.4)
        assertThat(s.pending).isEqualTo(1)
    }

    @Test
    fun emptySummary() {
        val s = HistorySummary.of(emptyList(), 0)
        assertThat(s.count).isEqualTo(0)
        assertThat(s.pending).isEqualTo(0)
    }

    @Test
    fun ticketComputesEachDivisor() {
        val t = TicketData.of(rec("3f2a-91bc-77de", 1))
        assertThat(t.code).isEqualTo("VOL-3F2A91BC")
        val byDivisor = t.volumetricByDivisor.toMap()
        assertThat(byDivisor[4000]).isWithin(1e-9).of(6.0)
        assertThat(byDivisor[5000]).isWithin(1e-9).of(4.8)
        assertThat(byDivisor[6000]).isWithin(1e-9).of(4.0)
    }
}
