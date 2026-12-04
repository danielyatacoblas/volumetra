package io.github.danielyatacoblas.volumetra.feature.history.data

/**
 * One-line, tab-separated storage format: `v1⇥id⇥timestampMs⇥length⇥width⇥height⇥kg⇥divisor⇥mode⇥
 * accelerator⇥thermal⇥photo⇥note`. Text escapes `\\`, `\t`, `\n`, `\r`; a field that is exactly
 * `\N` means null (an empty field is the empty string). Doubles use Double.toString (exact round trip).
 */
object RecordCodec {
    const val VERSION = "v1"
    private const val SEPARATOR = "\t"
    private const val NULL_TOKEN = "\\N"
    private const val FIELD_COUNT = 13

    fun encode(r: MeasurementRecord): String = listOf(
        VERSION,
        escape(r.id),
        r.timestampMs.toString(),
        r.lengthCm.toString(),
        r.widthCm.toString(),
        r.heightCm.toString(),
        r.volumetricKg.toString(),
        r.divisor.toString(),
        r.mode.name,
        optional(r.accelerator),
        optional(r.thermalStatus),
        optional(r.photoPath),
        optional(r.note)
    ).joinToString(SEPARATOR)

    /** Parses one line; returns null for any corrupt, truncated or unknown-version line. */
    fun decode(line: String): MeasurementRecord? = try {
        decodeOrThrow(line.removeSuffix("\r"))
    } catch (e: IllegalArgumentException) {
        // NumberFormatException and enum valueOf failures are IllegalArgumentException too.
        null
    }

    private fun decodeOrThrow(line: String): MeasurementRecord {
        val f = line.split(SEPARATOR)
        require(f.size == FIELD_COUNT && f[0] == VERSION) { "bad header or field count" }
        val id = required(f[1])
        require(id.isNotEmpty()) { "empty id" }
        return MeasurementRecord(
            id = id,
            timestampMs = required(f[2]).toLong(),
            lengthCm = required(f[3]).toDouble(),
            widthCm = required(f[4]).toDouble(),
            heightCm = required(f[5]).toDouble(),
            volumetricKg = required(f[6]).toDouble(),
            divisor = required(f[7]).toInt(),
            mode = MeasureMode.valueOf(required(f[8])),
            accelerator = decodeOptional(f[9]),
            thermalStatus = decodeOptional(f[10]),
            photoPath = decodeOptional(f[11]),
            note = decodeOptional(f[12])
        )
    }

    private fun optional(value: String?): String = if (value == null) NULL_TOKEN else escape(value)

    private fun required(raw: String): String {
        require(raw != NULL_TOKEN) { "required field is null" }
        return unescape(raw)
    }

    private fun decodeOptional(raw: String): String? = if (raw == NULL_TOKEN) null else unescape(raw)

    private fun escape(value: String): String {
        val sb = StringBuilder(value.length + 8)
        for (c in value) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '\t' -> sb.append("\\t")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun unescape(raw: String): String {
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c != '\\') {
                sb.append(c)
                i++
                continue
            }
            require(i + 1 < raw.length) { "dangling escape" }
            val decoded = when (raw[i + 1]) {
                '\\' -> '\\'
                't' -> '\t'
                'n' -> '\n'
                'r' -> '\r'
                else -> throw IllegalArgumentException("unknown escape")
            }
            sb.append(decoded)
            i += 2
        }
        return sb.toString()
    }
}
