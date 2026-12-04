package io.github.danielyatacoblas.volumetra.feature.history.data

import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.Test

class CsvExporterTest {
    private val full = MeasurementRecord(
        id = "rec-1",
        timestampMs = 1_700_000_000_123L,
        lengthCm = 30.04,
        widthCm = 20.06,
        heightCm = 10.0,
        volumetricKg = 1.2052,
        divisor = 5000,
        mode = MeasureMode.AR_DEPTH,
        accelerator = "GPU",
        thermalStatus = "MODERATE",
        photoPath = "/data/photos/a.jpg",
        note = "ok"
    )

    private fun rows(csv: String): List<String> = csv.removeSuffix("\r\n").split("\r\n")

    @Test
    fun emptyExportIsHeaderWithCrlf() {
        assertThat(CsvExporter.export(emptyList())).isEqualTo(CsvExporter.HEADER + "\r\n")
    }

    @Test
    fun headerMatchesSpec() {
        assertThat(CsvExporter.HEADER).isEqualTo(
            "id,timestamp_utc,length_cm,width_cm,height_cm,volume_cm3,volumetric_kg," +
                "divisor,mode,accelerator,thermal_status,photo,note"
        )
    }

    @Test
    fun rowUsesFixedDecimalsAndUtcTimestamp() {
        assertThat(rows(CsvExporter.export(listOf(full)))[1]).isEqualTo(
            "rec-1,2023-11-14T22:13:20.123Z,30.0,20.1,10.0,6026.0,1.205,5000,AR_DEPTH,GPU,MODERATE," +
                "/data/photos/a.jpg,ok"
        )
    }

    @Test
    fun timestampsAreIsoUtc() {
        val csv = CsvExporter.export(
            listOf(full.copy(timestampMs = 0L), full.copy(timestampMs = 1_700_000_000_000L))
        )
        val stamps = rows(csv).drop(1).map { it.split(",")[1] }
        assertThat(stamps).containsExactly("1970-01-01T00:00:00Z", "2023-11-14T22:13:20Z").inOrder()
    }

    @Test
    fun quotesFieldsWithCommaQuoteOrNewline() {
        val r = full.copy(note = "Dijo \"hola\", ok\nlínea 2", accelerator = "NNAPI,GPU")
        val csv = CsvExporter.export(listOf(r))
        assertThat(csv).contains(",\"NNAPI,GPU\",")
        assertThat(csv).endsWith(",\"Dijo \"\"hola\"\", ok\nlínea 2\"\r\n")
    }

    @Test
    fun plainFieldsAreNotQuoted() {
        val csv = CsvExporter.export(listOf(full))
        assertThat(csv).doesNotContain("\"")
    }

    @Test
    fun nullFieldsAreEmpty() {
        val r = full.copy(accelerator = null, thermalStatus = null, photoPath = null, note = null)
        assertThat(rows(CsvExporter.export(listOf(r)))[1]).endsWith(",5000,AR_DEPTH,,,,")
    }

    @Test
    fun everyRowEndsWithCrlf() {
        val csv = CsvExporter.export(listOf(full, full.copy(id = "rec-2")))
        assertThat(csv.split("\r\n")).hasSize(4)
        assertThat(csv.count { it == '\n' }).isEqualTo(3)
        assertThat(csv.count { it == '\r' }).isEqualTo(3)
        assertThat(csv).endsWith("\r\n")
    }

    @Test
    fun decimalsIgnoreDefaultLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val row = rows(CsvExporter.export(listOf(full)))[1]
            assertThat(row).contains(",30.0,20.1,10.0,6026.0,1.205,")
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun keepsInputOrder() {
        val csv = CsvExporter.export(listOf(full.copy(id = "z"), full.copy(id = "a")))
        assertThat(rows(csv).drop(1).map { it.substringBefore(',') }).containsExactly("z", "a").inOrder()
    }
}
