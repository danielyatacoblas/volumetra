package io.github.danielyatacoblas.volumetra.imaging

/**
 * Packed ARGB_8888 image, row-major, stride = [width].
 *
 * [argb] may be larger than `width * height` (reused buffers); only the first `width * height` entries are valid.
 */
class RgbImage(val width: Int, val height: Int, val argb: IntArray) {
    init {
        require(width > 0 && height > 0) { "Invalid size ${width}x$height" }
        require(argb.size >= width * height) { "argb too small: ${argb.size} < ${width * height}" }
    }

    /** Returns the ARGB pixel at (x, y). */
    operator fun get(x: Int, y: Int): Int = argb[y * width + x]
}
