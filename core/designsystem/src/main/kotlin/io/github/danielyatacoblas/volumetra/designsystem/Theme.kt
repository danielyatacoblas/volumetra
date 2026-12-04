package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val Scheme = darkColorScheme(
    primary = VColors.Lime,
    onPrimary = VColors.OnLime,
    primaryContainer = VColors.LimeDim,
    onPrimaryContainer = VColors.Lime,
    secondary = VColors.Cyan,
    onSecondary = VColors.Graphite,
    tertiary = VColors.Amber,
    background = VColors.Graphite,
    onBackground = VColors.TextPrimary,
    surface = VColors.Graphite2,
    onSurface = VColors.TextPrimary,
    surfaceVariant = VColors.Graphite3,
    onSurfaceVariant = VColors.TextSecondary,
    surfaceContainer = VColors.Graphite2,
    surfaceContainerHigh = VColors.Graphite3,
    outline = VColors.Line,
    outlineVariant = VColors.Line,
    error = VColors.Red
)

private val VolumetraShapes = Shapes(
    extraSmall = RoundedCornerShape(VRadius.s),
    small = RoundedCornerShape(VRadius.s),
    medium = RoundedCornerShape(VRadius.m),
    large = RoundedCornerShape(VRadius.l),
    extraLarge = RoundedCornerShape(VRadius.l)
)

/** Volumetra theme: dark-only by design (camera-first tool). */
@Composable
fun VolumetraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Scheme,
        typography = VolumetraTypography,
        shapes = VolumetraShapes,
        content = content
    )
}
