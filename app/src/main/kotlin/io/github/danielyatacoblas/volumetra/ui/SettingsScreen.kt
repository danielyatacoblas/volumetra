package io.github.danielyatacoblas.volumetra.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.danielyatacoblas.volumetra.AppLanguage
import io.github.danielyatacoblas.volumetra.R
import io.github.danielyatacoblas.volumetra.designsystem.GlassPanel
import io.github.danielyatacoblas.volumetra.designsystem.MinTouchTarget
import io.github.danielyatacoblas.volumetra.designsystem.Overline
import io.github.danielyatacoblas.volumetra.designsystem.SegmentedChips
import io.github.danielyatacoblas.volumetra.designsystem.ThemeMode
import io.github.danielyatacoblas.volumetra.designsystem.VRadius
import io.github.danielyatacoblas.volumetra.designsystem.VSpace
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme

/**
 * Settings: theme mode (system, light, dark) and, on API 33+, the app language. Both apply at
 * once and are persisted. [language] null hides the language row (API 31-32 follow the system).
 */
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    language: AppLanguage?,
    onLanguageChange: (AppLanguage) -> Unit,
    onBack: () -> Unit
) {
    val colors = VolumetraTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = VSpace.xl, vertical = VSpace.l)
            .testTag("settings"),
        verticalArrangement = Arrangement.spacedBy(VSpace.m)
    ) {
        val backLabel = stringResource(R.string.settings_back)
        IconButton(
            onClick = onBack,
            // Material icon buttons are 40 dp; force the full 48 dp target.
            modifier = Modifier
                .size(MinTouchTarget)
                .testTag("settings-back")
                .semantics { contentDescription = backLabel }
        ) { BackIcon(colors.textPrimary) }
        Overline(stringResource(R.string.settings_title), color = colors.accent)
        Text(
            stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineLarge,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() }
        )
        SettingsSection(
            title = stringResource(R.string.settings_theme),
            note = stringResource(R.string.settings_theme_note)
        ) {
            val labels = ThemeMode.entries.associateWith { stringResource(themeLabelRes(it)) }
            SegmentedChips(
                options = ThemeMode.entries,
                selected = themeMode,
                label = { labels.getValue(it) },
                onSelect = onThemeModeChange,
                modifier = Modifier.testTag("theme-mode")
            )
        }
        if (language != null) {
            SettingsSection(
                title = stringResource(R.string.settings_language),
                note = stringResource(R.string.settings_language_note),
                modifier = Modifier.testTag("language-row")
            ) {
                val labels = AppLanguage.entries.associateWith { stringResource(languageLabelRes(it)) }
                SegmentedChips(
                    options = AppLanguage.entries,
                    selected = language,
                    label = { labels.getValue(it) },
                    onSelect = onLanguageChange,
                    modifier = Modifier.testTag("app-language")
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    note: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    GlassPanel(modifier.fillMaxWidth(), radius = VRadius.m) {
        Column(verticalArrangement = Arrangement.spacedBy(VSpace.m)) {
            Overline(title, Modifier.semantics { heading() })
            content()
            Text(note, style = MaterialTheme.typography.bodyMedium, color = VolumetraTheme.colors.textSecondary)
        }
    }
}

@StringRes
internal fun themeLabelRes(mode: ThemeMode): Int = when (mode) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

@StringRes
internal fun languageLabelRes(language: AppLanguage): Int = when (language) {
    AppLanguage.SYSTEM -> R.string.language_system
    AppLanguage.SPANISH -> R.string.language_spanish
    AppLanguage.ENGLISH -> R.string.language_english
}

/** Three slider tracks with knobs: the settings glyph (drawn, so no icon library is needed). */
@Composable
internal fun SettingsIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = size.minDimension * 0.09f
        val knob = size.minDimension * 0.13f
        listOf(0.22f to 0.68f, 0.5f to 0.32f, 0.78f to 0.58f).forEach { (y, x) ->
            val cy = size.height * y
            val cx = size.width * x
            drawLine(color, Offset(size.width * 0.08f, cy), Offset(size.width * 0.92f, cy), stroke, StrokeCap.Round)
            drawCircle(color, knob, Offset(cx, cy))
        }
    }
}

/** Left chevron for the back button. */
@Composable
private fun BackIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = size.minDimension * 0.1f
        val tip = Offset(size.width * 0.3f, size.height / 2)
        drawLine(color, tip, Offset(size.width * 0.64f, size.height * 0.16f), stroke, StrokeCap.Round)
        drawLine(color, tip, Offset(size.width * 0.64f, size.height * 0.84f), stroke, StrokeCap.Round)
    }
}
