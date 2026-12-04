package io.github.danielyatacoblas.volumetra.perf

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ThermalGovernorTest {
    private val clock = FakeClock()
    private val governor = ThermalGovernor(clock, sdkInt = 35, cooldownMs = 10_000)

    private fun at(seconds: Double, status: ThermalStatus, headroom: Float? = null): GovernorDecision {
        clock.now = (seconds * 1_000_000_000L).toLong()
        return governor.onReading(ThermalReading(status, headroom10s = headroom))
    }

    @Test
    fun initialDecisionIsNormal() {
        val initial = governor.decisions.value
        assertThat(initial.level).isEqualTo(ThermalStatus.NONE)
        assertThat(initial.mode).isEqualTo(GovernorMode.NORMAL)
        assertThat(initial.policy).isEqualTo(PolicyTable.DEFAULT.policyFor(ThermalStatus.NONE, 35))
        assertThat(initial.reductions).isEmpty()
        assertThat(initial.changed).isFalse()
    }

    @Test
    fun escalationIsImmediateAndCanSkipLevels() {
        val d = at(0.0, ThermalStatus.SEVERE)
        assertThat(d.level).isEqualTo(ThermalStatus.SEVERE)
        assertThat(d.mode).isEqualTo(GovernorMode.SAVER)
        assertThat(d.changed).isTrue()
        val critical = at(0.5, ThermalStatus.CRITICAL)
        assertThat(critical.level).isEqualTo(ThermalStatus.CRITICAL)
        assertThat(critical.mode).isEqualTo(GovernorMode.CRITICAL)
        assertThat(critical.policy.paused).isTrue()
    }

    @Test
    fun noDeEscalationBeforeCooldown() {
        at(0.0, ThermalStatus.SEVERE)
        at(1.0, ThermalStatus.NONE)
        val d = at(10.999, ThermalStatus.NONE)
        assertThat(d.level).isEqualTo(ThermalStatus.SEVERE)
        assertThat(d.changed).isFalse()
    }

    @Test
    fun deEscalatesOneLevelPerCooldown() {
        at(0.0, ThermalStatus.SEVERE)
        at(1.0, ThermalStatus.NONE) // lower level first observed
        val first = at(11.0, ThermalStatus.NONE)
        assertThat(first.level).isEqualTo(ThermalStatus.MODERATE)
        assertThat(first.changed).isTrue()

        assertThat(at(20.0, ThermalStatus.NONE).level).isEqualTo(ThermalStatus.MODERATE)
        val second = at(21.0, ThermalStatus.NONE)
        assertThat(second.level).isEqualTo(ThermalStatus.LIGHT)
        assertThat(second.mode).isEqualTo(GovernorMode.NORMAL)

        assertThat(at(31.0, ThermalStatus.NONE).level).isEqualTo(ThermalStatus.NONE)
        val settled = at(41.0, ThermalStatus.NONE)
        assertThat(settled.level).isEqualTo(ThermalStatus.NONE)
        assertThat(settled.changed).isFalse()
    }

    @Test
    fun readingAtCurrentLevelRestartsCooldown() {
        at(0.0, ThermalStatus.MODERATE)
        at(1.0, ThermalStatus.NONE)
        at(9.0, ThermalStatus.MODERATE) // resets the wait
        at(10.0, ThermalStatus.NONE)
        assertThat(at(19.0, ThermalStatus.NONE).level).isEqualTo(ThermalStatus.MODERATE)
        assertThat(at(20.0, ThermalStatus.NONE).level).isEqualTo(ThermalStatus.LIGHT)
    }

    @Test
    fun flappingInputDoesNotFlap() {
        val changes = mutableListOf<ThermalStatus>()
        for (i in 0..60) {
            val status = if (i % 2 == 0) ThermalStatus.MODERATE else ThermalStatus.NONE
            val d = at(i.toDouble(), status)
            if (d.changed) changes += d.level
            assertThat(d.level).isEqualTo(ThermalStatus.MODERATE)
        }
        assertThat(changes).containsExactly(ThermalStatus.MODERATE)
    }

    @Test
    fun changedOnlyWhenLevelChanges() {
        assertThat(at(0.0, ThermalStatus.NONE).changed).isFalse()
        assertThat(at(1.0, ThermalStatus.LIGHT).changed).isTrue()
        assertThat(at(2.0, ThermalStatus.LIGHT).changed).isFalse()
        assertThat(at(3.0, ThermalStatus.MODERATE).changed).isTrue()
        assertThat(at(4.0, ThermalStatus.MODERATE).changed).isFalse()
    }

    @Test
    fun headroomDrivesEffectiveLevel() {
        val d = at(0.0, ThermalStatus.NONE, headroom = 0.9f)
        assertThat(d.level).isEqualTo(ThermalStatus.MODERATE)
        assertThat(d.mode).isEqualTo(GovernorMode.SAVER)
    }

    @Test
    fun stateFlowTracksLatestDecision() {
        at(0.0, ThermalStatus.SEVERE)
        assertThat(governor.decisions.value.level).isEqualTo(ThermalStatus.SEVERE)
        at(1.0, ThermalStatus.EMERGENCY)
        assertThat(governor.decisions.value.level).isEqualTo(ThermalStatus.EMERGENCY)
        assertThat(governor.decisions.value.mode).isEqualTo(GovernorMode.CRITICAL)
    }

    @Test
    fun zeroCooldownStillStepsOneLevelPerReading() {
        val fast = ThermalGovernor(clock, sdkInt = 35, cooldownMs = 0)
        clock.now = 0
        fast.onReading(ThermalReading(ThermalStatus.SEVERE))
        assertThat(fast.onReading(ThermalReading(ThermalStatus.NONE)).level).isEqualTo(ThermalStatus.MODERATE)
        assertThat(fast.onReading(ThermalReading(ThermalStatus.NONE)).level).isEqualTo(ThermalStatus.LIGHT)
    }

    @Test
    fun moderateReductionsText() {
        assertThat(at(0.0, ThermalStatus.MODERATE).reductions)
            .containsExactly(Reduction.Fps(30, 15), Reduction.InferEvery(2))
            .inOrder()
    }

    @Test
    fun severeReductionsTextOnApi35() {
        assertThat(at(0.0, ThermalStatus.SEVERE).reductions).containsExactly(
            Reduction.Fps(30, 15),
            Reduction.InferEvery(2),
            Reduction.Resolution(AnalysisResolution.HIGH, AnalysisResolution.LOW),
            Reduction.InputSize(320, 256),
            Reduction.Model(ModelTier.FULL, ModelTier.LITE),
            Reduction.PowerEfficiency
        ).inOrder()
    }

    @Test
    fun severeReductionsTextBelowApi35() {
        val old = ThermalGovernor(clock, sdkInt = 33)
        val d = old.onReading(ThermalReading(ThermalStatus.SEVERE))
        assertThat(d.policy.preferPowerEfficiency).isFalse()
        assertThat(d.reductions).doesNotContain(Reduction.PowerEfficiency)
        assertThat(d.reductions).hasSize(5)
    }

    @Test
    fun criticalReductionIsPause() {
        assertThat(at(0.0, ThermalStatus.CRITICAL).reductions).containsExactly(Reduction.Paused)
    }

    @Test
    fun reductionsHelperIsEmptyForNormal() {
        val normal = PolicyTable.DEFAULT.normal
        assertThat(GovernorDecision.reductions(normal, normal)).isEmpty()
    }
}
