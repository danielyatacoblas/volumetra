package io.github.danielyatacoblas.volumetra.imaging

import kotlin.math.min

/**
 * Aspect-preserving resize of a `srcWidth x srcHeight` image into a square `dstSize` model input,
 * centered with padding [padX]/[padY] (model pixels). Source pixel = (model pixel - pad) / [scale].
 */
data class LetterboxTransform(
    val srcWidth: Int,
    val srcHeight: Int,
    val dstSize: Int,
    val scale: Double,
    val padX: Double,
    val padY: Double
) {
    /** Maps model-input pixels to source pixels (not clamped). */
    fun modelToSource(xModelPx: Double, yModelPx: Double): Pair<Double, Double> =
        Pair((xModelPx - padX) / scale, (yModelPx - padY) / scale)

    /** Maps model-normalized (0..1) to source-normalized (0..1), clamped to 0..1. */
    fun modelNormToSourceNorm(x: Double, y: Double): Pair<Double, Double> {
        val (sx, sy) = modelToSource(x * dstSize, y * dstSize)
        return Pair((sx / srcWidth).coerceIn(0.0, 1.0), (sy / srcHeight).coerceIn(0.0, 1.0))
    }

    /** Maps model-input pixels to source-normalized (0..1), clamped to 0..1. */
    fun modelPxToSourceNorm(xModelPx: Double, yModelPx: Double): Pair<Double, Double> {
        val (sx, sy) = modelToSource(xModelPx, yModelPx)
        return Pair((sx / srcWidth).coerceIn(0.0, 1.0), (sy / srcHeight).coerceIn(0.0, 1.0))
    }

    companion object {
        /** Builds the centered, aspect-preserving letterbox from source size to a square [dstSize]. */
        fun of(srcWidth: Int, srcHeight: Int, dstSize: Int): LetterboxTransform {
            require(srcWidth > 0 && srcHeight > 0 && dstSize > 0) {
                "Invalid sizes ${srcWidth}x$srcHeight -> $dstSize"
            }
            val scale = min(dstSize.toDouble() / srcWidth, dstSize.toDouble() / srcHeight)
            val padX = (dstSize - srcWidth * scale) / 2.0
            val padY = (dstSize - srcHeight * scale) / 2.0
            return LetterboxTransform(srcWidth, srcHeight, dstSize, scale, padX, padY)
        }
    }
}
