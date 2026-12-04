package io.github.danielyatacoblas.volumetra.imaging

import com.google.common.truth.Truth.assertThat
import kotlin.random.Random
import org.junit.Assert.assertThrows
import org.junit.Test

class YuvToRgbTest {

    private fun red(p: Int): Int = (p shr 16) and 0xFF

    private fun green(p: Int): Int = (p shr 8) and 0xFF

    private fun blue(p: Int): Int = p and 0xFF

    private fun alpha(p: Int): Int = (p ushr 24) and 0xFF

    /** Planar I420 with per-pixel luma and per-chroma-block (u, v). */
    private fun planar(w: Int, h: Int, lumaAt: (Int, Int) -> Int, chromaAt: (Int, Int) -> Pair<Int, Int>): YuvPlanes {
        val cw = (w + 1) / 2
        val ch = (h + 1) / 2
        val data = ByteArray(w * h + 2 * cw * ch)
        for (y in 0 until h) {
            for (x in 0 until w) {
                data[y * w + x] = lumaAt(x, y).toByte()
            }
        }
        for (cy in 0 until ch) {
            for (cx in 0 until cw) {
                val (u, v) = chromaAt(cx, cy)
                data[w * h + cy * cw + cx] = u.toByte()
                data[w * h + cw * ch + cy * cw + cx] = v.toByte()
            }
        }
        return YuvPlanes.fromI420(w, h, data)
    }

    /** Semi-planar NV21-like (V first, pixelStride 2) with row padding filled with garbage. */
    private fun semiPlanar(
        w: Int,
        h: Int,
        pad: Int,
        lumaAt: (Int, Int) -> Int,
        chromaAt: (Int, Int) -> Pair<Int, Int>
    ): YuvPlanes {
        val cw = (w + 1) / 2
        val ch = (h + 1) / 2
        val yStride = w + pad
        val y = ByteArray(yStride * h) { 0x55 }
        for (row in 0 until h) {
            for (x in 0 until w) {
                y[row * yStride + x] = lumaAt(x, row).toByte()
            }
        }
        val uvStride = 2 * cw + pad
        val vu = ByteArray(uvStride * ch) { 0x33 }
        for (cy in 0 until ch) {
            for (cx in 0 until cw) {
                val (u, v) = chromaAt(cx, cy)
                vu[cy * uvStride + 2 * cx] = v.toByte()
                vu[cy * uvStride + 2 * cx + 1] = u.toByte()
            }
        }
        return YuvPlanes(
            width = w,
            height = h,
            y = y,
            u = vu.copyOfRange(1, vu.size),
            v = vu.copyOfRange(0, vu.size - 1),
            yRowStride = yStride,
            uvRowStride = uvStride,
            uvPixelStride = 2
        )
    }

    private fun solid(w: Int, h: Int, y: Int, u: Int, v: Int): YuvPlanes =
        planar(w, h, { _, _ -> y }, { _, _ -> u to v })

    private fun assertRgb(p: Int, r: Int, g: Int, b: Int, tolerance: Int = 2) {
        assertThat(alpha(p)).isEqualTo(255)
        assertThat(red(p)).isIn(maxOf(0, r - tolerance)..minOf(255, r + tolerance))
        assertThat(green(p)).isIn(maxOf(0, g - tolerance)..minOf(255, g + tolerance))
        assertThat(blue(p)).isIn(maxOf(0, b - tolerance)..minOf(255, b + tolerance))
    }

    @Test
    fun fullWhite() {
        val img = YuvToRgb.convert(solid(4, 4, 255, 128, 128))
        img.argb.forEach { assertThat(it).isEqualTo(0xFFFFFFFF.toInt()) }
    }

    @Test
    fun fullBlack() {
        val img = YuvToRgb.convert(solid(4, 4, 0, 128, 128))
        img.argb.forEach { assertThat(it).isEqualTo(0xFF000000.toInt()) }
    }

    @Test
    fun fullMidGray() {
        val img = YuvToRgb.convert(solid(2, 2, 128, 128, 128))
        img.argb.forEach { assertRgb(it, 128, 128, 128, tolerance = 0) }
    }

    @Test
    fun fullRed() {
        val img = YuvToRgb.convert(solid(2, 2, 76, 85, 255))
        assertRgb(img[0, 0], 255, 0, 0)
    }

    @Test
    fun fullGreen() {
        val img = YuvToRgb.convert(solid(2, 2, 150, 44, 21))
        assertRgb(img[1, 1], 0, 255, 0)
    }

    @Test
    fun fullBlue() {
        val img = YuvToRgb.convert(solid(2, 2, 29, 255, 107))
        assertRgb(img[0, 1], 0, 0, 255)
    }

    @Test
    fun semiPlanarWithPaddingDecodesPerBlockColors() {
        // 4x2: left chroma block red, right chroma block blue.
        val src = semiPlanar(
            w = 4,
            h = 2,
            pad = 6,
            lumaAt = { x, _ -> if (x < 2) 76 else 29 },
            chromaAt = { cx, _ -> if (cx == 0) 85 to 255 else 255 to 107 }
        )
        val img = YuvToRgb.convert(src)
        assertRgb(img[0, 0], 255, 0, 0)
        assertRgb(img[1, 1], 255, 0, 0)
        assertRgb(img[2, 0], 0, 0, 255)
        assertRgb(img[3, 1], 0, 0, 255)
    }

