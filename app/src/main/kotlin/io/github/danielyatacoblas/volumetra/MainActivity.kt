package io.github.danielyatacoblas.volumetra

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme
import io.github.danielyatacoblas.volumetra.ui.VolumetraNav

class MainActivity : ComponentActivity() {
    companion object {
        /** Optional start route ("home", "history", "measure/SYNTHETIC", ...): used for demos and screenshots. */
        const val EXTRA_ROUTE = "route"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VolumetraTheme { VolumetraNav(startRoute = intent?.getStringExtra(EXTRA_ROUTE)) }
        }
    }
}
