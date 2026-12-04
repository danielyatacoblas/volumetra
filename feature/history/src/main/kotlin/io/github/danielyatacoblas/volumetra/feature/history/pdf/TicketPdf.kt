package io.github.danielyatacoblas.volumetra.feature.history.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.graphics.scale
import io.github.danielyatacoblas.volumetra.feature.history.R
import io.github.danielyatacoblas.volumetra.feature.history.data.TicketData
import io.github.danielyatacoblas.volumetra.feature.history.ui.modeLabelRes
import java.io.File
import java.io.OutputStream
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Renders a ticket to a one-page, receipt-sized PDF with [PdfDocument]: white paper,
 * graphite text and header, lime highlight on the chosen divisor (with bold text and a
 * graphite bar, so it still reads in black and white). No network, no extra library.
 */
object TicketPdf {
    private val Graphite = Color.rgb(0x10, 0x12, 0x14)
    private val Lime = Color.rgb(0xC6, 0xFF, 0x3D)
    private val Muted = Color.rgb(0x55, 0x5C, 0x63)
    private val Rule = Color.rgb(0xD5, 0xD8, 0xDB)

    /** Longest photo side drawn in the PDF, in pixels (about 2× the printed size: sharp but small). */
    private const val PHOTO_MAX_PX = 480
    private const val HIGHLIGHT_BAR = 2.5f
    private const val PHOTO_RADIUS = 6f

    /** Writes the ticket PDF for [ticket] into [dir] and returns the file. Call off the main thread. */
    fun write(context: Context, ticket: TicketData, versionName: String, dir: File): File {
        val locale = context.resources.configuration.locales[0] ?: Locale.ROOT
        val texts = texts(context)
        val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
            .format(Date(ticket.record.timestampMs))
        val mode = context.getString(modeLabelRes(ticket.record.mode))
        val content = TicketPdfContent.of(ticket, texts, locale, date, mode, versionName)
        val photo = ticket.record.photoPath?.let(::loadPhoto)
        val file = File(dir.apply { mkdirs() }, context.getString(R.string.pdf_file_name, ticket.code))
        try {
            file.outputStream().use { render(content, photo, it) }
        } finally {
            photo?.recycle()
        }
        return file
    }

    /** Draws [content] (and [photo], if any) as a single PDF page into [out]. */
    fun render(content: TicketPdfContent, photo: Bitmap?, out: OutputStream) {
        val paints = PdfTextStyle.entries.associateWith(::paintFor)
        val measure = TextMeasure { text, style -> paints.getValue(style).measureText(text) }
        val aspect = photo?.let { it.width.toFloat() / it.height }
        val layout = TicketPdfLayoutEngine.layout(content, aspect, measure)
        val document = PdfDocument()
        try {
            val info = PdfDocument.PageInfo.Builder(layout.width.roundToInt(), layout.height.roundToInt(), 1).create()
            val page = document.startPage(info)
            draw(page.canvas, layout, photo, paints)
            document.finishPage(page)
            document.writeTo(out)
        } finally {
            document.close()
        }
    }

    private fun draw(canvas: Canvas, layout: TicketPdfLayout, photo: Bitmap?, paints: Map<PdfTextStyle, Paint>) {
        canvas.drawColor(Color.WHITE)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        layout.rects.forEach { r ->
            val rect = RectF(r.left, r.top, r.right, r.bottom)
            when (r.kind) {
                PdfBox.HEADER -> canvas.drawRect(rect, fill.apply { color = Graphite })

                PdfBox.HIGHLIGHT -> {
                    canvas.drawRect(rect, fill.apply { color = Lime })
                    canvas.drawRect(
                        RectF(r.left, r.top, r.left + HIGHLIGHT_BAR, r.bottom),
                        fill.apply {
                            color =
                                Graphite
                        }
                    )
                }

                PdfBox.RULE -> canvas.drawRect(rect, fill.apply { color = Rule })

                PdfBox.PHOTO -> if (photo != null) {
                    canvas.save()
                    canvas.clipPath(Path().apply { addRoundRect(rect, PHOTO_RADIUS, PHOTO_RADIUS, Path.Direction.CW) })
                    canvas.drawBitmap(photo, null, rect, Paint(Paint.FILTER_BITMAP_FLAG))
                    canvas.restore()
                }
            }
        }
        layout.texts.forEach { t ->
            val paint = paints.getValue(t.style)
            val x = if (t.alignEnd) t.x - paint.measureText(t.text) else t.x
            canvas.drawText(t.text, x, t.baseline, paint)
        }
    }

    private fun paintFor(style: PdfTextStyle) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = style.sizePt
        typeface = Typeface.create(Typeface.SANS_SERIF, if (style.bold) Typeface.BOLD else Typeface.NORMAL)
        color = when (style) {
            PdfTextStyle.BRAND -> Lime
            PdfTextStyle.CODE -> Color.WHITE
            PdfTextStyle.LABEL, PdfTextStyle.NOTE, PdfTextStyle.FOOTER -> Muted
            PdfTextStyle.VALUE, PdfTextStyle.SECTION, PdfTextStyle.LABEL_HIGHLIGHT -> Graphite
        }
    }

    /** Decodes [path] downsampled, then scales so the longest side is at most [PHOTO_MAX_PX]. */
    private fun loadPhoto(path: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= PHOTO_MAX_PX) sample *= 2
        val decoded =
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val longest = maxOf(decoded.width, decoded.height)
        if (longest <= PHOTO_MAX_PX) return decoded
        val factor = PHOTO_MAX_PX.toFloat() / longest
        return decoded.scale((decoded.width * factor).roundToInt(), (decoded.height * factor).roundToInt()).also {
            if (it !== decoded) decoded.recycle()
        }
    }

    private fun texts(context: Context) = TicketPdfTexts(
        brand = context.getString(R.string.ticket_brand),
        date = context.getString(R.string.pdf_date),
        mode = context.getString(R.string.pdf_mode),
        length = context.getString(R.string.ticket_length),
        width = context.getString(R.string.ticket_width),
        height = context.getString(R.string.ticket_height),
        volume = context.getString(R.string.ticket_volume),
        volumetricWeight = context.getString(R.string.ticket_volumetric_weight),
        divisor = context.getString(R.string.ticket_divisor),
        valueCm = context.getString(R.string.history_value_cm),
        billingNote = context.getString(R.string.ticket_billing_note),
        footer = context.getString(R.string.pdf_footer)
    )
}
