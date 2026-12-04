package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Translucent graphite panel with a hairline highlight, laid over the camera.
 * (A true backdrop blur needs a RenderEffect on the camera layer; translucency + highlight
 * reads as glass on a live feed and costs nothing per frame.)
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    radius: Dp = VRadius.l,
    strong: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(VSpace.l),
    content: @Composable BoxScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(radius)
    Box(
        modifier
            .background(if (strong) VolumetraTheme.colors.glassStrong else VolumetraTheme.colors.glass, shape)
            .background(
                Brush.verticalGradient(
                    listOf(VolumetraTheme.colors.glassHighlight, VolumetraTheme.colors.glass.copy(alpha = 0f))
                ),
                shape
            )
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(VolumetraTheme.colors.line, VolumetraTheme.colors.line.copy(alpha = 0.04f))
                ),
                shape
            )
            .padding(contentPadding),
        content = content
    )
}
