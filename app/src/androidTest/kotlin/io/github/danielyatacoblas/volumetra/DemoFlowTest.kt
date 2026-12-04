package io.github.danielyatacoblas.volumetra

import android.content.Intent
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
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
import io.github.danielyatacoblas.volumetra.designsystem.R as DesignR
import io.github.danielyatacoblas.volumetra.designsystem.ThemeMode
import io.github.danielyatacoblas.volumetra.feature.debugoverlay.R as DebugR
import io.github.danielyatacoblas.volumetra.feature.history.R as HistoryR
import io.github.danielyatacoblas.volumetra.feature.measure.R as MeasureR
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

    /** Text as the running activity shows it, so the test passes in any app or system language. */
    private fun text(@StringRes id: Int, vararg args: Any): String {
        var out = ""
        scenario!!.onActivity { out = if (args.isEmpty()) it.getString(id) else it.getString(id, *args) }
        return out
    }

    /** [Overline] upper-cases its text with the UI locale. */
    private fun overline(@StringRes id: Int): String {
        var out = ""
        scenario!!.onActivity { out = it.getString(id).uppercase(it.resources.configuration.locales[0]) }
        return out
    }

    @Test
    fun onboardingLeadsToHome() {
        launch("onboarding")
        repeat(2) { compose.onNodeWithTag("onboarding-next").performClick() }
        compose.onNodeWithText(text(R.string.onboarding_start)).performClick()
        compose.onNodeWithTag("device-card").assertExists()
    }

    @Test
    fun demoMeasuresSavesAndShowsTicket() {
        launch("measure/SYNTHETIC")
        val volumetricWeight = overline(DesignR.string.ds_volumetric_weight)
        compose.waitUntil(DEMO_TIMEOUT_MS) {
            compose.onAllNodes(hasText(volumetricWeight)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("thermal-chip").assertExists()
        compose.onNodeWithText(text(MeasureR.string.measure_save)).performClick()
        compose.waitUntil(DEMO_TIMEOUT_MS) {
            compose.onAllNodes(hasTestTag("ticket")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(text(HistoryR.string.ticket_share_csv)).assertExists()
    }

    @Test
    fun hudOpensDebugOverlayWithAccelerator() {
        launch("measure/SYNTHETIC")
        compose.onNodeWithTag("thermal-chip").performClick()
        val accelerator = text(DebugR.string.debug_accelerator, "CPU")
        compose.waitUntil(DEMO_TIMEOUT_MS) {
            compose.onAllNodes(hasText(accelerator, substring = true)).fetchSemanticsNodes().isNotEmpty()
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
        // "System" also labels the language row: match inside the theme chips only.
        val light = hasText(text(R.string.theme_light)) and hasAnyAncestor(hasTestTag("theme-mode"))
        val system = hasText(text(R.string.theme_system)) and hasAnyAncestor(hasTestTag("theme-mode"))
        compose.onNode(light).performClick()
        compose.onNode(light).assertIsSelected()
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as VolumetraApp
        assertThat(app.container.prefs.themeMode.value).isEqualTo(ThemeMode.LIGHT)
        // Leave the device default for the other tests.
        compose.onNode(system).performClick()
        compose.onNode(system).assertIsSelected()
    }

    @Test
    fun settingsShowsLanguageRowOnlyWithPerAppLanguages() {
        launch("settings")
        compose.onNodeWithTag("settings").assertExists()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            compose.onNodeWithTag("app-language").assertExists()
            compose.onNodeWithText(text(R.string.language_english)).assertExists()
            compose.onNodeWithText(text(R.string.language_spanish)).assertExists()
        } else {
            compose.onNodeWithTag("app-language").assertDoesNotExist()
        }
    }

    private companion object {
        const val DEMO_TIMEOUT_MS = 120_000L
    }
}
