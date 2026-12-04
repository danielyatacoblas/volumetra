package io.github.danielyatacoblas.volumetra.perf

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SessionRecorderTest {
    private fun sample(elapsedMs: Long = 1_500, headroom: Float? = 0.85f, accelerator: String? = "GPU") =
        PerfSessionSample(
            elapsedMs = elapsedMs,
            thermalStatus = ThermalStatus.MODERATE,
            headroom10s = headroom,
            mode = GovernorMode.SAVER,
            inputSize = 320,
            inferEveryNFrames = 2,
            targetFps = 15,
            fps = 14.96,
            inferP50Ms = 12.34,
            inferP95Ms = 20.0,
            accelerator = accelerator
        )

    private fun lines(csv: String): List<String> = csv.removeSuffix("\n").split("\n")

    @Test
    fun emptyRecorderExportsHeaderOnly() {
        val recorder = SessionRecorder()
        assertThat(recorder.size).isEqualTo(0)
        assertThat(recorder.toCsv()).isEqualTo(SessionRecorder.HEADER + "\n")
    }

    @Test
    fun headerColumns() {
        assertThat(SessionRecorder.HEADER).isEqualTo(
            "elapsed_ms,thermal_status,headroom_10s,mode,input_size,infer_every_n_frames," +
                "target_fps,fps,infer_p50_ms,infer_p95_ms,accelerator"
        )
    }

    @Test
    fun rowIsFormattedWithRootLocale() {
        val recorder = SessionRecorder()
        recorder.add(sample())
        assertThat(lines(recorder.toCsv())).containsExactly(
            SessionRecorder.HEADER,
            "1500,MODERATE,0.850,SAVER,320,2,15,15.0,12.34,20.00,GPU"
        ).inOrder()
    }

    @Test
    fun nullsAndNanBecomeEmptyCells() {
        val recorder = SessionRecorder()
        recorder.add(sample(headroom = null, accelerator = null))
        recorder.add(sample(elapsedMs = 2_500, headroom = Float.NaN, accelerator = null))
        val rows = lines(recorder.toCsv()).drop(1)
        assertThat(rows).containsExactly(
            "1500,MODERATE,,SAVER,320,2,15,15.0,12.34,20.00,",
            "2500,MODERATE,,SAVER,320,2,15,15.0,12.34,20.00,"
        ).inOrder()
    }

    @Test
    fun rollsOverDroppingOldestRows() {
        val recorder = SessionRecorder(maxRows = 3)
        (1L..5L).forEach { recorder.add(sample(elapsedMs = it * 1_000)) }
        assertThat(recorder.size).isEqualTo(3)
        val elapsed = lines(recorder.toCsv()).drop(1).map { it.substringBefore(',') }
        assertThat(elapsed).containsExactly("3000", "4000", "5000").inOrder()
    }

    @Test
    fun clearRemovesRows() {
        val recorder = SessionRecorder()
        recorder.add(sample())
        recorder.clear()
        assertThat(recorder.size).isEqualTo(0)
        assertThat(lines(recorder.toCsv())).containsExactly(SessionRecorder.HEADER)
    }

    @Test
    fun acceleratorWithCommaAndQuotesIsQuoted() {
        val recorder = SessionRecorder()
        recorder.add(sample(accelerator = "GPU, delegate \"v2\""))
        assertThat(lines(recorder.toCsv())[1]).endsWith(",\"GPU, delegate \"\"v2\"\"\"")
    }
}
