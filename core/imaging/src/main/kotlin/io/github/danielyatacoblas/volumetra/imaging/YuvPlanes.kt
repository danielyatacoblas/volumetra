package io.github.danielyatacoblas.volumetra.imaging

/**
 * Copy of a YUV_420_888 frame. Chroma is subsampled 2x2.
 *
 * [uvPixelStride] 1 means planar (I420); 2 means semi-planar (NV21/NV12-like), where [u] and [v]
 * may be offset views of the same interleaved data. Index of chroma sample (cx, cy) is
 * `cy * uvRowStride + cx * uvPixelStride` in both [u] and [v].
 */
class YuvPlanes(
    val width: Int,
    val height: Int,
    val y: ByteArray,
    val u: ByteArray,
    val v: ByteArray,
    val yRowStride: Int,
    val uvRowStride: Int,
    val uvPixelStride: Int
) {
    init {
        require(width > 0 && height > 0) { "Invalid size ${width}x$height" }
        require(yRowStride >= width) { "yRowStride $yRowStride < width $width" }
        require(uvPixelStride >= 1) { "uvPixelStride must be >= 1" }
        require(uvRowStride >= 1) { "uvRowStride must be >= 1" }
        val minY = (height - 1) * yRowStride + width
        require(y.size >= minY) { "Y plane too small: ${y.size} < $minY" }
        val minUv = (chromaHeight(height) - 1) * uvRowStride + (chromaWidth(width) - 1) * uvPixelStride + 1
        require(u.size >= minUv) { "U plane too small: ${u.size} < $minUv" }
        require(v.size >= minUv) { "V plane too small: ${v.size} < $minUv" }
    }

    companion object {
        /** Chroma columns for a luma width (rounded up). */
        fun chromaWidth(width: Int): Int = (width + 1) / 2

        /** Chroma rows for a luma height (rounded up). */
        fun chromaHeight(height: Int): Int = (height + 1) / 2

        /** Builds planes from a packed I420 buffer: Y (w*h), then U, then V (each cw*ch). */
        fun fromI420(width: Int, height: Int, data: ByteArray): YuvPlanes {
            val ySize = width * height
            val cSize = chromaWidth(width) * chromaHeight(height)
            require(data.size >= ySize + 2 * cSize) { "I420 buffer too small: ${data.size}" }
            return YuvPlanes(
                width = width,
                height = height,
                y = data.copyOfRange(0, ySize),
                u = data.copyOfRange(ySize, ySize + cSize),
                v = data.copyOfRange(ySize + cSize, ySize + 2 * cSize),
                yRowStride = width,
                uvRowStride = chromaWidth(width),
                uvPixelStride = 1
            )
        }

        /** Builds planes from a packed NV21 buffer: Y (w*h), then interleaved V/U (2*cw*ch). */
        fun fromNv21(width: Int, height: Int, data: ByteArray): YuvPlanes {
            val ySize = width * height
            val vuSize = 2 * chromaWidth(width) * chromaHeight(height)
            require(data.size >= ySize + vuSize) { "NV21 buffer too small: ${data.size}" }
            return YuvPlanes(
                width = width,
                height = height,
                y = data.copyOfRange(0, ySize),
                u = data.copyOfRange(ySize + 1, ySize + vuSize),
                v = data.copyOfRange(ySize, ySize + vuSize - 1),
                yRowStride = width,
                uvRowStride = 2 * chromaWidth(width),
                uvPixelStride = 2
            )
        }
    }
}
