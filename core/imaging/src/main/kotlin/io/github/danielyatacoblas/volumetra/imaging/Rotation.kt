package io.github.danielyatacoblas.volumetra.imaging

/** Clockwise rotation of [RgbImage] by 0, 90, 180 or 270 degrees. */
object Rotation {
    /**
     * Rotates [src] clockwise by [degrees] (0, 90, 180 or 270; others throw [IllegalArgumentException]).
     *
     * Writes into [reuse] when it holds at least `width * height` entries and is not `src.argb`;
     * otherwise allocates. Degrees 0 returns a copy.
     */
    fun rotate(src: RgbImage, degrees: Int, reuse: IntArray? = null): RgbImage {
        require(degrees == 0 || degrees == 90 || degrees == 180 || degrees == 270) {
            "Unsupported rotation: $degrees"
        }
        val w = src.width
        val h = src.height
        val n = w * h
        val out = if (reuse != null && reuse.size >= n && reuse !== src.argb) reuse else IntArray(n)
        val s = src.argb
        when (degrees) {
            0 -> s.copyInto(out, 0, 0, n)

            90 -> {
                // (x, y) -> (h - 1 - y, x) in a h x w image.
                for (y in 0 until h) {
                    val rowBase = y * w
                    val dstCol = h - 1 - y
                    for (x in 0 until w) {
                        out[x * h + dstCol] = s[rowBase + x]
                    }
                }
            }

            180 -> {
                for (i in 0 until n) {
                    out[n - 1 - i] = s[i]
                }
            }

            else -> {
                // 270: (x, y) -> (y, w - 1 - x) in a h x w image.
                for (y in 0 until h) {
                    val rowBase = y * w
                    for (x in 0 until w) {
                        out[(w - 1 - x) * h + y] = s[rowBase + x]
                    }
                }
            }
        }
        val swap = degrees == 90 || degrees == 270
        return RgbImage(if (swap) h else w, if (swap) w else h, out)
    }
}
