package io.github.danielyatacoblas.volumetra

import android.content.Intent
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.designsystem.ThemeMode
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** End-to-end on the emulator: the synthetic demo needs no camera, ARCore or model. */
@RunWith(AndroidJUnit4::class)
class DemoFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    private fun launch(route: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route)
        scenario = ActivityScenario.launch(intent)
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    @Test
    fun onboardingLeadsToHome() {
        launch("onboarding")
        repeat(2) { compose.onNodeWithTag("onboarding-next").performClick() }
        compose.onNodeWithText("Empezar").performClick()
        compose.onNodeWithTag("device-card").assertExists()
    }

    @Test
    fun demoMeasuresSavesAndShowsTicket() {
        launch("measure/SYNTHETIC")
        compose.waitUntil(DEMO_TIMEOUT_MS) {
            compose.onAllNodes(hasText("PESO VOLUMÉTRICO")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("thermal-chip").assertExists()
        compose.onNodeWithText("Guardar").performClick()
        compose.waitUntil(DEMO_TIMEOUT_MS) {
            compose.onAllNodes(hasTestTag("ticket")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Compartir CSV").assertExists()
    }

    @Test
    fun hudOpensDebugOverlayWithAccelerator() {
        launch("measure/SYNTHETIC")
        compose.onNodeWithTag("thermal-chip").performClick()
        compose.waitUntil(DEMO_TIMEOUT_MS) {
            compose.onAllNodes(hasText("Acelerador: CPU", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun historyShowsEmptyStateWithDemoLoader() {
        launch("history")
        compose.waitUntil(DEMO_TIMEOUT_MS) {
            compose.onAllNodes(hasTestTag("history-list")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun settingsSwitchesThemeAndPersistsIt() {
        launch("home")
        compose.onNodeWithTag("open-settings").performClick()
        compose.onNodeWithTag("settings").assertExists()
        compose.onNodeWithText("Claro").performClick()
        compose.onNodeWithText("Claro").assertIsSelected()
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as VolumetraApp
        assertThat(app.container.prefs.themeMode.value).isEqualTo(ThemeMode.LIGHT)
        // Leave the device default for the other tests.
        compose.onNodeWithText("Sistema").performClick()
        compose.onNodeWithText("Sistema").assertIsSelected()
    }

    private companion object {
        const val DEMO_TIMEOUT_MS = 120_000L
    }
}
