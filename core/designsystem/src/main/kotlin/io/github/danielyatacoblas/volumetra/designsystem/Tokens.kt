package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Brand colors for one theme. Graphite tool UI, electric lime for everything that is a measurement.
 *
 * [accent] is the lime used as text, icons and lines; it must read on [background] and [surface].
 * [accentFill] is the lime used as a fill (primary button, volume chip, selected chip) with
 * [onAccentFill] on top. On the dark theme both are the same electric lime; on the light theme
 * lime fails as text on white, so [accent] becomes a dark olive-lime while [accentFill] stays lime.
 */
@Immutable
class VolumetraColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val line: Color,
    val glass: Color,
    val glassStrong: Color,
    val glassHighlight: Color,
    val accent: Color,
    val accentFill: Color,
    val accentFillDim: Color,
    val onAccentFill: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val amber: Color,
    val red: Color,
    val cyan: Color,
    val kraft: Color
)

/** Electric lime: the brand color of every measurement. */
private val Lime = Color(0xFFC6FF3D)
private val OnLime = Color(0xFF0E1400)
private val Kraft = Color(0xFFC89B63)

/** Dark theme: the original graphite palette. */
val DarkColors = VolumetraColors(
    isDark = true,
    background = Color(0xFF101214),
    surface = Color(0xFF16191C),
    surfaceVariant = Color(0xFF1F2327),
    line = Color(0x1FFFFFFF),
    glass = Color(0xA6141719),
    glassStrong = Color(0xD9141719),
    glassHighlight = Color(0x14FFFFFF),
    accent = Lime,
    accentFill = Lime,
    accentFillDim = Color(0x33C6FF3D),
    onAccentFill = OnLime,
    textPrimary = Color(0xFFF2F4F5),
    textSecondary = Color(0xFF9AA3AB),
    // Raised from #5F676E (3.3:1) to pass WCAG AA (4.5:1) on background and surface.
    textTertiary = Color(0xFF7E868D),
    amber = Color(0xFFFFB547),
    red = Color(0xFFFF5A5F),
    cyan = Color(0xFF5BE7FF),
    kraft = Kraft
)

/** Light theme: warm off-white background, white surfaces, graphite text, olive-lime accent. */
val LightColors = VolumetraColors(
    isDark = false,
    background = Color(0xFFF4F3EE),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE9E8E1),
    line = Color(0x1F101214),
    glass = Color(0xB8FFFFFF),
    glassStrong = Color(0xE6FFFFFF),
    glassHighlight = Color(0x66FFFFFF),
    accent = Color(0xFF4A6800),
    accentFill = Lime,
    accentFillDim = Color(0x40C6FF3D),
    onAccentFill = OnLime,
    textPrimary = Color(0xFF101214),
    textSecondary = Color(0xFF4F5860),
    textTertiary = Color(0xFF5F676E),
    amber = Color(0xFF8A5300),
    red = Color(0xFFB3261E),
    cyan = Color(0xFF00687A),
    kraft = Kraft
)

/** Current palette; provided by [VolumetraTheme] and read through [VolumetraTheme.colors]. */
val LocalVolumetraColors = staticCompositionLocalOf { DarkColors }

/** 4-point spacing scale. */
object VSpace {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Corner radii. */
object VRadius {
    val chip = 999.dp
    val s = 10.dp
    val m = 16.dp
    val l = 24.dp
}
