package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Brand illustration: an isometric parcel with lime dimension lines (length, width, height).
 * [progress] 0..1 draws the dimension lines in, for onboarding and empty states.
 * Decorative: it has no semantics, so accessibility services skip it.
 */
@Composable
fun IsoBoxIllustration(
    modifier: Modifier = Modifier,
    progress: Float = 1f,
    showLabels: Boolean = true,
    crossedTape: Boolean = false
) {
    val measurer = rememberTextMeasurer()
    val colors = VolumetraTheme.colors
    val lengthTag = stringResource(R.string.ds_dim_length_short)
    val widthTag = stringResource(R.string.ds_dim_width_short)
    val heightTag = stringResource(R.string.ds_dim_height_short)
    val labelStyle = TextStyle(color = colors.accent, fontSize = 13.sp, fontFamily = DisplayFamily)
    Canvas(modifier) {
        val u = size.minDimension / 10f
        val c = Offset(size.width / 2, size.height / 2 + u * 0.6f)
        // Isometric axes: x to the right-down, z to the left-down, y up.
        val ax = Offset(cos(ISO).toFloat(), sin(ISO).toFloat()) * u
        val az = Offset(-cos(ISO).toFloat(), sin(ISO).toFloat()) * u
        val ay = Offset(0f, -u)
        val l = 3.4f
        val w = 2.4f
        val h = 2.2f
        fun p(x: Float, y: Float, z: Float) = c + ax * (x - l / 2) + az * (z - w / 2) + ay * y
        val top = listOf(p(0f, h, 0f), p(l, h, 0f), p(l, h, w), p(0f, h, w))
        val right = listOf(p(l, 0f, 0f), p(l, h, 0f), p(l, h, w), p(l, 0f, w))
        val left = listOf(p(0f, 0f, w), p(l, 0f, w), p(l, h, w), p(0f, h, w))
        fill(left, Color(0xFF8E6B41))
        fill(right, Color(0xFFA8804F))
        fill(top, colors.kraft)
        // Packing tape along the top.
        val tape = listOf(p(l * 0.44f, h, 0f), p(l * 0.56f, h, 0f), p(l * 0.56f, h, w), p(l * 0.44f, h, w))
        fill(tape, Color(0xFFE3CFA3))
        listOf(top, right, left).forEach { outline(it, Color(0x55101214)) }

        val gap = u * 0.45f
        val dimL = listOf(p(0f, 0f, w) + az.norm() * gap, p(l, 0f, w) + az.norm() * gap)
        val dimW = listOf(p(l, 0f, w) + ax.norm() * gap, p(l, 0f, 0f) + ax.norm() * gap)
        val dimH = listOf(p(0f, 0f, w) + (-ax).norm() * gap, p(0f, h, w) + (-ax).norm() * gap)
        val parts = listOf(dimL to lengthTag, dimW to widthTag, dimH to heightTag)
        parts.forEachIndexed { i, (seg, label) ->
            val local = ((progress * parts.size) - i).coerceIn(0f, 1f)
            if (local <= 0f) return@forEachIndexed
            val end = seg[0] + (seg[1] - seg[0]) * local
            drawLine(colors.accent, seg[0], end, strokeWidth = u * 0.08f)
            drawCircle(colors.accent, radius = u * 0.11f, center = seg[0])
            if (local >= 1f) {
                drawCircle(colors.accent, radius = u * 0.11f, center = seg[1])
                if (showLabels) {
                    val mid = (seg[0] + seg[1]) / 2f
                    val layout = measurer.measure(label, labelStyle)
                    val pad = u * 0.18f
                    val tl = mid - Offset(layout.size.width / 2f + pad, layout.size.height / 2f + pad)
                    drawRoundRect(
                        colors.background,
                        topLeft = tl,
                        size = androidx.compose.ui.geometry.Size(
                            layout.size.width + pad * 2,
                            layout.size.height + pad * 2
                        ),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(u)
                    )
                    drawText(layout, topLeft = tl + Offset(pad, pad))
                }
            }
        }
        if (crossedTape) {
            val a = c + Offset(-u * 4f, -u * 3.5f)
            val b = c + Offset(u * 4f, u * 3.2f)
            drawLine(colors.amber, a, b, strokeWidth = u * 0.5f)
            var t = 0f
            while (t < 1f) {
                val m = a + (b - a) * t
                drawLine(colors.background, m, m + Offset(u * 0.15f, -u * 0.18f), strokeWidth = u * 0.05f)
                t += 0.06f
            }
            // "Error" badge: manual measuring is where billing mistakes come from.
            val badge = c + Offset(u * 2.9f, -u * 3.1f)
            drawCircle(colors.red, radius = u * 0.85f, center = badge)
            val k = u * 0.35f
            drawLine(colors.background, badge + Offset(-k, -k), badge + Offset(k, k), strokeWidth = u * 0.18f)
            drawLine(colors.background, badge + Offset(k, -k), badge + Offset(-k, k), strokeWidth = u * 0.18f)
        }
    }
}

private const val ISO = 0.5236 // 30°

private fun Offset.norm(): Offset {
    val d = getDistance()
    return if (d == 0f) this else this / d * 1f
}

private fun DrawScope.fill(points: List<Offset>, color: Color) {
    drawPath(path(points), color)
}

private fun DrawScope.outline(points: List<Offset>, color: Color) {
    drawPath(path(points), color, style = Stroke(width = 2f))
}

private fun path(points: List<Offset>) = Path().apply {
    moveTo(points[0].x, points[0].y)
    points.drop(1).forEach { lineTo(it.x, it.y) }
    close()
}
