package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** Every text and accent token of both palettes meets WCAG 2.x AA on the surfaces it is drawn on. */
class ThemeContrastTest {
    private val themes = listOf("dark" to DarkColors, "light" to LightColors)

    private fun VolumetraColors.textTokens() = listOf(
        "textPrimary" to textPrimary,
        "textSecondary" to textSecondary,
        "textTertiary" to textTertiary,
        "accent" to accent,
        "amber" to amber,
        "red" to red,
        "cyan" to cyan
    )

    private fun VolumetraColors.backgrounds() = listOf("background" to background, "surface" to surface)

    @Test
    fun textTokensPassAaOnBackgroundAndSurface() {
        themes.forEach { (theme, c) ->
            c.backgrounds().forEach { (bgName, bg) ->
                c.textTokens().forEach { (name, fg) ->
                    assertRatio("$theme $name on $bgName", fg, bg, Contrast.AA_TEXT)
                }
            }
        }
    }

    @Test
    fun accentPassesUiContrastOnBackgroundAndSurface() {
        themes.forEach { (theme, c) ->
            c.backgrounds().forEach { (bgName, bg) ->
                assertRatio("$theme accent on $bgName", c.accent, bg, Contrast.AA_UI)
            }
        }
    }

    @Test
    fun labelOnAccentFillPassesAa() {
        themes.forEach { (theme, c) ->
            assertRatio("$theme onAccentFill on accentFill", c.onAccentFill, c.accentFill, Contrast.AA_TEXT)
        }
    }

    @Test
    fun accentFillIsLimeOnBothThemes() {
        assertWithMessage("accentFill").that(LightColors.accentFill).isEqualTo(DarkColors.accentFill)
    }

    @Test
    fun chipTextPassesAaOnSurfaceVariant() {
        // SegmentedChips draw unselected labels on surfaceVariant.
        themes.forEach { (theme, c) ->
            listOf("textPrimary" to c.textPrimary, "textSecondary" to c.textSecondary).forEach { (name, fg) ->
                assertRatio("$theme $name on surfaceVariant", fg, c.surfaceVariant, Contrast.AA_TEXT)
            }
        }
    }

    @Test
    fun statusPillTextPassesAaOnItsTint() {
        // StatusPill: text in the status color over a 14 % tint of the same color on a surface.
        themes.forEach { (theme, c) ->
            val statuses = listOf(
                "accent" to c.accent,
                "amber" to c.amber,
                "red" to c.red,
                "textSecondary" to c.textSecondary
            )
            statuses.forEach { (name, fg) ->
                c.backgrounds().forEach { (bgName, bg) ->
                    val tint = Color(Contrast.compositeOver(fg.copy(alpha = 0.14f).toArgb(), bg.toArgb()))
                    assertRatio("$theme $name pill on $bgName", fg, tint, Contrast.AA_TEXT)
                }
            }
        }
    }

    @Test
    fun textPassesAaOnGlassOverBackground() {
        themes.forEach { (theme, c) ->
            listOf("glass" to c.glass, "glassStrong" to c.glassStrong).forEach { (glassName, glass) ->
                val panel = Color(Contrast.compositeOver(glass.toArgb(), c.background.toArgb()))
                listOf("textPrimary" to c.textPrimary, "textSecondary" to c.textSecondary).forEach { (name, fg) ->
                    assertRatio("$theme $name on $glassName", fg, panel, Contrast.AA_TEXT)
                }
            }
        }
    }

    private fun assertRatio(what: String, fg: Color, bg: Color, min: Double) {
        val ratio = contrastRatio(fg, bg)
        assertWithMessage("$what = ${"%.2f".format(ratio)}:1 (min $min)").that(ratio).isAtLeast(min)
    }
}
