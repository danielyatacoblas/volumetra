package io.github.danielyatacoblas.volumetra.feature.debugoverlay

import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.inference.Accelerator
import io.github.danielyatacoblas.volumetra.inference.Attempt
import io.github.danielyatacoblas.volumetra.inference.ModelStatus
import io.github.danielyatacoblas.volumetra.perf.AnalysisResolution
import io.github.danielyatacoblas.volumetra.perf.GovernorMode
import io.github.danielyatacoblas.volumetra.perf.PerfSnapshot
import io.github.danielyatacoblas.volumetra.perf.Reduction
import io.github.danielyatacoblas.volumetra.perf.Stage
import io.github.danielyatacoblas.volumetra.perf.StageStats
import io.github.danielyatacoblas.volumetra.perf.ThermalReading
import io.github.danielyatacoblas.volumetra.perf.ThermalStatus
import java.util.Locale
import org.junit.Test

class DebugFormatTest {
    private val perf = PerfSnapshot(
        fps = 29.5,
        stages = mapOf(Stage.INFER to StageStats(7.25, 11.5, 40), Stage.YUV to StageStats(0.0, 0.0, 0)),
        accelerator = "GPU",
        thermal = ThermalReading(ThermalStatus.MODERATE, 0.86f),
        mode = GovernorMode.SAVER,
        reductions = listOf(Reduction.Fps(30, 15))
    )

    /** Same templates as values-es/strings.xml (the app's original wording). */
    private val spanish = DebugStrings(
        locale = Locale.forLanguageTag("es"),
        fpsLine = "FPS %1\$s · descartados %2\$d",
        accelerator = "Acelerador: %1\$s",
        chain = "Cadena: %1\$s",
        thermalUnknown = "Térmica: —",
        thermal = "Térmica: %1\$s · headroom(10 s) %2\$s · modo %3\$s",
        notAvailable = "n/d",
        reduced = "Bajó: %1\$s",
        reductions = ReductionStrings(
            paused = "Inferencia pausada",
            fps = "FPS %1\$d→%2\$d",
            inferEvery = { n -> "Inferencia cada $n frames" },
            resolution = "Resolución %1\$s→%2\$s",
            inputSize = "Entrada %1\$d→%2\$d px",
            model = "Modelo %1\$s→%2\$s",
            powerEfficiency = "Eficiencia energética (ADPF)"
        ),
        model = ModelStatusStrings(
            notLoaded = "Modelo sin cargar",
            missing = "Modelo no instalado (%1\$s): medición por mira central",
            noSpec = "sin spec",
            loaded = "%1\$s en %2\$s",
            failed = "No se pudo cargar el modelo: %1\$s"
        )
    )

    private val english = spanish.copy(locale = Locale.ENGLISH, fpsLine = "FPS %1\$s · dropped %2\$d")

    @Test
    fun showsFpsAcceleratorAndChain() {
        val lines = DebugFormat.lines(
            perf,
            listOf(Attempt(Accelerator.NPU, "sin runtime"), Attempt(Accelerator.GPU, null)),
            ModelStatus.Loaded("models/detector.tflite", Accelerator.GPU),
            3,
            spanish
        )
        assertThat(lines[0]).isEqualTo("FPS 29,5 · descartados 3")
        assertThat(lines).contains("Acelerador: GPU")
        assertThat(lines).contains("Cadena: NPU ✗ → GPU ok")
        assertThat(lines).contains("models/detector.tflite en GPU")
    }

    @Test
    fun numbersFollowTheLocale() {
        val lines = DebugFormat.lines(perf, emptyList(), null, 3, english)
        assertThat(lines[0]).isEqualTo("FPS 29.5 · dropped 3")
        assertThat(lines.any { it.startsWith("infer") && it.contains("p50    7.3 ms") }).isTrue()
    }

    @Test
    fun showsOnlyStagesWithSamples() {
        val lines = DebugFormat.lines(perf, emptyList(), null, 0, spanish)
        assertThat(lines.any { it.startsWith("infer") && it.contains("p50    7,3 ms") }).isTrue()
        assertThat(lines.none { it.startsWith("yuv") }).isTrue()
    }

    @Test
    fun showsThermalAndReductions() {
        val lines = DebugFormat.lines(perf, emptyList(), null, 0, spanish)
        assertThat(lines).contains("Térmica: MODERATE · headroom(10 s) 0,86 · modo SAVER")
        assertThat(lines).contains("Bajó: FPS 30→15")
    }

    @Test
    fun missingThermalAndHeadroom() {
        val noThermal = DebugFormat.lines(perf.copy(thermal = null), emptyList(), null, 0, spanish)
        assertThat(noThermal).contains("Térmica: —")
        val noHeadroom =
            DebugFormat.lines(perf.copy(thermal = ThermalReading(ThermalStatus.NONE)), emptyList(), null, 0, spanish)
        assertThat(noHeadroom.any { it.contains("headroom(10 s) n/d") }).isTrue()
    }

    @Test
    fun emptySnapshotHasNoAccelerator() {
        val lines = DebugFormat.lines(PerfSnapshot.EMPTY, emptyList(), null, 0, spanish)
        assertThat(lines).contains("Acelerador: —")
    }

    @Test
    fun everyReductionAndModelStatusHasText() {
        val r = spanish.reductions
        val es = spanish.locale
        assertThat(r.text(Reduction.Paused, es)).isEqualTo("Inferencia pausada")
        assertThat(r.text(Reduction.InferEvery(2), es)).isEqualTo("Inferencia cada 2 frames")
        assertThat(r.text(Reduction.Resolution(AnalysisResolution.HIGH, AnalysisResolution.LOW), es))
            .isEqualTo("Resolución 640×480→320×240")
        assertThat(r.text(Reduction.InputSize(320, 256), es)).isEqualTo("Entrada 320→256 px")
        val m = spanish.model
        assertThat(m.text(ModelStatus.Missing(null), es))
            .isEqualTo("Modelo no instalado (sin spec): medición por mira central")
        assertThat(m.text(ModelStatus.Failed("boom"), es)).isEqualTo("No se pudo cargar el modelo: boom")
        assertThat(m.text(ModelStatus.NotLoaded, es)).isEqualTo("Modelo sin cargar")
    }
}
