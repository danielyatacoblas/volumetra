package io.github.danielyatacoblas.volumetra

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasureMode
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasurementRecord
import io.github.danielyatacoblas.volumetra.feature.history.data.TicketData
import io.github.danielyatacoblas.volumetra.feature.history.pdf.TicketPdf
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith

/** Generates the ticket PDF on the device and opens it with the platform renderer. */
@RunWith(AndroidJUnit4::class)
class TicketPdfInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "exports-test")

    private fun record(photo: File?) = MeasurementRecord(
        id = "pdf-test-0001",
        timestampMs = 1_764_806_400_000L,
        lengthCm = 40.0,
        widthCm = 30.2,
        heightCm = 20.1,
        volumetricKg = 4.86,
        divisor = 5000,
        mode = MeasureMode.DEMO,
        accelerator = "CPU",
        photoPath = photo?.absolutePath
    )

    private fun assertOnePage(file: File) {
        assertThat(file.exists()).isTrue()
        assertThat(file.length()).isGreaterThan(0L)
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer -> assertThat(renderer.pageCount).isEqualTo(1) }
        }
    }

    @Test
    fun sampleTicketIsANonEmptySinglePagePdf() {
        val file = TicketPdf.write(context, TicketData.of(record(null)), "0.3.0-test", dir)
        assertOnePage(file)
    }

    @Test
    fun ticketWithPhotoIsStillOnePageAndSmall() {
        val photo = File(dir.apply { mkdirs() }, "photo.jpg")
        val bitmap = Bitmap.createBitmap(1280, 960, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(200, 155, 99))
        }
        photo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        val file = TicketPdf.write(context, TicketData.of(record(photo)), "0.3.0-test", dir)
        assertOnePage(file)
        assertThat(file.length()).isLessThan(300L * 1024)
    }
}
