package io.github.danielyatacoblas.volumetra.perf

import com.google.common.truth.Truth.assertThat
import kotlin.concurrent.thread
import kotlin.random.Random
import org.junit.Assert.assertThrows
import org.junit.Test

class LatencyHistogramTest {
    private fun ms(value: Long): Long = value * 1_000_000L

    @Test
    fun emptyHistogramReturnsZeros() {
        val h = LatencyHistogram()
        assertThat(h.count).isEqualTo(0)
        assertThat(h.percentileNanos(50.0)).isEqualTo(0L)
        assertThat(h.p50Ms).isEqualTo(0.0)
        assertThat(h.p95Ms).isEqualTo(0.0)
        assertThat(h.meanMs).isEqualTo(0.0)
    }

    @Test
    fun nearestRankPercentilesOnOneToHundred() {
        val h = LatencyHistogram(capacity = 128)
        (1L..100L).forEach { h.record(ms(it)) }
        assertThat(h.count).isEqualTo(100)
        assertThat(h.percentileNanos(50.0)).isEqualTo(ms(50))
        assertThat(h.percentileNanos(95.0)).isEqualTo(ms(95))
        assertThat(h.percentileNanos(99.0)).isEqualTo(ms(99))
        assertThat(h.percentileNanos(0.0)).isEqualTo(ms(1))
        assertThat(h.percentileNanos(100.0)).isEqualTo(ms(100))
        assertThat(h.p50Ms).isWithin(1e-9).of(50.0)
        assertThat(h.p95Ms).isWithin(1e-9).of(95.0)
    }

    @Test
    fun insertionOrderDoesNotMatter() {
        val h = LatencyHistogram(capacity = 128)
        (1L..100L).shuffled(Random(42)).forEach { h.record(ms(it)) }
        assertThat(h.p50Ms).isWithin(1e-9).of(50.0)
        assertThat(h.p95Ms).isWithin(1e-9).of(95.0)
    }

    @Test
    fun meanIsAverageInMs() {
        val h = LatencyHistogram()
        listOf(2L, 4L, 6L).forEach { h.record(ms(it)) }
        assertThat(h.meanMs).isWithin(1e-9).of(4.0)
    }

    @Test
    fun ringBufferOverwritesOldest() {
        val h = LatencyHistogram(capacity = 10)
        (1L..15L).forEach { h.record(ms(it)) }
        assertThat(h.count).isEqualTo(10)
        assertThat(h.percentileNanos(0.0)).isEqualTo(ms(6))
        assertThat(h.percentileNanos(100.0)).isEqualTo(ms(15))
    }

    @Test
    fun clearEmptiesBuffer() {
        val h = LatencyHistogram(capacity = 4)
        (1L..6L).forEach { h.record(ms(it)) }
        h.clear()
        assertThat(h.count).isEqualTo(0)
        assertThat(h.p95Ms).isEqualTo(0.0)
        h.record(ms(7))
        assertThat(h.count).isEqualTo(1)
        assertThat(h.p50Ms).isWithin(1e-9).of(7.0)
    }

    @Test
    fun statsMatchIndividualGetters() {
        val h = LatencyHistogram(capacity = 128)
        (1L..100L).forEach { h.record(ms(it)) }
        val stats = h.stats()
        assertThat(stats.count).isEqualTo(100)
        assertThat(stats.p50Ms).isWithin(1e-9).of(50.0)
        assertThat(stats.p95Ms).isWithin(1e-9).of(95.0)
    }

    @Test
    fun invalidArgumentsThrow() {
        assertThrows(IllegalArgumentException::class.java) { LatencyHistogram(capacity = 0) }
        val h = LatencyHistogram()
        assertThrows(IllegalArgumentException::class.java) { h.percentileNanos(101.0) }
        assertThrows(IllegalArgumentException::class.java) { h.percentileNanos(-1.0) }
    }

    @Test
    fun concurrentRecordAndReadSmoke() {
        val h = LatencyHistogram(capacity = 256)
        val writers = (1..4).map { t ->
            thread {
                repeat(5_000) { i -> h.record(t * 1_000L + i % 100) }
            }
        }
        val reader = thread {
            repeat(2_000) {
                h.percentileNanos(95.0)
                h.meanMs
            }
        }
        writers.forEach { it.join() }
        reader.join()
        assertThat(h.count).isEqualTo(256)
        assertThat(h.percentileNanos(0.0)).isAtLeast(1_000L)
        assertThat(h.percentileNanos(100.0)).isAtMost(4_099L)
    }

    @Test
    fun concurrentRecordKeepsEverySampleWhenCapacityAllows() {
        val h = LatencyHistogram(capacity = 10_000)
        val writers = (1..4).map { thread { repeat(1_000) { h.record(1L) } } }
        writers.forEach { it.join() }
        assertThat(h.count).isEqualTo(4_000)
    }
}
