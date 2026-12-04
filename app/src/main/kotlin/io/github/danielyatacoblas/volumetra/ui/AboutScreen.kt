package io.github.danielyatacoblas.volumetra.ui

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
import io.github.danielyatacoblas.volumetra.designsystem.GlassPanel
import io.github.danielyatacoblas.volumetra.designsystem.Overline
import io.github.danielyatacoblas.volumetra.designsystem.VRadius
import io.github.danielyatacoblas.volumetra.designsystem.VSpace
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme

/** Licenses of models, datasets and libraries. Same table as the README. */
object Licenses {
    data class Entry(val name: String, val use: String, val license: String)

    val entries = listOf(
        Entry("EfficientDet-Lite0 int8", "Detección de la caja", "Apache-2.0 · litert-community (Hugging Face)"),
        Entry("Dataset propio de cajas", "Reentreno y set de precisión", "Pendiente de decidir"),
        Entry("LiteRT 2.4.1", "Inferencia NPU / GPU / CPU", "Apache-2.0"),
        Entry("ARCore SDK 1.57.0", "Pose, planos y Depth", "Términos adicionales de ARCore (Google)"),
        Entry("CameraX 1.7.0", "Cámara sin AR", "Apache-2.0"),
        Entry("Jetpack Compose, AndroidX", "UI", "Apache-2.0"),
        Entry("Space Grotesk, Inter Tight", "Tipografía (Google Fonts)", "SIL Open Font License 1.1"),
        Entry("Kotlin coroutines", "Concurrencia", "Apache-2.0")
    )
}

@Composable
fun AboutScreen() {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(VSpace.xl),
        verticalArrangement = Arrangement.spacedBy(VSpace.m)
    ) {
        Overline("Acerca de", color = VolumetraTheme.colors.accent)
        Text("Volumetra", style = MaterialTheme.typography.headlineLarge, color = VolumetraTheme.colors.textPrimary)
        Text(
            "Todo se procesa en el teléfono. La app no pide permiso de red y no usa modelos AGPL (Ultralytics).",
            style = MaterialTheme.typography.bodyLarge,
            color = VolumetraTheme.colors.textSecondary
        )
        Licenses.entries.forEach { e ->
            GlassPanel(Modifier.fillMaxWidth(), radius = VRadius.m) {
                Column {
                    Text(e.name, style = MaterialTheme.typography.titleSmall, color = VolumetraTheme.colors.textPrimary)
                    Text(e.use, style = MaterialTheme.typography.bodySmall, color = VolumetraTheme.colors.textSecondary)
                    Text(e.license, style = MaterialTheme.typography.labelMedium, color = VolumetraTheme.colors.accent)
                }
            }
        }
        Text(
            "Código: MIT · danielyatacoblas",
            style = MaterialTheme.typography.labelMedium,
            color = VolumetraTheme.colors.textTertiary
        )
    }
}
