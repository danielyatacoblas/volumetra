package io.github.danielyatacoblas.volumetra.spatial

/**
 * Row-major depth image. [depthMm] holds unsigned Z-depth in millimeters (0 = invalid);
 * [confidence] holds unsigned 0..255 values, or null when every pixel is fully trusted.
 */
class DepthMap(
    val width: Int,
    val height: Int,
    val depthMm: ShortArray,
    val confidence: ByteArray? = null
) {
    init {
        require(width > 0 && height > 0) { "Depth map size must be positive" }
        require(depthMm.size == width * height) { "depthMm size ${depthMm.size} != ${width * height}" }
        require(confidence == null || confidence.size == width * height) { "confidence size mismatch" }
    }

    /** Unsigned depth in millimeters at (x, y); 0 means invalid. */
    fun depthMmAt(x: Int, y: Int): Int = depthMm[y * width + x].toInt() and 0xFFFF

    /** Unsigned confidence 0..255 at (x, y); 255 when no confidence plane exists. */
    fun confidenceAt(x: Int, y: Int): Int = confidence?.let { it[y * width + x].toInt() and 0xFF } ?: 255
}
