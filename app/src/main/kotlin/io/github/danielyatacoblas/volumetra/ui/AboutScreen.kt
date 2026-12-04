package io.github.danielyatacoblas.volumetra.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.danielyatacoblas.volumetra.R
import io.github.danielyatacoblas.volumetra.designsystem.GlassPanel
import io.github.danielyatacoblas.volumetra.designsystem.Overline
import io.github.danielyatacoblas.volumetra.designsystem.VRadius
import io.github.danielyatacoblas.volumetra.designsystem.VSpace
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme

/** Licenses of models, datasets and libraries. Same table as the README. */
object Licenses {
    data class Entry(
        @param:StringRes val name: Int,
        @param:StringRes val use: Int,
        @param:StringRes val license: Int
    )

    val entries = listOf(
        Entry(R.string.about_name_detector, R.string.about_use_detection, R.string.about_license_detector),
        Entry(R.string.about_name_dataset, R.string.about_use_dataset, R.string.about_license_pending),
        Entry(R.string.about_name_litert, R.string.about_use_inference, R.string.about_license_apache),
        Entry(R.string.about_name_arcore, R.string.about_use_arcore, R.string.about_license_arcore),
        Entry(R.string.about_name_camerax, R.string.about_use_camerax, R.string.about_license_apache),
        Entry(R.string.about_name_compose, R.string.about_use_ui, R.string.about_license_apache),
        Entry(R.string.about_name_fonts, R.string.about_use_fonts, R.string.about_license_ofl),
        Entry(R.string.about_name_coroutines, R.string.about_use_concurrency, R.string.about_license_apache)
    )
}

@Composable
fun AboutScreen() {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(VSpace.xl),
        verticalArrangement = Arrangement.spacedBy(VSpace.m)
    ) {
        Overline(stringResource(R.string.home_about), color = VolumetraTheme.colors.accent)
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineLarge,
            color = VolumetraTheme.colors.textPrimary,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            stringResource(R.string.about_body),
            style = MaterialTheme.typography.bodyLarge,
            color = VolumetraTheme.colors.textSecondary
        )
        Licenses.entries.forEach { e ->
            GlassPanel(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, radius = VRadius.m) {
                Column {
                    Text(
                        stringResource(e.name),
                        style = MaterialTheme.typography.titleSmall,
                        color = VolumetraTheme.colors.textPrimary
                    )
                    Text(
                        stringResource(e.use),
                        style = MaterialTheme.typography.bodySmall,
                        color = VolumetraTheme.colors.textSecondary
                    )
                    Text(
                        stringResource(e.license),
                        style = MaterialTheme.typography.labelMedium,
                        color = VolumetraTheme.colors.accent
                    )
                }
            }
        }
        Text(
            stringResource(R.string.about_credit),
            style = MaterialTheme.typography.labelMedium,
            color = VolumetraTheme.colors.textTertiary
        )
    }
}
