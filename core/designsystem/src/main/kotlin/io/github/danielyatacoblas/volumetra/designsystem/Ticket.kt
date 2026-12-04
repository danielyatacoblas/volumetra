package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

private const val NOTCH_PX = 26f
private const val CORNER_PX = 44f
private const val SCALLOP_PX = 12f

/** Upper half of a receipt: rounded top, half-circle notches at the bottom corners. */
object TicketTopShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val body = Path().apply {
            addRoundRect(
                RoundRect(
                    Rect(0f, 0f, size.width, size.height),
                    topLeft = CornerRadius(CORNER_PX),
                    topRight = CornerRadius(CORNER_PX)
                )
            )
        }
        val notches = Path().apply {
            addOval(Rect(Offset(0f, size.height), NOTCH_PX))
            addOval(Rect(Offset(size.width, size.height), NOTCH_PX))
        }
        return Outline.Generic(Path.combine(PathOperation.Difference, body, notches))
    }
}

/** Lower half of a receipt: notches at the top corners and a scalloped bottom edge. */
object TicketBottomShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val body = Path().apply {
            addRect(Rect(0f, 0f, size.width, size.height - SCALLOP_PX))
            val count = (size.width / (SCALLOP_PX * 2)).toInt().coerceAtLeast(1)
            val step = size.width / count
            for (i in 0 until count) {
                addOval(Rect(i * step, size.height - SCALLOP_PX * 2, (i + 1) * step, size.height))
            }
        }
        val notches = Path().apply {
            addOval(Rect(Offset(0f, 0f), NOTCH_PX))
            addOval(Rect(Offset(size.width, 0f), NOTCH_PX))
        }
        return Outline.Generic(Path.combine(PathOperation.Difference, body, notches))
    }
}

/** Receipt-style card: [top] and [bottom] separated by a dashed tear line between notches. */
@Composable
fun TicketCard(
    modifier: Modifier = Modifier,
    top: @Composable ColumnScope.() -> Unit,
    bottom: @Composable ColumnScope.() -> Unit
) {
    val colors = VolumetraTheme.colors
    Column(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(colors.surface, TicketTopShape)
                .drawBehind {
                    drawLine(
                        colors.line,
                        Offset(NOTCH_PX * 1.6f, size.height - 1f),
                        Offset(size.width - NOTCH_PX * 1.6f, size.height - 1f),
                        strokeWidth = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                    )
                }
                .padding(start = VSpace.xl, end = VSpace.xl, top = VSpace.xl, bottom = VSpace.l),
            content = top
        )
        Column(
            Modifier
                .fillMaxWidth()
                .background(colors.surface, TicketBottomShape)
                .padding(start = VSpace.xl, end = VSpace.xl, top = VSpace.l, bottom = VSpace.xxl),
            content = bottom
        )
    }
}
