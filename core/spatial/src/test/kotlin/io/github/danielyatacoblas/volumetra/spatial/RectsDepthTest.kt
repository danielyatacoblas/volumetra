package io.github.danielyatacoblas.volumetra.spatial

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RectsDepthTest {
    @Test
    fun pixelRectSizeAndContainsUseExclusiveEdges() {
        val r = PixelRect(10, 20, 30, 50)
        assertThat(r.width).isEqualTo(20)
        assertThat(r.height).isEqualTo(30)
        assertThat(r.contains(10, 20)).isTrue()
        assertThat(r.contains(29, 49)).isTrue()
        assertThat(r.contains(30, 49)).isFalse()
        assertThat(r.contains(29, 50)).isFalse()
    }

    @Test
    fun clampToKeepsRectInsideImage() {
        assertThat(PixelRect(-5, -5, 200, 100).clampTo(160, 120)).isEqualTo(PixelRect(0, 0, 160, 100))
        assertThat(PixelRect(170, 10, 180, 20).clampTo(160, 120).isEmpty).isTrue()
    }

    @Test
    fun centeredBuildsSymmetricRect() {
        val r = PixelRect.centered(80, 60, 10, 5)
        assertThat(r).isEqualTo(PixelRect(70, 55, 90, 65))
        assertThat(r.width).isEqualTo(20)
    }

    @Test
    fun normalizedRectCoversPixels() {
        val r = NormalizedRect(0.25f, 0.5f, 0.5f, 1.0f).toPixels(160, 120)
        assertThat(r).isEqualTo(PixelRect(40, 60, 80, 120))
        val clamped = NormalizedRect(-0.1f, -0.1f, 1.2f, 1.2f).toPixels(160, 120)
        assertThat(clamped).isEqualTo(PixelRect(0, 0, 160, 120))
    }

    @Test
    fun depthMapReadsUnsignedValues() {
        val depth = ShortArray(4)
        depth[1] = 40000.toShort()
        depth[3] = 1234
        val conf = ByteArray(4)
        conf[1] = 200.toByte()
        val map = DepthMap(2, 2, depth, conf)
        assertThat(map.depthMmAt(1, 0)).isEqualTo(40000)
        assertThat(map.depthMmAt(1, 1)).isEqualTo(1234)
        assertThat(map.depthMmAt(0, 0)).isEqualTo(0)
        assertThat(map.confidenceAt(1, 0)).isEqualTo(200)
        assertThat(DepthMap(2, 2, depth).confidenceAt(0, 1)).isEqualTo(255)
    }
}
