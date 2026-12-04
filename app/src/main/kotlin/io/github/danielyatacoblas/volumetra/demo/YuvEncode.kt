package io.github.danielyatacoblas.volumetra.demo

import io.github.danielyatacoblas.volumetra.imaging.YuvPlanes

/** ARGB → planar I420 (BT.601 full range), so the demo exercises the real YUV→RGB stage. */
object YuvEncode {
    fun fromArgb(width: Int, height: Int, argb: IntArray): YuvPlanes {
        val cw = (width + 1) / 2
        val ch = (height + 1) / 2
        val y = ByteArray(width * height)
        val u = ByteArray(cw * ch)
        val v = ByteArray(cw * ch)
        for (row in 0 until height) {
            for (col in 0 until width) {
                val c = argb[row * width + col]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                y[row * width + col] = clamp((77 * r + 150 * g + 29 * b) shr 8).toByte()
                if (row % 2 == 0 && col % 2 == 0) {
                    val i = (row / 2) * cw + col / 2
                    u[i] = clamp(((-43 * r - 85 * g + 128 * b) shr 8) + 128).toByte()
                    v[i] = clamp(((128 * r - 107 * g - 21 * b) shr 8) + 128).toByte()
                }
            }
        }
        return YuvPlanes(width, height, y, u, v, width, cw, 1)
    }

    private fun clamp(x: Int) = x.coerceIn(0, 255)
}
