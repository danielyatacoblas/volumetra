package io.github.danielyatacoblas.volumetra.frames

import android.media.Image
import io.github.danielyatacoblas.volumetra.imaging.YuvPlanes
import io.github.danielyatacoblas.volumetra.spatial.DepthMap
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Copies platform images into plain arrays so the platform buffer can be closed at once. */
object ImageCopy {
    /** YUV_420_888 → [YuvPlanes]. Reuses [reuse] arrays when sizes match. */
    fun yuv(image: Image, reuse: YuvPlanes? = null): YuvPlanes {
        val planes = image.planes
        val y = copy(planes[0].buffer, reuse?.y)
        val u = copy(planes[1].buffer, reuse?.u)
        val v = copy(planes[2].buffer, reuse?.v)
        return YuvPlanes(
            width = image.width,
            height = image.height,
            y = y,
            u = u,
            v = v,
            yRowStride = planes[0].rowStride,
            uvRowStride = planes[1].rowStride,
            uvPixelStride = planes[1].pixelStride
        )
    }

    /** DEPTH16 (millimeters, little endian) plus optional Y8 confidence → [DepthMap]. */
    fun depth(depthImage: Image, confidenceImage: Image?): DepthMap {
        val w = depthImage.width
        val h = depthImage.height
        val plane = depthImage.planes[0]
        val buffer = plane.buffer.order(ByteOrder.LITTLE_ENDIAN)
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val out = ShortArray(w * h)
        for (row in 0 until h) {
            for (col in 0 until w) {
                out[row * w + col] = buffer.getShort(row * rowStride + col * pixelStride)
            }
        }
        val confidence = confidenceImage?.let { img ->
            val cp = img.planes[0]
            val cb = cp.buffer
            ByteArray(w * h) { i -> cb.get((i / w) * cp.rowStride + (i % w) * cp.pixelStride) }
        }
        return DepthMap(w, h, out, confidence)
    }

    private fun copy(buffer: ByteBuffer, reuse: ByteArray?): ByteArray {
        val dup = buffer.duplicate()
        dup.rewind()
        val size = dup.remaining()
        val out = if (reuse != null && reuse.size == size) reuse else ByteArray(size)
        dup.get(out)
        return out
    }
}
