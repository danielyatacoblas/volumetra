package io.github.danielyatacoblas.volumetra

import android.content.Context
import androidx.core.content.edit

/** Small persisted settings (onboarding seen, last CSV export, default divisor). */
class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("volumetra", Context.MODE_PRIVATE)

    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING, false)
        set(value) = prefs.edit { putBoolean(KEY_ONBOARDING, value) }

    var lastExportMs: Long
        get() = prefs.getLong(KEY_LAST_EXPORT, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_EXPORT, value) }

    private companion object {
        const val KEY_ONBOARDING = "onboarding_done"
        const val KEY_LAST_EXPORT = "last_export_ms"
    }
}
