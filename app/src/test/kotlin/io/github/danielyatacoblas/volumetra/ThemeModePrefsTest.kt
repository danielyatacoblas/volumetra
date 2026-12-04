package io.github.danielyatacoblas.volumetra

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.designsystem.ThemeMode
import org.junit.Test

class ThemeModePrefsTest {
    @Test
    fun missingValueDefaultsToSystem() {
        assertThat(AppPrefs.parseThemeMode(null)).isEqualTo(ThemeMode.SYSTEM)
    }

    @Test
    fun unknownValueDefaultsToSystem() {
        assertThat(AppPrefs.parseThemeMode("SEPIA")).isEqualTo(ThemeMode.SYSTEM)
    }

    @Test
    fun storedNamesRoundTrip() {
        ThemeMode.entries.forEach { assertThat(AppPrefs.parseThemeMode(it.name)).isEqualTo(it) }
    }
}
