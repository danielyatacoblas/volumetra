package io.github.danielyatacoblas.volumetra.feature.history.pdf

import io.github.danielyatacoblas.volumetra.designsystem.VFormat
import io.github.danielyatacoblas.volumetra.feature.history.data.TicketData
import java.util.Locale

/** Localized labels and templates for the PDF ticket, read from string resources. */
data class TicketPdfTexts(
    val brand: String,
    val date: String,
    val mode: String,
    val length: String,
    val width: String,
    val height: String,
    val volume: String,
    val volumetricWeight: String,
    /** "Divisor %1$s". */
    val divisor: String,
    /** "%1$s cm". */
    val valueCm: String,
    val billingNote: String,
    /** "Measured on-device · Volumetra %1$s". */
    val footer: String
)

/** One label/value row. [highlight] marks the divisor chosen when measuring. */
data class PdfRow(val label: String, val value: String, val highlight: Boolean = false)

/** Everything printed on the ticket, already formatted. Pure, unit-tested. */
data class TicketPdfContent(
    val brand: String,
    val code: String,
    val meta: List<PdfRow>,
    val dimensions: List<PdfRow>,
    val weightTitle: String,
    val weights: List<PdfRow>,
    val note: String,
    val footer: String
) {
    companion object {
        /**
         * Formats [ticket] for [locale]. [dateText] and [modeText] come already localized
         * (date formatting and mode labels live in the Android layer).
         */
        fun of(
            ticket: TicketData,
            texts: TicketPdfTexts,
            locale: Locale,
            dateText: String,
            modeText: String,
            versionName: String
        ): TicketPdfContent {
            val r = ticket.record
            fun cm(value: Double) = String.format(locale, texts.valueCm, VFormat.cm(value, locale))
            return TicketPdfContent(
                brand = texts.brand,
                code = ticket.code,
                meta = listOf(PdfRow(texts.date, dateText), PdfRow(texts.mode, modeText)),
                dimensions = listOf(
                    PdfRow(texts.length, cm(r.lengthCm)),
                    PdfRow(texts.width, cm(r.widthCm)),
                    PdfRow(texts.height, cm(r.heightCm)),
                    PdfRow(texts.volume, VFormat.volume(r.volumeCm3, locale))
                ),
                weightTitle = texts.volumetricWeight.uppercase(locale),
                weights = ticket.volumetricByDivisor.map { (divisor, kg) ->
                    PdfRow(
                        String.format(locale, texts.divisor, VFormat.divisor(divisor)),
                        VFormat.kg(kg, locale),
                        highlight = divisor == r.divisor
                    )
                },
                note = texts.billingNote,
                footer = String.format(locale, texts.footer, versionName)
            )
        }
    }
}
