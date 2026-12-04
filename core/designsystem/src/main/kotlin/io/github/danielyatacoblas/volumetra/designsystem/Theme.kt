package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/** Theme preference chosen by the user. [SYSTEM] follows the device setting. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Whether [this] mode resolves to the dark palette right now. */
@Composable
@ReadOnlyComposable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** Duration of the cross-fade between palettes when the theme changes. */
const val THEME_TRANSITION_MS = 300

private val VolumetraShapes = Shapes(
    extraSmall = RoundedCornerShape(VRadius.s),
    small = RoundedCornerShape(VRadius.s),
    medium = RoundedCornerShape(VRadius.m),
    large = RoundedCornerShape(VRadius.l),
    extraLarge = RoundedCornerShape(VRadius.l)
)

/** Access to the current palette: `VolumetraTheme.colors.textPrimary`. */
object VolumetraTheme {
    val colors: VolumetraColors
        @Composable
        @ReadOnlyComposable
        get() = LocalVolumetraColors.current
}

/**
 * Volumetra theme with a dark and a light palette. A change of [darkTheme] animates every
 * token for [THEME_TRANSITION_MS] instead of cutting hard, unless [reducedMotion] is on: then
 * the palette switches at once. [reducedMotion] is also provided as [LocalReducedMotion].
 */
@Composable
fun VolumetraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        val colors = animateColors(if (darkTheme) DarkColors else LightColors)
        ProvideColors(colors, content)
    }
}

/**
 * Forces the dark palette for [content] regardless of the chosen theme. Used by the camera
 * view: its glass panels and lime readouts sit on a live feed (see ADR 0006).
 */
@Composable
fun VolumetraDarkSurface(content: @Composable () -> Unit) {
    ProvideColors(DarkColors, content)
}

@Composable
private fun ProvideColors(colors: VolumetraColors, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalVolumetraColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toColorScheme(),
            typography = VolumetraTypography,
            shapes = VolumetraShapes,
            content = content
        )
    }
}

@Composable
private fun animateColors(target: VolumetraColors): VolumetraColors = VolumetraColors(
    isDark = target.isDark,
    background = animated(target.background, "background"),
    surface = animated(target.surface, "surface"),
    surfaceVariant = animated(target.surfaceVariant, "surfaceVariant"),
    line = animated(target.line, "line"),
    glass = animated(target.glass, "glass"),
    glassStrong = animated(target.glassStrong, "glassStrong"),
    glassHighlight = animated(target.glassHighlight, "glassHighlight"),
    accent = animated(target.accent, "accent"),
    accentFill = animated(target.accentFill, "accentFill"),
    accentFillDim = animated(target.accentFillDim, "accentFillDim"),
    onAccentFill = animated(target.onAccentFill, "onAccentFill"),
    textPrimary = animated(target.textPrimary, "textPrimary"),
    textSecondary = animated(target.textSecondary, "textSecondary"),
    textTertiary = animated(target.textTertiary, "textTertiary"),
    amber = animated(target.amber, "amber"),
    red = animated(target.red, "red"),
    cyan = animated(target.cyan, "cyan"),
    kraft = animated(target.kraft, "kraft")
)

@Composable
private fun animated(target: Color, label: String): Color {
    val spec: AnimationSpec<Color> = if (LocalReducedMotion.current) snap() else tween(THEME_TRANSITION_MS)
    return animateColorAsState(target, spec, label = label).value
}

private fun VolumetraColors.toColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accentFill,
        onPrimary = onAccentFill,
        primaryContainer = accentFillDim,
        onPrimaryContainer = if (isDark) accent else textPrimary,
        secondary = cyan,
        onSecondary = background,
        tertiary = amber,
        background = background,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = textSecondary,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceVariant,
        outline = line,
        outlineVariant = line,
        error = red
    )
}
