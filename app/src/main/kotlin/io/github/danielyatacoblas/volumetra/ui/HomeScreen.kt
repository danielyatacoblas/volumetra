package io.github.danielyatacoblas.volumetra.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.ar.core.ArCoreApk
import io.github.danielyatacoblas.volumetra.R
import io.github.danielyatacoblas.volumetra.designsystem.GhostButton
import io.github.danielyatacoblas.volumetra.designsystem.GlassPanel
import io.github.danielyatacoblas.volumetra.designsystem.IsoBoxIllustration
import io.github.danielyatacoblas.volumetra.designsystem.MinTouchTarget
import io.github.danielyatacoblas.volumetra.designsystem.Overline
import io.github.danielyatacoblas.volumetra.designsystem.PrimaryButton
import io.github.danielyatacoblas.volumetra.designsystem.StatusPill
import io.github.danielyatacoblas.volumetra.designsystem.VRadius
import io.github.danielyatacoblas.volumetra.designsystem.VSpace
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme
import io.github.danielyatacoblas.volumetra.frames.DeviceCapabilities
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import io.github.danielyatacoblas.volumetra.frames.ImuGravitySensor
import io.github.danielyatacoblas.volumetra.frames.ImuMode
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
                stringResource(R.string.brand_overline),
                style = MaterialTheme.typography.labelSmall,
                color = VolumetraTheme.colors.accent,
                modifier = Modifier.weight(1f)
            )
            TextLink(stringResource(R.string.home_about), onAbout)
            val settingsLabel = stringResource(R.string.home_settings)
            IconButton(
                onClick = onSettings,
                // Material icon buttons are 40 dp; force the full 48 dp target.
                modifier = Modifier
                    .size(MinTouchTarget)
                    .testTag("open-settings")
                    .semantics { contentDescription = settingsLabel }
            ) { SettingsIcon(VolumetraTheme.colors.textSecondary) }
        }
        // Decorative illustration (no semantics); its fixed height holds no text.
        Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
            IsoBoxIllustration(Modifier.size(240.dp))
        }
        Text(
            stringResource(R.string.home_title),
            style = MaterialTheme.typography.displayMedium,
            color = VolumetraTheme.colors.textPrimary,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            stringResource(R.string.home_body),
            style = MaterialTheme.typography.bodyLarge,
            color = VolumetraTheme.colors.textSecondary
        )
        val c = caps
        if (!granted) {
            PrimaryButton(
                stringResource(R.string.home_allow_camera),
                { permission.launch(Manifest.permission.CAMERA) },
                Modifier.fillMaxWidth()
            )
        } else if (c != null) {
            PrimaryButton(
                stringResource(R.string.home_measure),
                { onMeasure(c.bestKind) },
                Modifier.fillMaxWidth().testTag("measure-best")
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(VSpace.s)) {
            GhostButton(stringResource(R.string.home_demo), onDemo, Modifier.weight(1f).testTag("measure-demo"))
            GhostButton(stringResource(R.string.home_history), onHistory, Modifier.weight(1f))
        }
        DeviceCard(caps, granted, imuMode)
        if (c?.arCore == DeviceCapabilities.ArSupport.SUPPORTED_NOT_INSTALLED) {
            GhostButton(
                stringResource(R.string.home_install_ar),
                { (context as? Activity)?.let { ArCoreApk.getInstance().requestInstall(it, true) } },
                Modifier.fillMaxWidth()
            )
        }
        if (c != null && c.bestKind != FrameSourceKind.CAMERAX) {
            TextLink(stringResource(R.string.home_no_ar_card), { onMeasure(FrameSourceKind.CAMERAX) })
        }
    }
}

@Composable
private fun DeviceCard(caps: DeviceCapabilities?, granted: Boolean, imuMode: ImuMode) {
    GlassPanel(Modifier.fillMaxWidth().testTag("device-card"), radius = VRadius.m) {
        Column(verticalArrangement = Arrangement.spacedBy(VSpace.s)) {
            Overline(stringResource(R.string.device_overline))
            when {
                !granted -> Text(
                    stringResource(R.string.device_no_permission),
                    color = VolumetraTheme.colors.textSecondary
                )

                caps == null -> Text(
                    stringResource(R.string.device_checking),
                    color = VolumetraTheme.colors.textSecondary
                )

                else -> {
                    CapabilityRow(
                        stringResource(R.string.device_arcore),
                        stringResource(arLabelRes(caps.arCore)),
                        caps.arCore == DeviceCapabilities.ArSupport.SUPPORTED_INSTALLED
                    )
                    CapabilityRow(
                        stringResource(R.string.device_depth),
                        stringResource(
                            when {
                                caps.rawDepthSupported -> R.string.device_raw_depth
                                caps.depthSupported -> R.string.yes
                                else -> R.string.no
                            }
                        ),
                        caps.depthSupported
                    )
                    CapabilityRow(
                        stringResource(R.string.device_mode),
                        stringResource(kindLabelRes(caps.bestKind)),
                        true
                    )
                    CapabilityRow(
                        stringResource(R.string.device_soc),
                        "${caps.socManufacturer} ${caps.socModel}".trim(),
                        null
                    )
                    CapabilityRow(stringResource(R.string.device_imu), stringResource(imuLabelRes(imuMode)), null)
                    CapabilityRow(
                        stringResource(R.string.device_accelerator),
                        stringResource(R.string.device_accelerator_chain),
                        null
                    )
                }
            }
        }
    }
}

/** Small text action with a 48 dp touch target, announced as a button. */
@Composable
private fun TextLink(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = MinTouchTarget)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = VSpace.s),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = VolumetraTheme.colors.textSecondary)
    }
}

/** "ARCore: Available" read as one item; the pill exposes the value as its state. */
@Composable
private fun CapabilityRow(label: String, value: String, ok: Boolean?) {
    Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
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

@StringRes
private fun arLabelRes(s: DeviceCapabilities.ArSupport): Int = when (s) {
    DeviceCapabilities.ArSupport.SUPPORTED_INSTALLED -> R.string.ar_available
    DeviceCapabilities.ArSupport.SUPPORTED_NOT_INSTALLED -> R.string.ar_not_installed
    DeviceCapabilities.ArSupport.UNSUPPORTED -> R.string.ar_unsupported
    DeviceCapabilities.ArSupport.UNKNOWN -> R.string.ar_unknown
}

@StringRes
internal fun kindLabelRes(kind: FrameSourceKind): Int = when (kind) {
    FrameSourceKind.ARCORE_DEPTH -> R.string.kind_ar_depth
    FrameSourceKind.ARCORE_PLANE -> R.string.kind_ar_plane
    FrameSourceKind.CAMERAX -> R.string.kind_camera_card
    FrameSourceKind.SYNTHETIC -> R.string.kind_demo
}

@StringRes
private fun imuLabelRes(mode: ImuMode): Int = when (mode) {
    ImuMode.FUSED_ROTATION_VECTOR -> R.string.imu_fused
    ImuMode.COMPLEMENTARY_FILTER -> R.string.imu_complementary
    ImuMode.ACCELEROMETER_ONLY -> R.string.imu_accelerometer_only
    ImuMode.NONE -> R.string.imu_none
}
