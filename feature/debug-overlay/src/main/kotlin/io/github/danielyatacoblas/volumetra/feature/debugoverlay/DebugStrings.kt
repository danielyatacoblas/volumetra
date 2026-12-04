package io.github.danielyatacoblas.volumetra.feature.debugoverlay

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import io.github.danielyatacoblas.volumetra.designsystem.currentLocale
import io.github.danielyatacoblas.volumetra.inference.ModelStatus
import io.github.danielyatacoblas.volumetra.perf.Reduction
import java.util.Locale

/**
 * Text templates of the debug overlay and the thermal HUD. Loaded from string resources by
 * [rememberDebugStrings]; tests build it by hand so [DebugFormat] stays a pure function.
 * Templates use `String.format` placeholders.
 */
data class DebugStrings(
    val locale: Locale,
    /** "FPS %1$s · dropped %2$d". */
    val fpsLine: String,
    /** "Accelerator: %1$s". */
    val accelerator: String,
    /** "Chain: %1$s". */
    val chain: String,
    /** "Thermal: —". */
    val thermalUnknown: String,
    /** "Thermal: %1$s · headroom(10 s) %2$s · mode %3$s". */
    val thermal: String,
    /** Shown when a value is not available ("n/a"). */
    val notAvailable: String,
    /** "Reduced: %1$s". */
    val reduced: String,
    val reductions: ReductionStrings,
    val model: ModelStatusStrings
) {
    fun format(template: String, vararg args: Any?): String = String.format(locale, template, *args)
}

/** Templates for [Reduction] items. */
data class ReductionStrings(
    val paused: String,
    /** "FPS %1$d→%2$d". */
    val fps: String,
    /** Plural-aware: "Inference every %d frames". */
    val inferEvery: (Int) -> String,
    /** "Resolution %1$s→%2$s". */
    val resolution: String,
    /** "Input %1$d→%2$d px". */
    val inputSize: String,
    /** "Model %1$s→%2$s". */
    val model: String,
    val powerEfficiency: String
) {
    fun text(reduction: Reduction, locale: Locale): String = when (reduction) {
        Reduction.Paused -> paused

        is Reduction.Fps -> String.format(locale, fps, reduction.from, reduction.to)

        is Reduction.InferEvery -> inferEvery(reduction.frames)

        is Reduction.Resolution -> String.format(
            locale,
            resolution,
            "${reduction.from.width}×${reduction.from.height}",
            "${reduction.to.width}×${reduction.to.height}"
        )

        is Reduction.InputSize -> String.format(locale, inputSize, reduction.from, reduction.to)

        is Reduction.Model -> String.format(locale, model, reduction.from.name, reduction.to.name)

        Reduction.PowerEfficiency -> powerEfficiency
    }
}

/** Templates for [ModelStatus]. */
data class ModelStatusStrings(
    val notLoaded: String,
    /** "Model not installed (%1$s): measuring with the centre reticle". */
    val missing: String,
    /** Placeholder for a missing model spec. */
    val noSpec: String,
    /** "%1$s on %2$s". */
    val loaded: String,
    /** "Could not load the model: %1$s". */
    val failed: String
) {
    fun text(status: ModelStatus, locale: Locale): String = when (status) {
        ModelStatus.NotLoaded -> notLoaded
        is ModelStatus.Missing -> String.format(locale, missing, status.assetPath ?: noSpec)
        is ModelStatus.Loaded -> String.format(locale, loaded, status.assetPath, status.accelerator?.name ?: "—")
        is ModelStatus.Failed -> String.format(locale, failed, status.message.orEmpty())
    }
}

/** [DebugStrings] for the current language. */
@Composable
fun rememberDebugStrings(): DebugStrings {
    val resources = LocalResources.current
    val locale = currentLocale()
    return remember(resources, locale) { debugStrings(resources, locale) }
}

/** Builds [DebugStrings] from [resources]. */
fun debugStrings(resources: Resources, locale: Locale): DebugStrings = DebugStrings(
    locale = locale,
    fpsLine = resources.getString(R.string.debug_fps_line),
    accelerator = resources.getString(R.string.debug_accelerator),
    chain = resources.getString(R.string.debug_chain),
    thermalUnknown = resources.getString(R.string.debug_thermal_unknown),
    thermal = resources.getString(R.string.debug_thermal),
    notAvailable = resources.getString(R.string.debug_not_available),
    reduced = resources.getString(R.string.debug_reduced),
    reductions = ReductionStrings(
        paused = resources.getString(R.string.debug_reduction_paused),
        fps = resources.getString(R.string.debug_reduction_fps),
        inferEvery = { n -> resources.getQuantityString(R.plurals.debug_reduction_infer_every, n, n) },
        resolution = resources.getString(R.string.debug_reduction_resolution),
        inputSize = resources.getString(R.string.debug_reduction_input),
        model = resources.getString(R.string.debug_reduction_model),
        powerEfficiency = resources.getString(R.string.debug_reduction_power)
    ),
    model = ModelStatusStrings(
        notLoaded = resources.getString(R.string.debug_model_not_loaded),
        missing = resources.getString(R.string.debug_model_missing),
        noSpec = resources.getString(R.string.debug_model_no_spec),
        loaded = resources.getString(R.string.debug_model_loaded),
        failed = resources.getString(R.string.debug_model_failed)
    )
)
