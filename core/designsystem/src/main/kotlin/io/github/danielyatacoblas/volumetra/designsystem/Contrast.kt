package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * WCAG 2.x contrast math on packed sRGB ARGB ints, in plain Kotlin so it runs in JVM unit tests.
 * https://www.w3.org/TR/WCAG21/#dfn-relative-luminance
 */
object Contrast {
    /** AA minimum for normal text. */
    const val AA_TEXT = 4.5

    /** AA minimum for large text and for UI components / graphical objects. */
    const val AA_UI = 3.0

    /** Relative luminance (0 = black, 1 = white) of an opaque sRGB color; alpha is ignored. */
    fun relativeLuminance(argb: Int): Double {
        val r = linear((argb shr 16) and 0xFF)
        val g = linear((argb shr 8) and 0xFF)
        val b = linear(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /**
     * Contrast ratio (1..21) of [foreground] over [background]. A translucent foreground is
     * composited over the background first; the background must be opaque.
     */
    fun ratio(foreground: Int, background: Int): Double {
        val a = relativeLuminance(compositeOver(foreground, background))
        val b = relativeLuminance(background)
        return (max(a, b) + 0.05) / (min(a, b) + 0.05)
    }

    /** Source-over blend of [top] onto [bottom], treating [bottom] as opaque. */
    fun compositeOver(top: Int, bottom: Int): Int {
        val alpha = ((top ushr 24) and 0xFF) / 255.0
        fun channel(shift: Int): Int {
            val t = (top shr shift) and 0xFF
            val u = (bottom shr shift) and 0xFF
            return (t * alpha + u * (1 - alpha)).roundToInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    private fun linear(channel: Int): Double {
        val c = channel / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
}

/** Contrast ratio of [foreground] over an opaque [background]. */
fun contrastRatio(foreground: Color, background: Color): Double =
    Contrast.ratio(foreground.toArgb(), background.toArgb())
