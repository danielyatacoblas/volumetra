package io.github.danielyatacoblas.volumetra

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme
import io.github.danielyatacoblas.volumetra.designsystem.animatorDurationScale
import io.github.danielyatacoblas.volumetra.designsystem.isDark
import io.github.danielyatacoblas.volumetra.designsystem.isReducedMotion
import io.github.danielyatacoblas.volumetra.ui.VolumetraNav

class MainActivity : ComponentActivity() {
    companion object {
        /** Optional start route ("home", "history", "settings", "measure/SYNTHETIC", ...): for demos and screenshots. */
        const val EXTRA_ROUTE = "route"

        // Same scrims as the platform default for 3-button navigation.
        private val LightScrim = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
        private val DarkScrim = Color.argb(0x80, 0x1B, 0x20, 0x22)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = (application as VolumetraApp).container.prefs
        // Animations off in system settings: no theme cross-fade, illustrations drawn complete.
        val reducedMotion = isReducedMotion(animatorDurationScale())
        setContent {
            val themeMode by prefs.themeMode.collectAsState()
            val darkTheme = themeMode.isDark()
            var onCamera by remember { mutableStateOf(false) }
            // Light icons on dark content: dark theme, or the camera view (always dark, ADR 0006).
            val darkBars = darkTheme || onCamera
            DisposableEffect(darkBars) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkBars },
                    navigationBarStyle = SystemBarStyle.auto(LightScrim, DarkScrim) { darkBars }
                )
                onDispose {}
            }
            VolumetraTheme(darkTheme = darkTheme, reducedMotion = reducedMotion) {
                VolumetraNav(
                    startRoute = intent?.getStringExtra(EXTRA_ROUTE),
                    onCameraRouteChange = { onCamera = it }
                )
            }
        }
    }
}
