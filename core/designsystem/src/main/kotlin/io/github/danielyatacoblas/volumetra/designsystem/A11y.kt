package io.github.danielyatacoblas.volumetra.designsystem

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import java.util.Locale

/** Minimum size of anything the user can tap (Material and WCAG guidance). */
val MinTouchTarget = 48.dp

/**
 * True when the user turned animations off (Developer options or Accessibility → Remove
 * animations). Provided by [VolumetraTheme]; animations then jump to their end state.
 */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Reduced motion means an animator duration scale of 0. Pure, unit-tested. */
fun isReducedMotion(animatorDurationScale: Float): Boolean = animatorDurationScale == 0f

/** Current [Settings.Global.ANIMATOR_DURATION_SCALE] (1 when unset). */
fun Context.animatorDurationScale(): Float =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

/**
 * Spoken form of a measurement readout: "40.0 by 30.2 by 20.1 centimetres, 4.86 kilograms
 * volumetric". Templates come from string resources ([withWeight] takes length, width, height
 * and kilograms; [withoutWeight] only the three dimensions). Pure, unit-tested.
 */
object ReadoutDescription {
    fun of(
        lengthCm: Double,
        widthCm: Double,
        heightCm: Double,
        volumetricKg: Double?,
        locale: Locale,
        withWeight: String,
        withoutWeight: String
    ): String {
        val l = VFormat.cm(lengthCm, locale)
        val w = VFormat.cm(widthCm, locale)
        val h = VFormat.cm(heightCm, locale)
        return if (volumetricKg == null) {
            String.format(locale, withoutWeight, l, w, h)
        } else {
            String.format(locale, withWeight, l, w, h, String.format(locale, "%.2f", volumetricKg))
        }
    }
}
