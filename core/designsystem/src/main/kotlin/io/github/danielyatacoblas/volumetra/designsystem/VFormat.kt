package io.github.danielyatacoblas.volumetra.designsystem

import java.util.Locale

/** Number formatting for measurements. Pure and locale-independent (unit-tested). */
object VFormat {
    /** 39.94 → "39.9". */
    fun cm(value: Double): String = String.format(Locale.ROOT, "%.1f", value)

    /** "40.0 × 30.3 × 20.0". */
    fun dims(lengthCm: Double, widthCm: Double, heightCm: Double): String =
        "${cm(lengthCm)} × ${cm(widthCm)} × ${cm(heightCm)}"

    /** Volume in the most readable unit: cm³ below 0.01 m³, else m³ with 3 decimals. */
    fun volume(cm3: Double): String = if (cm3 < SMALL_VOLUME_CM3) {
        String.format(Locale.ROOT, "%,.0f cm³", cm3)
    } else {
        String.format(Locale.ROOT, "%.3f m³", cm3 / CM3_PER_M3)
    }

    /** "4.83 kg". */
    fun kg(value: Double): String = String.format(Locale.ROOT, "%.2f kg", value)

    /** "÷5000". */
    fun divisor(value: Int): String = "÷$value"

    private const val SMALL_VOLUME_CM3 = 10_000.0
    private const val CM3_PER_M3 = 1_000_000.0
}
