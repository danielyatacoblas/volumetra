package io.github.danielyatacoblas.volumetra.feature.measure.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import io.github.danielyatacoblas.volumetra.designsystem.DisplayFamily
import io.github.danielyatacoblas.volumetra.designsystem.R as DsR
import io.github.danielyatacoblas.volumetra.designsystem.VFormat
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme
import io.github.danielyatacoblas.volumetra.designsystem.animatedValue
import io.github.danielyatacoblas.volumetra.designsystem.currentLocale
import io.github.danielyatacoblas.volumetra.feature.measure.OverlayGeometry
import io.github.danielyatacoblas.volumetra.spatial.BoxDimensions
import io.github.danielyatacoblas.volumetra.spatial.Vec2

/**
 * Measurement overlay: lime prism with vertex dots, a translucent top face and animated
 * dimension tags (length, width, height) on the visible edges; plus reticle, detection box and manual taps.
 * All geometry arrives in normalized view coordinates.
 */
@Composable
fun MeasureOverlay(
    overlay: OverlayGeometry?,
    dimensions: BoxDimensions?,
    taps: List<Vec2>,
    showReticle: Boolean,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val colors = VolumetraTheme.colors
    val appear by animateFloatAsState(if (overlay != null) 1f else 0f, tween(400), label = "prism-alpha")
    // Static reticle: an infinite animation would keep Compose (and UI tests) from ever going idle.
    val pulse = 1f
    val l = animatedValue(dimensions?.lengthCm ?: 0.0)
    val w = animatedValue(dimensions?.widthCm ?: 0.0)
    val h = animatedValue(dimensions?.heightCm ?: 0.0)
    val locale = currentLocale()
    val lengthTag = stringResource(DsR.string.ds_dim_length_short)
    val widthTag = stringResource(DsR.string.ds_dim_width_short)
    val heightTag = stringResource(DsR.string.ds_dim_height_short)
    val tagStyle = TextStyle(color = colors.onAccentFill, fontSize = 13.sp, fontFamily = DisplayFamily)

    Canvas(modifier.fillMaxSize()) {
        if (showReticle) drawReticle(pulse, colors.accent)
        overlay?.detection?.let {
            drawPolygon(it.map { p -> p.toOffset(size) }, colors.textSecondary.copy(alpha = 0.5f), dashed = true)
        }
        if (overlay != null && appear > 0f) {
            val bottom = overlay.bottom.map { it.toOffset(size) }
            val top = overlay.top.map { it.toOffset(size) }
            val lime = colors.accent.copy(alpha = appear)
            drawPath(polygon(top), colors.accent.copy(alpha = 0.10f * appear))
            drawPolygon(bottom, lime.copy(alpha = 0.55f * appear), dashed = true)
            drawPolygon(top, lime)
            bottom.zip(top).forEach { (b, t) -> drawLine(lime, b, t, strokeWidth = 4f) }
            (bottom + top).forEach { p ->
                drawCircle(colors.background.copy(alpha = appear), radius = 9f, center = p)
                drawCircle(lime, radius = 6f, center = p)
            }
            if (dimensions != null) {
                val (lengthEdge, widthEdge) = if (overlay.firstEdgeIsLength) {
                    (0 to 1) to (1 to 2)
                } else {
                    (1 to 2) to
                        (0 to 1)
                }
                val lengthText = "$lengthTag ${VFormat.cm(l, locale)}"
                val widthText = "$widthTag ${VFormat.cm(w, locale)}"
                drawTag(measurer, tagStyle, colors.accentFill, lengthText, mid(top, lengthEdge), appear)
                drawTag(measurer, tagStyle, colors.accentFill, widthText, mid(top, widthEdge), appear)
                // Height on the vertical edge closest to the viewer (lowest on screen).
                val front = bottom.indices.maxBy { bottom[it].y }
                drawTag(
                    measurer,
                    tagStyle,
                    colors.accentFill,
                    "$heightTag ${VFormat.cm(h, locale)}",
                    (bottom[front] + top[front]) / 2f,
                    appear
                )
            }
        }
        taps.forEachIndexed { i, p ->
            val o = p.toOffset(size)
            drawCircle(colors.accent, radius = 16f, center = o, style = Stroke(4f))
            drawCircle(colors.accent, radius = 5f, center = o)
            if (i > 0) drawLine(colors.accent, taps[i - 1].toOffset(size), o, 3f)
        }
    }
}

private fun mid(points: List<Offset>, edge: Pair<Int, Int>): Offset = (points[edge.first] + points[edge.second]) / 2f

private fun Vec2.toOffset(size: Size) = Offset((x * size.width).toFloat(), (y * size.height).toFloat())

private fun polygon(points: List<Offset>) = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points[0].x, points[0].y)
    points.drop(1).forEach { lineTo(it.x, it.y) }
    close()
}

private fun DrawScope.drawPolygon(points: List<Offset>, color: Color, dashed: Boolean = false) {
    if (points.size < 2) return
    val effect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(16f, 12f)) else null
    for (i in points.indices) {
        drawLine(color, points[i], points[(i + 1) % points.size], strokeWidth = 4f, pathEffect = effect)
    }
}

private fun DrawScope.drawTag(
    measurer: TextMeasurer,
    style: TextStyle,
    fill: Color,
    text: String,
    at: Offset,
    alpha: Float
) {
    val layout = measurer.measure(text, style)
    val padX = 14f
    val padY = 8f
    val tagSize = Size(layout.size.width + padX * 2, layout.size.height + padY * 2)
    val topLeft = at - Offset(tagSize.width / 2, tagSize.height / 2)
    drawRoundRect(fill.copy(alpha = alpha), topLeft, tagSize, CornerRadius(tagSize.height / 2))
    drawText(layout, topLeft = topLeft + Offset(padX, padY), alpha = alpha)
}

private fun DrawScope.drawReticle(scale: Float, accent: Color) {
    val c = Offset(size.width / 2, size.height / 2)
    val r = size.minDimension * 0.07f * scale
    val arm = r * 0.45f
    val color = Color.White.copy(alpha = 0.85f)
    // Four corner brackets instead of a full circle: reads as a tool, not a target.
    listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f).forEach { (sx, sy) ->
        val corner = c + Offset(sx * r, sy * r)
        drawLine(color, corner, corner - Offset(sx * arm, 0f), 4f)
        drawLine(color, corner, corner - Offset(0f, sy * arm), 4f)
    }
    drawCircle(accent, radius = 5f, center = c)
}
