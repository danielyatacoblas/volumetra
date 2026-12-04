package io.github.danielyatacoblas.volumetra.imaging

import kotlin.math.floor
import kotlin.math.min

/**
 * Letterboxes an [RgbImage] into a square NHWC RGB tensor with bilinear resize.
 *
 * Padding is written as raw 0 in every [format] (0f for float formats, 0 for UINT8).
 * The output array is allocated once and reused on every [process] call (same instance).
 *
 * Not thread-safe: confine each instance to one thread (e.g. the analysis executor).
 */
class ModelInputPreprocessor(val inputSize: Int, val format: InputFormat) {
    private val floatOut: FloatArray?
    private val byteOut: ByteArray?

    private val x0 = IntArray(inputSize)
    private val x1 = IntArray(inputSize)
    private val xFrac = FloatArray(inputSize)
    private val xInside = BooleanArray(inputSize)
    private val y0 = IntArray(inputSize)
    private val y1 = IntArray(inputSize)
    private val yFrac = FloatArray(inputSize)
    private val yInside = BooleanArray(inputSize)
    private var cachedTransform: LetterboxTransform? = null

    init {
        require(inputSize > 0) { "inputSize must be > 0" }
        val length = inputSize * inputSize * CHANNELS
        if (format == InputFormat.UINT8) {
            floatOut = null
            byteOut = ByteArray(length)
        } else {
            floatOut = FloatArray(length)
            byteOut = null
        }
    }

    /** Fills the reused output array from [src] and returns it with its letterbox transform. */
    fun process(src: RgbImage): PreprocessResult {
        val transform = prepare(src.width, src.height)
        val argb = src.argb
        val sw = src.width
        val rowLength = inputSize * CHANNELS
        var o = 0
        for (dy in 0 until inputSize) {
            if (!yInside[dy]) {
                fillZero(o, o + rowLength)
                o += rowLength
                continue
            }
            val r0 = y0[dy] * sw
            val r1 = y1[dy] * sw
            val fy = yFrac[dy]
            for (dx in 0 until inputSize) {
                if (!xInside[dx]) {
                    fillZero(o, o + CHANNELS)
                    o += CHANNELS
                    continue
                }
                val fx = xFrac[dx]
                val c00 = argb[r0 + x0[dx]]
                val c01 = argb[r0 + x1[dx]]
                val c10 = argb[r1 + x0[dx]]
                val c11 = argb[r1 + x1[dx]]
                put(o, bilinear(c00, c01, c10, c11, 16, fx, fy))
                put(o + 1, bilinear(c00, c01, c10, c11, 8, fx, fy))
                put(o + 2, bilinear(c00, c01, c10, c11, 0, fx, fy))
                o += CHANNELS
            }
        }
        return PreprocessResult(floatOut, byteOut, transform, inputSize)
    }

    private fun prepare(srcWidth: Int, srcHeight: Int): LetterboxTransform {
        val cached = cachedTransform
        if (cached != null && cached.srcWidth == srcWidth && cached.srcHeight == srcHeight) return cached
        val t = LetterboxTransform.of(srcWidth, srcHeight, inputSize)
        fillAxis(t.padX, t.scale, srcWidth, x0, x1, xFrac, xInside)
        fillAxis(t.padY, t.scale, srcHeight, y0, y1, yFrac, yInside)
        cachedTransform = t
        return t
    }

    private fun fillAxis(
        pad: Double,
        scale: Double,
        srcLength: Int,
        i0: IntArray,
        i1: IntArray,
        frac: FloatArray,
        inside: BooleanArray
    ) {
        val contentEnd = pad + srcLength * scale
        val maxIndex = (srcLength - 1).toDouble()
        for (d in 0 until inputSize) {
            val center = d + 0.5
            inside[d] = center >= pad && center < contentEnd
            val s = ((center - pad) / scale - 0.5).coerceIn(0.0, maxIndex)
            val lo = floor(s).toInt()
            i0[d] = lo
            i1[d] = min(lo + 1, srcLength - 1)
            frac[d] = (s - lo).toFloat()
        }
    }

    private fun fillZero(from: Int, to: Int) {
        floatOut?.fill(0f, from, to)
        byteOut?.fill(0, from, to)
    }

    private fun put(index: Int, value: Float) {
        when (format) {
            InputFormat.UINT8 -> {
                val v = (value + 0.5f).toInt().coerceIn(0, 255)
                byteOut?.set(index, v.toByte())
            }

            InputFormat.FLOAT32_0_1 -> floatOut?.set(index, value / 255f)

            InputFormat.FLOAT32_MINUS1_1 -> floatOut?.set(index, value / 127.5f - 1f)
        }
    }

    private fun bilinear(c00: Int, c01: Int, c10: Int, c11: Int, shift: Int, fx: Float, fy: Float): Float {
        val a = ((c00 shr shift) and 0xFF).toFloat()
        val b = ((c01 shr shift) and 0xFF).toFloat()
        val c = ((c10 shr shift) and 0xFF).toFloat()
        val d = ((c11 shr shift) and 0xFF).toFloat()
        val top = a + (b - a) * fx
        val bottom = c + (d - c) * fx
        return top + (bottom - top) * fy
    }

    private companion object {
        const val CHANNELS = 3
    }
}
