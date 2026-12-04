package io.github.danielyatacoblas.volumetra.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real-device benchmarks (never the emulator). Build type `benchmark`: not debuggable,
 * profileable. Run: ./gradlew :benchmark:connectedBenchmarkAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class VolumetraBenchmarks {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun coldStartup() = rule.measureRepeated(
        packageName = TARGET,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        startupMode = StartupMode.COLD,
        iterations = STARTUP_ITERATIONS
    ) {
        pressHome()
        startActivityAndWait()
    }

    /** 60 s measuring in the synthetic demo: per-stage trace sections + frame timing. */
    @OptIn(ExperimentalMetricApi::class)
    @Test
    fun measureSixtySeconds() = rule.measureRepeated(
        packageName = TARGET,
        metrics = listOf(FrameTimingMetric()) + STAGES.map { TraceSectionMetric(it, TraceSectionMetric.Mode.Sum) },
        compilationMode = CompilationMode.Partial(),
        iterations = MEASURE_ITERATIONS,
        setupBlock = {
            pressHome()
            startActivityAndWait()
        }
    ) {
        device.findObject(By.text("Saltar"))?.click()
        device.wait(Until.hasObject(By.text("Ver demo")), RESULT_TIMEOUT_MS)
        device.findObject(By.text("Ver demo"))?.click()
        device.wait(Until.hasObject(By.text("Medida estable")), RESULT_TIMEOUT_MS)
        Thread.sleep(MEASURE_MS)
    }

    private companion object {
        const val TARGET = "io.github.danielyatacoblas.volumetra"
        const val STARTUP_ITERATIONS = 5
        const val MEASURE_ITERATIONS = 3
        const val RESULT_TIMEOUT_MS = 20_000L
        const val MEASURE_MS = 60_000L
        val STAGES = listOf("vol:yuv", "vol:pre", "vol:infer", "vol:post", "vol:depth")
    }
}
