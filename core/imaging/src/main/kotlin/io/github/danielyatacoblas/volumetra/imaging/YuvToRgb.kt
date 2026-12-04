package io.github.danielyatacoblas.volumetra.imaging

/**
 * BT.601 YUV_420_888 to ARGB_8888 conversion with 16-bit fixed-point integer math.
 *
 * Alpha is always 0xFF; channels are clamped to 0..255.
 */
object YuvToRgb {
    private const val SHIFT = 16
    private const val ROUND = 1 shl (SHIFT - 1)

    // FULL range (JPEG): R = Y + 1.402 V'; G = Y - 0.344136 U' - 0.714136 V'; B = Y + 1.772 U'.
    private const val FULL_RV = 91881
    private const val FULL_GU = 22554
    private const val FULL_GV = 46802
    private const val FULL_BU = 116130

    // LIMITED range: Y'' = 1.164383 (Y - 16); R = Y'' + 1.596027 V'; G = Y'' - 0.391762 U' - 0.812968 V';
    // B = Y'' + 2.017232 U'.
    private const val LIM_Y = 76309
    private const val LIM_RV = 104597
    private const val LIM_GU = 25675
    private const val LIM_GV = 53279
    private const val LIM_BU = 132201

    /** Converts [src] into [out] (size >= width * height), row-major, stride = width. */
    fun convert(src: YuvPlanes, out: IntArray, range: ColorRange = ColorRange.FULL) {
        val w = src.width
        val h = src.height
        require(out.size >= w * h) { "out too small: ${out.size} < ${w * h}" }
        val yPlane = src.y
        val uPlane = src.u
        val vPlane = src.v
        val yStride = src.yRowStride
        val uvStride = src.uvRowStride
        val uvPixel = src.uvPixelStride
        val limited = range == ColorRange.LIMITED
        var outIndex = 0
        for (row in 0 until h) {
            val yBase = row * yStride
            val uvBase = (row shr 1) * uvStride
            for (col in 0 until w) {
                val luma = yPlane[yBase + col].toInt() and 0xFF
                val uvIndex = uvBase + (col shr 1) * uvPixel
                val cb = (uPlane[uvIndex].toInt() and 0xFF) - 128
                val cr = (vPlane[uvIndex].toInt() and 0xFF) - 128
                val r: Int
                val g: Int
                val b: Int
                if (limited) {
                    val ys = LIM_Y * (luma - 16)
                    r = ys + LIM_RV * cr
                    g = ys - LIM_GU * cb - LIM_GV * cr
                    b = ys + LIM_BU * cb
                } else {
                    val ys = luma shl SHIFT
                    r = ys + FULL_RV * cr
                    g = ys - FULL_GU * cb - FULL_GV * cr
                    b = ys + FULL_BU * cb
                }
                out[outIndex++] = (0xFF shl 24) or (toChannel(r) shl 16) or (toChannel(g) shl 8) or toChannel(b)
            }
        }
    }

    /** Converts [src] into a new [RgbImage]. */
    fun convert(src: YuvPlanes, range: ColorRange = ColorRange.FULL): RgbImage {
        val out = IntArray(src.width * src.height)
        convert(src, out, range)
        return RgbImage(src.width, src.height, out)
    }

    private fun toChannel(fixed: Int): Int {
        val value = (fixed + ROUND) shr SHIFT
        return when {
            value < 0 -> 0
            value > 255 -> 255
            else -> value
        }
    }
}