    @Test
    fun semiPlanarGreenAndWhite() {
        val src = semiPlanar(
            w = 2,
            h = 4,
            pad = 3,
            lumaAt = { _, y -> if (y < 2) 150 else 255 },
            chromaAt = { _, cy -> if (cy == 0) 44 to 21 else 128 to 128 }
        )
        val img = YuvToRgb.convert(src)
        assertRgb(img[0, 0], 0, 255, 0)
        assertRgb(img[1, 3], 255, 255, 255, tolerance = 0)
    }

    @Test
    fun planarAndSemiPlanarMatchOnRandomFrame() {
        val rnd = Random(42)
        val w = 7
        val h = 5
        val luma = IntArray(w * h) { rnd.nextInt(256) }
        val chroma = Array(4 * 3) { rnd.nextInt(256) to rnd.nextInt(256) }
        val lumaAt = { x: Int, y: Int -> luma[y * w + x] }
        val chromaAt = { cx: Int, cy: Int -> chroma[cy * 4 + cx] }
        val a = YuvToRgb.convert(planar(w, h, lumaAt, chromaAt))
        val b = YuvToRgb.convert(semiPlanar(w, h, 5, lumaAt, chromaAt))
        assertThat(a.argb.toList()).isEqualTo(b.argb.toList())
    }

    @Test
    fun fromNv21MatchesPlanar() {
        // 2x2, one chroma sample: NV21 = Y0..Y3, V, U.
        val nv21 = byteArrayOf(76, 76, 76, 76, 255.toByte(), 85)
        val img = YuvToRgb.convert(YuvPlanes.fromNv21(2, 2, nv21))
        assertRgb(img[1, 0], 255, 0, 0)
    }

    @Test
    fun limitedWhiteAndBlack() {
        val white = YuvToRgb.convert(solid(2, 2, 235, 128, 128), ColorRange.LIMITED)
        val black = YuvToRgb.convert(solid(2, 2, 16, 128, 128), ColorRange.LIMITED)
        assertRgb(white[0, 0], 255, 255, 255, tolerance = 0)
        assertRgb(black[0, 0], 0, 0, 0, tolerance = 0)
    }

    @Test
    fun limitedRed() {
        val img = YuvToRgb.convert(solid(2, 2, 81, 90, 240), ColorRange.LIMITED)
        assertRgb(img[0, 0], 255, 0, 0)
    }

    @Test
    fun fullAndLimitedDiffer() {
        val src = solid(2, 2, 16, 128, 128)
        val full = YuvToRgb.convert(src, ColorRange.FULL)
        val limited = YuvToRgb.convert(src, ColorRange.LIMITED)
        assertRgb(full[0, 0], 16, 16, 16, tolerance = 0)
        assertRgb(limited[0, 0], 0, 0, 0, tolerance = 0)
    }

    @Test
    fun limitedClampsAboveWhite() {
        val img = YuvToRgb.convert(solid(2, 2, 255, 128, 128), ColorRange.LIMITED)
        assertRgb(img[0, 0], 255, 255, 255, tolerance = 0)
    }

    @Test
    fun oddSizeUsesLastChromaBlock() {
        // 3x3 -> chroma 2x2; only block (1, 1) is red, rest neutral gray.
        val src = planar(
            w = 3,
            h = 3,
            lumaAt = { x, y -> if (x == 2 && y == 2) 76 else 128 },
            chromaAt = { cx, cy -> if (cx == 1 && cy == 1) 85 to 255 else 128 to 128 }
        )
        val img = YuvToRgb.convert(src)
        assertThat(img.width).isEqualTo(3)
        assertThat(img.height).isEqualTo(3)
        assertRgb(img[2, 2], 255, 0, 0)
        assertRgb(img[0, 0], 128, 128, 128, tolerance = 0)
        assertRgb(img[1, 1], 128, 128, 128, tolerance = 0)
    }

    @Test
    fun outTooSmallThrows() {
        val src = solid(4, 4, 0, 128, 128)
        assertThrows(IllegalArgumentException::class.java) {
            YuvToRgb.convert(src, IntArray(15))
        }
    }

    @Test
    fun outLargerThanNeededIsAccepted() {
        val src = solid(2, 2, 255, 128, 128)
        val out = IntArray(10)
        YuvToRgb.convert(src, out)
        assertThat(out[3]).isEqualTo(0xFFFFFFFF.toInt())
        assertThat(out[4]).isEqualTo(0)
    }

    @Test
    fun undersizedPlanesThrow() {
        assertThrows(IllegalArgumentException::class.java) {
            YuvPlanes(4, 4, ByteArray(15), ByteArray(4), ByteArray(4), 4, 2, 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            YuvPlanes(4, 4, ByteArray(16), ByteArray(3), ByteArray(4), 4, 2, 1)
        }
    }
}
