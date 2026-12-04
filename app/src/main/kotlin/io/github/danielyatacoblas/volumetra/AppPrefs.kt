package io.github.danielyatacoblas.volumetra

import android.content.Context
import androidx.core.content.edit
import io.github.danielyatacoblas.volumetra.designsystem.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small persisted settings (onboarding seen, last CSV export, theme mode). */
class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("volumetra", Context.MODE_PRIVATE)

    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING, false)
        set(value) = prefs.edit { putBoolean(KEY_ONBOARDING, value) }

    var lastExportMs: Long
        get() = prefs.getLong(KEY_LAST_EXPORT, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_EXPORT, value) }

    private val themeModeState = MutableStateFlow(parseThemeMode(prefs.getString(KEY_THEME_MODE, null)))

    /** Theme chosen in Settings; observed by the activity so a change applies immediately. */
    val themeMode: StateFlow<ThemeMode> = themeModeState.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
        themeModeState.value = mode
    }

    companion object {
        private const val KEY_ONBOARDING = "onboarding_done"
        private const val KEY_LAST_EXPORT = "last_export_ms"
        private const val KEY_THEME_MODE = "theme_mode"

        /** Stored name to [ThemeMode]; unknown or missing values fall back to [ThemeMode.SYSTEM]. */
        fun parseThemeMode(stored: String?): ThemeMode =
            ThemeMode.entries.firstOrNull { it.name == stored } ?: ThemeMode.SYSTEM
    }
}
