package io.github.danielyatacoblas.volumetra.perf

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class StageTimerTest {
    private class RecordingTracer : Tracer {
        val events = mutableListOf<String>()

        override fun begin(name: String) {
            events += "begin:$name"
        }

        override fun end() {
            events += "end"
        }
    }

    private val clock = FakeClock()
    private val tracer = RecordingTracer()
    private val timer = StageTimer(clock, tracer)

    @Test
    fun measureRecordsElapsedTimeFromClock() {
        timer.measure(Stage.INFER) { clock.advanceMs(5) }
        timer.measure(Stage.INFER) { clock.advanceMs(15) }
        val stats = timer.stats(Stage.INFER)
        assertThat(stats.count).isEqualTo(2)
        assertThat(stats.p50Ms).isWithin(1e-9).of(5.0)
        assertThat(stats.p95Ms).isWithin(1e-9).of(15.0)
    }

    @Test
    fun measureReturnsBlockValue() {
        val result = timer.measure(Stage.POST) { 42 }
        assertThat(result).isEqualTo(42)
    }

    @Test
    fun tracerBeginAndEndAreBalancedAndOrdered() {
        timer.measure(Stage.PRE) { clock.advanceMs(1) }
        timer.measure(Stage.INFER) { clock.advanceMs(1) }
        assertThat(tracer.events)
            .containsExactly("begin:vol:pre", "end", "begin:vol:infer", "end")
            .inOrder()
    }

    @Test
    fun nestedMeasureClosesInnerFirst() {
        timer.measure(Stage.CAPTURE) {
            clock.advanceMs(1)
            timer.measure(Stage.YUV) { clock.advanceMs(2) }
        }
        assertThat(tracer.events)
            .containsExactly("begin:vol:capture", "begin:vol:yuv", "end", "end")
            .inOrder()
        assertThat(timer.stats(Stage.CAPTURE).p50Ms).isWithin(1e-9).of(3.0)
        assertThat(timer.stats(Stage.YUV).p50Ms).isWithin(1e-9).of(2.0)
    }

    @Test
    fun endIsCalledAndDurationRecordedWhenBlockThrows() {
        assertThrows(IllegalStateException::class.java) {
            timer.measure(Stage.DEPTH) {
                clock.advanceMs(7)
                throw IllegalStateException("boom")
            }
        }
        assertThat(tracer.events).containsExactly("begin:vol:depth", "end").inOrder()
        val stats = timer.stats(Stage.DEPTH)
        assertThat(stats.count).isEqualTo(1)
        assertThat(stats.p50Ms).isWithin(1e-9).of(7.0)
    }

    @Test
    fun recordAddsExternalDurationAndClampsNegative() {
        timer.record(Stage.RENDER, 4_000_000L)
        timer.record(Stage.RENDER, -5L)
        val stats = timer.stats(Stage.RENDER)
        assertThat(stats.count).isEqualTo(2)
        assertThat(timer.stats(Stage.RENDER).p95Ms).isWithin(1e-9).of(4.0)
        assertThat(stats.p50Ms).isEqualTo(0.0)
    }

    @Test
    fun unmeasuredStageIsEmpty() {
        assertThat(timer.stats(Stage.YUV)).isEqualTo(StageStats.EMPTY)
    }

    @Test
    fun snapshotCoversAllStagesAndResetClears() {
        timer.measure(Stage.INFER) { clock.advanceMs(10) }
        val snapshot = timer.snapshot()
        assertThat(snapshot.keys).containsExactlyElementsIn(Stage.entries).inOrder()
        assertThat(snapshot.getValue(Stage.INFER).count).isEqualTo(1)
        assertThat(snapshot.getValue(Stage.PRE).count).isEqualTo(0)

        timer.reset()
        assertThat(timer.snapshot().values.all { it.count == 0 }).isTrue()
    }

    @Test
    fun stageTraceNamesArePrefixed() {
        assertThat(Stage.entries.map { it.traceName }).containsExactly(
            "vol:capture",
            "vol:yuv",
            "vol:pre",
            "vol:infer",
            "vol:post",
            "vol:depth",
            "vol:render"
        ).inOrder()
    }
}
