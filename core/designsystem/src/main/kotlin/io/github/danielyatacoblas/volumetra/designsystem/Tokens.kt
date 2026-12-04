package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Brand colors. Graphite tool UI, electric lime for everything that is a measurement. */
object VColors {
    val Graphite = Color(0xFF101214)
    val Graphite2 = Color(0xFF16191C)
    val Graphite3 = Color(0xFF1F2327)
    val Line = Color(0x1FFFFFFF)
    val Glass = Color(0xA6141719)
    val GlassStrong = Color(0xD9141719)
    val GlassHighlight = Color(0x14FFFFFF)
    val Lime = Color(0xFFC6FF3D)
    val LimeDim = Color(0x33C6FF3D)
    val OnLime = Color(0xFF0E1400)
    val TextPrimary = Color(0xFFF2F4F5)
    val TextSecondary = Color(0xFF9AA3AB)
    val TextTertiary = Color(0xFF7E868D) // 5.08:1 on Graphite (WCAG AA)
    val Amber = Color(0xFFFFB547)
    val Red = Color(0xFFFF5A5F)
    val Cyan = Color(0xFF5BE7FF)
    val Kraft = Color(0xFFC89B63)
}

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
