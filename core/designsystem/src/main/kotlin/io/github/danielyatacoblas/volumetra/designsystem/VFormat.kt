package io.github.danielyatacoblas.volumetra.designsystem

import java.util.Locale

/**
 * Number formatting for measurements. Pure (unit-tested). [Locale.ROOT] by default, for
 * exports; the UI passes the current locale so decimals and grouping follow the language
 * ("39.9" in English, "39,9" in Spanish).
 */
object VFormat {
    /** 39.94 → "39.9". */
    fun cm(value: Double, locale: Locale = Locale.ROOT): String = String.format(locale, "%.1f", value)

    /** "40.0 × 30.3 × 20.0". */
    fun dims(lengthCm: Double, widthCm: Double, heightCm: Double, locale: Locale = Locale.ROOT): String =
        "${cm(lengthCm, locale)} × ${cm(widthCm, locale)} × ${cm(heightCm, locale)}"

    /** Volume in the most readable unit: cm³ below 0.01 m³, else m³ with 3 decimals. */
    fun volume(cm3: Double, locale: Locale = Locale.ROOT): String = if (cm3 < SMALL_VOLUME_CM3) {
        String.format(locale, "%,.0f cm³", cm3)
    } else {
        String.format(locale, "%.3f m³", cm3 / CM3_PER_M3)
    }

    /** "4.83 kg". */
    fun kg(value: Double, locale: Locale = Locale.ROOT): String = String.format(locale, "%.2f kg", value)

    /** "÷5000". */
    fun divisor(value: Int): String = "÷$value"

    /** Whole percentage of a 0..1 ratio: 0.874 → "87". */
    fun percent(ratio: Double, locale: Locale = Locale.ROOT): String = String.format(locale, "%.0f", ratio * PERCENT)

    private const val SMALL_VOLUME_CM3 = 10_000.0
    private const val CM3_PER_M3 = 1_000_000.0
    private const val PERCENT = 100.0
}
