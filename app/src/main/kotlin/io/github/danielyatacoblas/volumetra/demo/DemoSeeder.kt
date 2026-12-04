package io.github.danielyatacoblas.volumetra.demo

import android.graphics.Bitmap
import io.github.danielyatacoblas.volumetra.feature.history.data.HistoryStore
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasureMode
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasurementRecord
import io.github.danielyatacoblas.volumetra.fixtures.CameraRigs
import io.github.danielyatacoblas.volumetra.fixtures.SyntheticBox
import io.github.danielyatacoblas.volumetra.fixtures.SyntheticScene
import io.github.danielyatacoblas.volumetra.spatial.BoxDimensions
import io.github.danielyatacoblas.volumetra.spatial.Intrinsics
import io.github.danielyatacoblas.volumetra.spatial.Vec3
import io.github.danielyatacoblas.volumetra.spatial.VolumetricWeight
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Realistic sample history for demos and screenshots: common courier box sizes with
 * ray-traced photos. Only used when the history is empty and the user asks for it.
 */
object DemoSeeder {
    private data class Sample(
        val l: Double,
        val w: Double,
        val h: Double,
        val hoursAgo: Double,
        val mode: MeasureMode,
        val acc: String
    )

    private val samples = listOf(
        Sample(40.0, 30.2, 20.1, 0.3, MeasureMode.AR_DEPTH, "NPU"),
        Sample(60.4, 40.1, 39.8, 1.2, MeasureMode.AR_DEPTH, "NPU"),
        Sample(30.0, 20.3, 15.2, 2.5, MeasureMode.AR_PLANE, "GPU"),
        Sample(50.2, 35.0, 25.1, 5.0, MeasureMode.AR_DEPTH, "NPU"),
        Sample(25.1, 25.0, 24.8, 20.0, MeasureMode.REFERENCE_CARD, "CPU"),
        Sample(45.0, 30.1, 10.2, 26.0, MeasureMode.AR_DEPTH, "GPU"),
        Sample(80.3, 50.0, 30.2, 30.0, MeasureMode.AR_DEPTH, "NPU"),
        Sample(35.2, 25.0, 12.1, 49.0, MeasureMode.AR_DEPTH, "NPU")
    )

    private const val CM_PER_M = 100.0
    private const val MS_PER_HOUR = 3_600_000L
    private const val THUMB_W = 320
    private const val THUMB_H = 240
    private const val JPEG_QUALITY = 88

    /** Seeds the store if empty. Returns an export cutoff (older records count as exported), or null. */
    suspend fun seedIfEmpty(store: HistoryStore, photosDir: File): Long? {
        store.load()
        if (store.records.value.isNotEmpty()) return null
        val now = System.currentTimeMillis()
        val k = Intrinsics(THUMB_W * 0.9, THUMB_W * 0.9, THUMB_W / 2.0, THUMB_H / 2.0, THUMB_W, THUMB_H)
        samples.forEachIndexed { i, s ->
            val id = UUID.nameUUIDFromBytes("volumetra-demo-$i".toByteArray()).toString()
            val photo = withContext(Dispatchers.Default) { render(s, k) }
            val file = File(photosDir, "$id.jpg")
            withContext(Dispatchers.IO) {
                file.outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            }
            val dims = BoxDimensions(s.l / CM_PER_M, s.w / CM_PER_M, s.h / CM_PER_M)
            store.add(
                MeasurementRecord(
                    id = id,
                    timestampMs = now - (s.hoursAgo * MS_PER_HOUR).toLong(),
                    lengthCm = s.l,
                    widthCm = s.w,
                    heightCm = s.h,
                    volumetricKg = VolumetricWeight.kg(dims),
                    divisor = VolumetricWeight.DEFAULT_DIVISOR,
                    mode = s.mode,
                    accelerator = s.acc,
                    thermalStatus = "NONE",
                    photoPath = file.absolutePath
                )
            )
        }
        // Everything measured more than ~4 h ago has already been exported.
        return now - 4 * MS_PER_HOUR
    }

    private fun render(s: Sample, k: Intrinsics): Bitmap {
        val box = SyntheticBox(
            Vec3.ZERO,
            s.l / CM_PER_M,
            s.w / CM_PER_M,
            s.h / CM_PER_M,
            yawRad =
                0.3 + s.hoursAgo % 0.5
        )
        val size = maxOf(box.lengthM, box.widthM, box.heightM)
        val eye = Vec3(size * 0.9, size * 1.05 + box.heightM, size * 1.4)
        val pose = CameraRigs.lookAt(eye, Vec3(0.0, box.heightM * 0.45, 0.0))
        val argb = SceneShader.render(SyntheticScene(boxes = listOf(box)), k, pose)
        return Bitmap.createBitmap(argb, k.width, k.height, Bitmap.Config.ARGB_8888)
    }
}
