package io.github.danielyatacoblas.volumetra.feature.history.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RecordCodecTest {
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

    private fun fieldsOf(r: MeasurementRecord): MutableList<String> = RecordCodec.encode(r).split("\t").toMutableList()

    @Test
    fun encodesVersionedTabSeparatedLine() {
        assertThat(RecordCodec.encode(full)).isEqualTo(
            "v1\trec-1\t1700000000123\t30.04\t20.06\t10.0\t1.2052\t5000\tAR_DEPTH\tGPU\tMODERATE\t" +
                "/data/photos/a.jpg\tok"
        )
    }

    @Test
    fun roundTripFullRecord() {
        assertThat(RecordCodec.decode(RecordCodec.encode(full))).isEqualTo(full)
    }

    @Test
    fun roundTripEveryMode() {
        MeasureMode.entries.forEach { mode ->
            val r = full.copy(mode = mode)
            assertThat(RecordCodec.decode(RecordCodec.encode(r))).isEqualTo(r)
        }
    }

    @Test
    fun roundTripSpecialCharactersAndUnicode() {
        val note = "línea 1\nlínea\t2\r\\fin\\ 📦 ñandú \\t literal"
        val r = full.copy(id = "id\twith\ttabs", note = note, photoPath = "C:\\fotos\\caja.jpg")
        val line = RecordCodec.encode(r)
        assertThat(line).doesNotContain("\n")
        assertThat(line).doesNotContain("\r")
        assertThat(line.split("\t")).hasSize(13)
        assertThat(RecordCodec.decode(line)).isEqualTo(r)
    }

    @Test
    fun roundTripNullOptionalFields() {
        val r = full.copy(accelerator = null, thermalStatus = null, photoPath = null, note = null)
        val decoded = RecordCodec.decode(RecordCodec.encode(r))
        assertThat(decoded).isEqualTo(r)
        assertThat(decoded!!.note).isNull()
    }

    @Test
    fun emptyStringIsDistinctFromNull() {
        val r = full.copy(note = "", accelerator = null)
        val decoded = RecordCodec.decode(RecordCodec.encode(r))!!
        assertThat(decoded.note).isEmpty()
        assertThat(decoded.accelerator).isNull()
    }

    @Test
    fun literalNullTokenTextSurvives() {
        val r = full.copy(note = "\\N")
        assertThat(RecordCodec.decode(RecordCodec.encode(r))!!.note).isEqualTo("\\N")
    }

    @Test
    fun extremeNumbersRoundTrip() {
        val r = full.copy(lengthCm = 1.0E-7, widthCm = 123456.789, volumetricKg = 0.1 + 0.2, timestampMs = 0L)
        assertThat(RecordCodec.decode(RecordCodec.encode(r))).isEqualTo(r)
    }

    @Test
    fun trailingCarriageReturnIsTolerated() {
        assertThat(RecordCodec.decode(RecordCodec.encode(full) + "\r")).isEqualTo(full)
    }

    @Test
    fun garbageAndEmptyLinesDecodeToNull() {
        assertThat(RecordCodec.decode("")).isNull()
        assertThat(RecordCodec.decode("garbage")).isNull()
        assertThat(RecordCodec.decode("v1")).isNull()
    }

    @Test
    fun wrongVersionOrFieldCountDecodesToNull() {
        val line = RecordCodec.encode(full)
        assertThat(RecordCodec.decode(line.replaceFirst("v1", "v2"))).isNull()
        assertThat(RecordCodec.decode(line + "\textra")).isNull()
        assertThat(RecordCodec.decode(line.substringBeforeLast('\t'))).isNull()
    }

    @Test
    fun badNumbersOrModeDecodeToNull() {
        val badTimestamp = fieldsOf(full).also { it[2] = "yesterday" }
        val badDouble = fieldsOf(full).also { it[3] = "3,5" }
        val badDivisor = fieldsOf(full).also { it[7] = "5000.5" }
        val badMode = fieldsOf(full).also { it[8] = "LIDAR" }
        listOf(badTimestamp, badDouble, badDivisor, badMode).forEach { fields ->
            assertThat(RecordCodec.decode(fields.joinToString("\t"))).isNull()
        }
    }

    @Test
    fun nullOrEmptyRequiredFieldsDecodeToNull() {
        val nullId = fieldsOf(full).also { it[1] = "\\N" }
        val emptyId = fieldsOf(full).also { it[1] = "" }
        val nullMode = fieldsOf(full).also { it[8] = "\\N" }
        listOf(nullId, emptyId, nullMode).forEach { fields ->
            assertThat(RecordCodec.decode(fields.joinToString("\t"))).isNull()
        }
    }

    @Test
    fun invalidEscapesDecodeToNull() {
        val unknownEscape = fieldsOf(full).also { it[12] = "a\\qb" }
        val danglingEscape = fieldsOf(full).also { it[12] = "abc\\" }
        assertThat(RecordCodec.decode(unknownEscape.joinToString("\t"))).isNull()
        assertThat(RecordCodec.decode(danglingEscape.joinToString("\t"))).isNull()
    }

    @Test
    fun volumeIsProductOfSides() {
        assertThat(full.volumeCm3).isWithin(1e-9).of(30.04 * 20.06 * 10.0)
        assertThat(full.copy(lengthCm = 2.0, widthCm = 3.0, heightCm = 4.0).volumeCm3).isWithin(1e-12).of(24.0)
    }
}
