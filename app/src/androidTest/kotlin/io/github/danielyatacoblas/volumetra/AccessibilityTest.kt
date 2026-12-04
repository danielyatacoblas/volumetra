package io.github.danielyatacoblas.volumetra

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.designsystem.MinTouchTarget
import io.github.danielyatacoblas.volumetra.designsystem.R as DesignR
import io.github.danielyatacoblas.volumetra.designsystem.ReadoutDescription
import io.github.danielyatacoblas.volumetra.designsystem.ThemeMode
import io.github.danielyatacoblas.volumetra.designsystem.VFormat
import io.github.danielyatacoblas.volumetra.designsystem.VolumeChip
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme
import io.github.danielyatacoblas.volumetra.feature.history.R as HistoryR
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasureMode
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasurementRecord
import io.github.danielyatacoblas.volumetra.feature.history.data.TicketData
import io.github.danielyatacoblas.volumetra.feature.history.ui.TicketScreen
import io.github.danielyatacoblas.volumetra.feature.measure.Guidance
import io.github.danielyatacoblas.volumetra.feature.measure.MeasureUiState
import io.github.danielyatacoblas.volumetra.feature.measure.ui.MeasureActions
import io.github.danielyatacoblas.volumetra.feature.measure.ui.MeasureScreen
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import io.github.danielyatacoblas.volumetra.inference.Accelerator
import io.github.danielyatacoblas.volumetra.spatial.BoxDimensions
import io.github.danielyatacoblas.volumetra.ui.HomeScreen
import io.github.danielyatacoblas.volumetra.ui.SettingsScreen
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** TalkBack-facing semantics: labels, merged readouts, live announcement, headings and touch targets. */
@RunWith(AndroidJUnit4::class)
class AccessibilityTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** Without arguments the raw string is returned, so templates keep their placeholders. */
    private fun text(@StringRes id: Int, vararg args: Any): String =
        if (args.isEmpty()) compose.activity.getString(id) else compose.activity.getString(id, *args)

    private val locale: Locale get() = compose.activity.resources.configuration.locales[0]

    private fun readout(l: Double, w: Double, h: Double, kg: Double?): String = ReadoutDescription.of(
        l,
        w,
        h,
        kg,
        locale,
        withWeight = text(DesignR.string.ds_readout),
        withoutWeight = text(DesignR.string.ds_readout_no_weight)
    )

    @Test
    fun readoutIsReadAsOneDescription() {
        compose.setContent {
            VolumetraTheme {
                VolumeChip(40.0, 30.2, 20.1, 40.0 * 30.2 * 20.1, 4.857, Modifier.testTag("readout"))
            }
        }
        val expected = readout(40.0, 30.2, 20.1, 4.857)
        compose.onNodeWithTag("readout").assertContentDescriptionEquals(expected)
        if (locale.language == "en") {
            assertThat(expected).isEqualTo("40.0 by 30.2 by 20.1 centimetres, 4.86 kilograms volumetric")
        }
    }

    @Test
    fun stableMeasurementIsAnnouncedOncePolitely() {
        val unstable = MeasureUiState(
            kind = FrameSourceKind.SYNTHETIC,
            dimensions = BoxDimensions(0.40, 0.302, 0.201),
            stable = false,
            volumetricKg = 4.86,
            guidance = Guidance.HOLD_STILL
        )
        var state by mutableStateOf(unstable)
        compose.setContent { VolumetraTheme { MeasureScreen(state, null, NoActions) {} } }
        val announcement = compose.onNodeWithTag("stable-announcement")
        announcement.assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        announcement.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))

        state = unstable.copy(stable = true, guidance = Guidance.READY)
        compose.waitForIdle()
        val expected = readout(40.0, 30.2, 20.1, 4.86)
        announcement.assertContentDescriptionEquals(expected)

        // New frames while stable do not change the live region, so nothing is re-announced.
        state = state.copy(dimensions = BoxDimensions(0.401, 0.302, 0.201))
        compose.waitForIdle()
        announcement.assertContentDescriptionEquals(expected)
    }

    @Test
    fun settingsHasLabelsHeadingsAndLargeTargets() {
        compose.setContent {
            VolumetraTheme {
                SettingsScreen(ThemeMode.SYSTEM, {}, AppLanguage.SYSTEM, {}, {})
            }
        }
        compose.onNodeWithContentDescription(text(R.string.settings_back))
            .assertHasClickAction()
            .assertHeightIsAtLeast(MinTouchTarget)
        compose.onNode(isHeading() and hasText(text(R.string.settings_title))).assertExists()
        listOf("theme-mode", "app-language").forEach { group ->
            val chips = compose.onAllNodes(isSelectable() and hasAnyAncestor(hasTestTag(group)))
            val count = chips.fetchSemanticsNodes().size
            assertThat(count).isEqualTo(3)
            repeat(count) { chips[it].assertHeightIsAtLeast(MinTouchTarget) }
        }
    }

    @Test
    fun homeSettingsButtonHasLabel() {
        compose.setContent { VolumetraTheme { HomeScreen({}, {}, {}, {}, {}) } }
        compose.onNodeWithContentDescription(text(R.string.home_settings))
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
        compose.onNode(isHeading() and hasText(text(R.string.home_title))).assertExists()
    }

    @Test
    fun ticketRowsAreMergedAndStatusIsAState() {
        val record = MeasurementRecord("a11y-0001", 1L, 40.0, 30.2, 20.1, 4.86, 5000, MeasureMode.DEMO)
        compose.setContent { VolumetraTheme { TicketScreen(TicketData.of(record), false, {}, {}, {}) } }
        compose.onNode(hasStateDescription(text(HistoryR.string.history_status_pending))).assertExists()
        val length = text(HistoryR.string.ticket_length)
        val value = text(HistoryR.string.history_value_cm, VFormat.cm(40.0, locale))
        compose.onNode(hasText(length) and hasText(value)).assertExists()
        compose.onNodeWithTag("share-pdf")
            .assertHasClickAction()
            .assertHeightIsAtLeast(MinTouchTarget)
    }

    private object NoActions : MeasureActions {
        override fun onSave() = Unit
        override fun onFreeze(frozen: Boolean) = Unit
        override fun onReset() = Unit
        override fun onManualResult(dimensions: BoxDimensions) = Unit
        override fun onForceAccelerator(accelerator: Accelerator?) = Unit
        override fun onExportSession() = Unit
        override fun onDivisorChange(divisor: Int) = Unit
    }
}
