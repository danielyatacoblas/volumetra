package io.github.danielyatacoblas.volumetra.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.ar.core.ArCoreApk
import io.github.danielyatacoblas.volumetra.designsystem.GhostButton
import io.github.danielyatacoblas.volumetra.designsystem.GlassPanel
import io.github.danielyatacoblas.volumetra.designsystem.IsoBoxIllustration
import io.github.danielyatacoblas.volumetra.designsystem.Overline
import io.github.danielyatacoblas.volumetra.designsystem.PrimaryButton
import io.github.danielyatacoblas.volumetra.designsystem.StatusPill
import io.github.danielyatacoblas.volumetra.designsystem.VRadius
import io.github.danielyatacoblas.volumetra.designsystem.VSpace
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme
import io.github.danielyatacoblas.volumetra.frames.DeviceCapabilities
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import io.github.danielyatacoblas.volumetra.frames.ImuGravitySensor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Home: value proposition, device check (ARCore, Depth, SoC, IMU) and the entry points. */
@Composable
fun HomeScreen(
    onMeasure: (FrameSourceKind) -> Unit,
    onDemo: () -> Unit,
    onHistory: () -> Unit,
    onAbout: () -> Unit,
    onSettings: () -> Unit
) {
    val context = LocalContext.current
    var caps by remember { mutableStateOf<DeviceCapabilities?>(null) }
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val imuMode = remember { ImuGravitySensor(context).mode }
    LaunchedEffect(granted) {
        if (granted) caps = withContext(Dispatchers.IO) { DeviceCapabilities.probe(context) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(VolumetraTheme.colors.surface, VolumetraTheme.colors.background)))
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(VSpace.xl),
        verticalArrangement = Arrangement.spacedBy(VSpace.l)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "VOLUMETRA",
                style = MaterialTheme.typography.labelSmall,
                color = VolumetraTheme.colors.accent,
                modifier = Modifier.weight(1f)
            )
            Text(
                "Acerca de",
                style = MaterialTheme.typography.labelMedium,
                color = VolumetraTheme.colors.textSecondary,
                modifier = Modifier.clickable(onClick = onAbout).padding(VSpace.s)
            )
            IconButton(
                onClick = onSettings,
                modifier = Modifier.testTag("open-settings").semantics { contentDescription = "Ajustes" }
            ) { SettingsIcon(VolumetraTheme.colors.textSecondary) }
        }
        Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
            IsoBoxIllustration(Modifier.size(240.dp))
        }
        Text(
            "Mide paquetes\nen segundos.",
            style = MaterialTheme.typography.displayMedium,
            color = VolumetraTheme.colors.textPrimary
        )
        Text(
            "Largo × ancho × alto, volumen y peso volumétrico con la cámara del teléfono. " +
                "Para couriers, almacenes y tiendas online. Sin cinta métrica y sin nube.",
            style = MaterialTheme.typography.bodyLarge,
            color = VolumetraTheme.colors.textSecondary
        )
        val c = caps
        if (!granted) {
            PrimaryButton("Permitir cámara", { permission.launch(Manifest.permission.CAMERA) }, Modifier.fillMaxWidth())
        } else if (c != null) {
            PrimaryButton(
                "Medir una caja",
                { onMeasure(c.bestKind) },
                Modifier.fillMaxWidth().testTag("measure-best")
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(VSpace.s)) {
            GhostButton("Ver demo", onDemo, Modifier.weight(1f).testTag("measure-demo"))
            GhostButton("Historial", onHistory, Modifier.weight(1f))
        }
        DeviceCard(caps, granted, imuMode)
        if (c?.arCore == DeviceCapabilities.ArSupport.SUPPORTED_NOT_INSTALLED) {
            GhostButton(
                "Instalar Google Play Services for AR",
                { (context as? Activity)?.let { ArCoreApk.getInstance().requestInstall(it, true) } },
                Modifier.fillMaxWidth()
            )
        }
        if (c != null && c.bestKind != FrameSourceKind.CAMERAX) {
            Text(
                "Sin AR: medir con tarjeta ID-1",
                style = MaterialTheme.typography.labelMedium,
                color = VolumetraTheme.colors.textSecondary,
                modifier = Modifier.clickable { onMeasure(FrameSourceKind.CAMERAX) }.padding(VSpace.s)
            )
        }
    }
}

@Composable
private fun DeviceCard(caps: DeviceCapabilities?, granted: Boolean, imuMode: String) {
    GlassPanel(Modifier.fillMaxWidth().testTag("device-card"), radius = VRadius.m) {
        Column(verticalArrangement = Arrangement.spacedBy(VSpace.s)) {
            Overline("Tu equipo")
            when {
                !granted -> Text("Falta el permiso de cámara", color = VolumetraTheme.colors.textSecondary)

                caps == null -> Text("Revisando ARCore y Depth…", color = VolumetraTheme.colors.textSecondary)

                else -> {
                    CapabilityRow(
                        "ARCore",
                        arLabel(caps.arCore),
                        caps.arCore == DeviceCapabilities.ArSupport.SUPPORTED_INSTALLED
                    )
                    CapabilityRow(
                        "Depth API",
                        if (caps.rawDepthSupported) "Raw Depth" else yesNo(caps.depthSupported),
                        caps.depthSupported
                    )
                    CapabilityRow("Modo", kindLabel(caps.bestKind), true)
                    CapabilityRow("SoC", "${caps.socManufacturer} ${caps.socModel}".trim(), null)
                    CapabilityRow("IMU", imuMode, null)
                    CapabilityRow("Acelerador", "NPU → GPU → CPU", null)
                }
            }
        }
    }
}

@Composable
private fun CapabilityRow(label: String, value: String, ok: Boolean?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = VolumetraTheme.colors.textSecondary,
            modifier = Modifier.weight(1f)
        )
        when (ok) {
            null -> Text(value, style = MaterialTheme.typography.bodyMedium, color = VolumetraTheme.colors.textPrimary)
            else -> StatusPill(value, if (ok) VolumetraTheme.colors.accent else VolumetraTheme.colors.amber)
        }
    }
}

private fun yesNo(b: Boolean) = if (b) "Sí" else "No"

private fun arLabel(s: DeviceCapabilities.ArSupport) = when (s) {
    DeviceCapabilities.ArSupport.SUPPORTED_INSTALLED -> "Disponible"
    DeviceCapabilities.ArSupport.SUPPORTED_NOT_INSTALLED -> "Falta instalar"
    DeviceCapabilities.ArSupport.UNSUPPORTED -> "No compatible"
    DeviceCapabilities.ArSupport.UNKNOWN -> "No disponible"
}

internal fun kindLabel(kind: FrameSourceKind) = when (kind) {
    FrameSourceKind.ARCORE_DEPTH -> "AR + Depth"
    FrameSourceKind.ARCORE_PLANE -> "AR con plano"
    FrameSourceKind.CAMERAX -> "Cámara + tarjeta"
    FrameSourceKind.SYNTHETIC -> "Demo"
}
