package io.github.danielyatacoblas.volumetra.perf

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FpsCounterTest {
    private val clock = FakeClock()
    private val counter = FpsCounter(clock)

    @Test
    fun noTicksIsZero() {
        assertThat(counter.fps()).isEqualTo(0.0)
    }

    @Test
    fun thirtyTicksWithinOneSecondIsThirtyFps() {
        repeat(30) { i ->
            clock.now = i * 33_333_333L
            counter.tick()
        }
        assertThat(counter.fps()).isWithin(1e-9).of(30.0)
    }

    @Test
    fun slidingWindowOnlyCountsLastSecond() {
        // 40 ticks every 50 ms (0..1.95 s); window (0.95 s, 1.95 s] holds ticks 20..39.
        repeat(40) { i ->
            clock.now = i * 50_000_000L
            counter.tick()
        }
        assertThat(counter.fps()).isWithin(1e-9).of(20.0)
    }

    @Test
    fun silenceLongerThanWindowDropsToZero() {
        repeat(10) {
            counter.tick()
            clock.advanceMs(10)
        }
        clock.advanceMs(1_000)
        assertThat(counter.fps()).isEqualTo(0.0)
    }

    @Test
    fun customWindowScalesRate() {
        val halfSecond = FpsCounter(clock, windowNanos = 500_000_000L)
        repeat(5) {
            halfSecond.tick()
            clock.advanceMs(100)
        }
        // Ticks at 0..400 ms, now 500 ms: tick at 0 is evicted → 4 ticks / 0.5 s.
        assertThat(halfSecond.fps()).isWithin(1e-9).of(8.0)
    }
}
