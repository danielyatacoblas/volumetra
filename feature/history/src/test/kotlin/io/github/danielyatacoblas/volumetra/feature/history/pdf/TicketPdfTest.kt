package io.github.danielyatacoblas.volumetra.feature.history.pdf

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasureMode
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasurementRecord
import io.github.danielyatacoblas.volumetra.feature.history.data.TicketData
import java.util.Locale
import org.junit.Test

class TicketPdfTest {
    private val english = TicketPdfTexts(
        brand = "VOLUMETRA",
        date = "Date",
        mode = "Mode",
        length = "Length",
        width = "Width",
        height = "Height",
        volume = "Volume",
        volumetricWeight = "Volumetric weight",
        divisor = "Divisor %1\$s",
        valueCm = "%1\$s cm",
        billingNote = "The higher of actual and volumetric weight is charged.",
        footer = "Measured on-device · Volumetra %1\$s"
    )

    private val ticket = TicketData.of(
        MeasurementRecord("3f2a-91bc-77de", 1L, 40.0, 30.25, 20.0, 4.84, 5000, MeasureMode.DEMO)
    )

    /** 5 pt per character: deterministic stand-in for Paint.measureText. */
    private val measure = TextMeasure { text, _ -> text.length * 5f }

    private fun content(locale: Locale = Locale.ENGLISH) =
        TicketPdfContent.of(ticket, english, locale, "Dec 4, 2026, 10:00", "Demo", "0.3.0")

    @Test
    fun contentHasIdMetaDimensionsAndFooter() {
        val c = content()
        assertThat(c.code).isEqualTo("VOL-3F2A91BC")
        assertThat(c.meta).containsExactly(PdfRow("Date", "Dec 4, 2026, 10:00"), PdfRow("Mode", "Demo")).inOrder()
        assertThat(c.dimensions.map { it.value })
            .containsExactly("40.0 cm", "30.3 cm", "20.0 cm", "0.024 m³")
            .inOrder()
        assertThat(c.weightTitle).isEqualTo("VOLUMETRIC WEIGHT")
        assertThat(c.footer).isEqualTo("Measured on-device · Volumetra 0.3.0")
    }

    @Test
    fun everyDivisorIsListedAndOnlyTheChosenOneIsHighlighted() {
        val weights = content().weights
        assertThat(
            weights.map {
                it.label
            }
        ).containsExactly("Divisor ÷4000", "Divisor ÷5000", "Divisor ÷6000").inOrder()
        assertThat(weights.map { it.value }).containsExactly("6.05 kg", "4.84 kg", "4.03 kg").inOrder()
        assertThat(weights.filter { it.highlight }.map { it.label }).containsExactly("Divisor ÷5000")
    }

    @Test
    fun numbersFollowTheLocale() {
        val c = content(Locale.forLanguageTag("es"))
        assertThat(c.dimensions.first().value).isEqualTo("40,0 cm")
        assertThat(c.weights[1].value).isEqualTo("4,84 kg")
    }

    @Test
    fun wrapBreaksBetweenWordsWithinWidth() {
        val lines = TicketPdfLayoutEngine.wrap("aaaa bbbb cccc dddd", 50f, PdfTextStyle.NOTE, measure)
        assertThat(lines).containsExactly("aaaa bbbb", "cccc dddd").inOrder()
        lines.forEach { assertThat(measure.width(it, PdfTextStyle.NOTE)).isAtMost(50f) }
    }

    @Test
    fun wrapKeepsALongWordOnItsOwnLine() {
        assertThat(TicketPdfLayoutEngine.wrap("x supercalifragilistic y", 40f, PdfTextStyle.NOTE, measure))
            .containsExactly("x", "supercalifragilistic", "y")
            .inOrder()
        assertThat(TicketPdfLayoutEngine.wrap("", 40f, PdfTextStyle.NOTE, measure)).containsExactly("")
    }

    @Test
    fun layoutKeepsTextOnThePageAndInOrder() {
        val layout = TicketPdfLayoutEngine.layout(content(), null, measure)
        assertThat(layout.width).isEqualTo(TicketPdfLayoutEngine.PAGE_WIDTH)
        val leftAligned = layout.texts.filter { !it.alignEnd }
        leftAligned.forEach { assertThat(it.x).isAtLeast(TicketPdfLayoutEngine.MARGIN) }
        layout.texts.forEach { assertThat(it.baseline).isLessThan(layout.height) }
        val baselines = leftAligned.map { it.baseline }
        assertThat(baselines).isInOrder()
        assertThat(layout.texts.last().text).isEqualTo("Measured on-device · Volumetra 0.3.0")
    }

    @Test
    fun highlightSitsBehindTheChosenDivisor() {
        val layout = TicketPdfLayoutEngine.layout(content(), null, measure)
        val highlight = layout.rects.single { it.kind == PdfBox.HIGHLIGHT }
        val chosen = layout.texts.single { it.text == "Divisor ÷5000" }
        assertThat(chosen.baseline).isGreaterThan(highlight.top)
        assertThat(chosen.baseline).isLessThan(highlight.bottom)
        assertThat(chosen.style).isEqualTo(PdfTextStyle.LABEL_HIGHLIGHT)
        assertThat(layout.texts.single { it.text == "Divisor ÷4000" }.style).isEqualTo(PdfTextStyle.LABEL)
    }

    @Test
    fun photoAddsAFrameAndMakesThePageTaller() {
        val without = TicketPdfLayoutEngine.layout(content(), null, measure)
        val with = TicketPdfLayoutEngine.layout(content(), 4f / 3f, measure)
        assertThat(without.photo).isNull()
        val photo = with.photo!!
        assertThat(photo.left).isAtLeast(TicketPdfLayoutEngine.MARGIN)
        assertThat(photo.right).isAtMost(TicketPdfLayoutEngine.PAGE_WIDTH - TicketPdfLayoutEngine.MARGIN)
        assertThat((photo.right - photo.left) / (photo.bottom - photo.top)).isWithin(0.01f).of(4f / 3f)
        assertThat(with.height).isGreaterThan(without.height)
    }

    @Test
    fun longNoteWrapsAndGrowsThePage() {
        val short = TicketPdfLayoutEngine.layout(content().copy(note = "Short."), null, measure)
        val long = TicketPdfLayoutEngine.layout(content(), null, measure)
        assertThat(long.height).isGreaterThan(short.height)
    }
}
