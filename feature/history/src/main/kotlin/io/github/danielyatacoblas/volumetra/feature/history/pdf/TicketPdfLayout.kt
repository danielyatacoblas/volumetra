package io.github.danielyatacoblas.volumetra.feature.history.pdf

/** Text roles on the ticket; the renderer maps each one to a paint (size, weight, color). */
enum class PdfTextStyle(val sizePt: Float, val bold: Boolean) {
    BRAND(13f, true),
    CODE(11f, true),
    LABEL(9f, false),

    /** Label of the highlighted (chosen) divisor row: dark and bold on the lime fill. */
    LABEL_HIGHLIGHT(9f, true),
    VALUE(9f, true),
    SECTION(8f, true),
    NOTE(7.5f, false),
    FOOTER(7f, false)
}

/** Filled areas: dark header band, lime highlight behind the chosen divisor, photo frame, hairline. */
enum class PdfBox { HEADER, HIGHLIGHT, PHOTO, RULE }

data class PdfText(
    val text: String,
    val x: Float,
    val baseline: Float,
    val style: PdfTextStyle,
    /** True: [x] is the right edge of the text. */
    val alignEnd: Boolean = false
)

data class PdfRect(val left: Float, val top: Float, val right: Float, val bottom: Float, val kind: PdfBox)

/** Positioned ticket, in PDF points (1/72 inch). Page height grows with the content. */
data class TicketPdfLayout(val width: Float, val height: Float, val texts: List<PdfText>, val rects: List<PdfRect>) {
    val photo: PdfRect? get() = rects.firstOrNull { it.kind == PdfBox.PHOTO }
}

/** Width of [text] drawn in [style], in points (the renderer passes `Paint.measureText`). */
fun interface TextMeasure {
    fun width(text: String, style: PdfTextStyle): Float
}

/**
 * Receipt-sized layout (80 mm wide, height from the content). Pure: all positions and line
 * breaks are computed here and unit-tested; the renderer only draws the result.
 */
object TicketPdfLayoutEngine {
    /** 80 mm receipt paper. */
    const val PAGE_WIDTH = 227f
    const val MARGIN = 14f
    private const val HEADER_HEIGHT = 40f
    private const val ROW_HEIGHT = 15f
    private const val HIGHLIGHT_PAD = 3f
    private const val GAP = 10f
    private const val NOTE_LINE = 10f
    private const val PHOTO_MAX_HEIGHT = 130f
    private const val LINE_FACTOR = 0.8f

    /** [photoAspect] = photo width / height, or null when the ticket has no photo. */
    fun layout(content: TicketPdfContent, photoAspect: Float?, measure: TextMeasure): TicketPdfLayout {
        val texts = mutableListOf<PdfText>()
        val rects = mutableListOf<PdfRect>()
        val left = MARGIN
        val right = PAGE_WIDTH - MARGIN
        val contentWidth = right - left

        rects += PdfRect(0f, 0f, PAGE_WIDTH, HEADER_HEIGHT, PdfBox.HEADER)
        val headerBaseline = HEADER_HEIGHT / 2 + PdfTextStyle.BRAND.sizePt * 0.35f
        texts += PdfText(content.brand, left, headerBaseline, PdfTextStyle.BRAND)
        texts += PdfText(content.code, right, headerBaseline, PdfTextStyle.CODE, alignEnd = true)
        var y = HEADER_HEIGHT + GAP

        fun row(r: PdfRow) {
            val baseline = y + ROW_HEIGHT * LINE_FACTOR
            if (r.highlight) {
                rects +=
                    PdfRect(left - HIGHLIGHT_PAD, y, right + HIGHLIGHT_PAD, y + ROW_HEIGHT, PdfBox.HIGHLIGHT)
            }
            val valueWidth = measure.width(r.value, PdfTextStyle.VALUE)
            val labelStyle = if (r.highlight) PdfTextStyle.LABEL_HIGHLIGHT else PdfTextStyle.LABEL
            val labelLines = wrap(r.label, contentWidth - valueWidth - GAP, labelStyle, measure)
            texts += PdfText(r.value, right, baseline, PdfTextStyle.VALUE, alignEnd = true)
            labelLines.forEachIndexed { i, line ->
                texts += PdfText(line, left, baseline + i * NOTE_LINE, labelStyle)
            }
            y += ROW_HEIGHT + (labelLines.size - 1) * NOTE_LINE
        }

        fun rule() {
            rects += PdfRect(left, y, right, y + 0.75f, PdfBox.RULE)
            y += GAP
        }

        content.meta.forEach(::row)
        y += GAP / 2
        if (photoAspect != null && photoAspect > 0f) {
            val height = minOf(contentWidth / photoAspect, PHOTO_MAX_HEIGHT)
            val width = height * photoAspect
            val x = left + (contentWidth - width) / 2
            rects += PdfRect(x, y, x + width, y + height, PdfBox.PHOTO)
            y += height + GAP
        }
        rule()
        content.dimensions.forEach(::row)
        y += GAP / 2
        rule()
        texts += PdfText(content.weightTitle, left, y + PdfTextStyle.SECTION.sizePt, PdfTextStyle.SECTION)
        y += ROW_HEIGHT
        content.weights.forEach(::row)
        y += GAP / 2
        wrap(content.note, contentWidth, PdfTextStyle.NOTE, measure).forEach { line ->
            texts += PdfText(line, left, y + PdfTextStyle.NOTE.sizePt, PdfTextStyle.NOTE)
            y += NOTE_LINE
        }
        y += GAP / 2
        rule()
        wrap(content.footer, contentWidth, PdfTextStyle.FOOTER, measure).forEach { line ->
            texts += PdfText(line, left, y + PdfTextStyle.FOOTER.sizePt, PdfTextStyle.FOOTER)
            y += NOTE_LINE
        }
        return TicketPdfLayout(PAGE_WIDTH, y + MARGIN, texts, rects)
    }

    /** Greedy word wrap of [text] into lines no wider than [maxWidth]; a single long word gets its own line. */
    fun wrap(text: String, maxWidth: Float, style: PdfTextStyle, measure: TextMeasure): List<String> {
        val words = text.split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return listOf("")
        val lines = mutableListOf<String>()
        var current = words.first()
        words.drop(1).forEach { word ->
            val candidate = "$current $word"
            if (measure.width(candidate, style) <= maxWidth) {
                current = candidate
            } else {
                lines += current
                current = word
            }
        }
        lines += current
        return lines
    }
}
