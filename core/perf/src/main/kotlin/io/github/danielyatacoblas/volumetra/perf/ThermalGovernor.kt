package io.github.danielyatacoblas.volumetra.perf

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Governor output. [reductions] are Spanish UI strings relative to the NORMAL policy;
 * [changed] is true only when [level] differs from the previous decision.
 */
data class GovernorDecision(
    val mode: GovernorMode,
    val level: ThermalStatus,
    val policy: PipelinePolicy,
    val reductions: List<String>,
    val changed: Boolean
) {
    companion object {
        /** Human-readable differences of [policy] vs [normal]; a paused policy yields only "Inferencia pausada". */
        fun reductions(normal: PipelinePolicy, policy: PipelinePolicy): List<String> {
            if (policy.paused) return listOf("Inferencia pausada")
            val out = mutableListOf<String>()
            if (policy.targetFps != normal.targetFps) {
                out += "FPS ${normal.targetFps}→${policy.targetFps}"
            }
            if (policy.inferEveryNFrames != normal.inferEveryNFrames) {
                out += "Inferencia cada ${policy.inferEveryNFrames} frames"
            }
            if (policy.resolution != normal.resolution) {
                val from = normal.resolution
                val to = policy.resolution
                out += "Resolución ${from.width}×${from.height}→${to.width}×${to.height}"
            }
            if (policy.inputSize != normal.inputSize) {
                out += "Entrada ${normal.inputSize}→${policy.inputSize} px"
            }
            if (policy.modelTier != normal.modelTier) {
                out += "Modelo ${normal.modelTier.name}→${policy.modelTier.name}"
            }
            if (policy.preferPowerEfficiency && !normal.preferPowerEfficiency) {
                out += "Eficiencia energética (ADPF)"
            }
            return out
        }
    }
}

/**
 * Turns thermal readings into pipeline decisions with hysteresis.
 * Escalation is immediate. De-escalation drops one level at a time, and only after a lower
 * level has been observed continuously for [cooldownMs]; a reading back at the current level
 * restarts the wait. Thread-safe.
 */
class ThermalGovernor(
    private val clock: NanoClock,
    private val sdkInt: Int,
    private val cooldownMs: Long = 10_000,
    private val table: PolicyTable = PolicyTable.DEFAULT
) {
    private val lock = Any()
    private var level: ThermalStatus = ThermalStatus.NONE
    private var lowerSinceNanos: Long? = null

    private val _decisions = MutableStateFlow(decisionFor(ThermalStatus.NONE, changed = false))
    val decisions: StateFlow<GovernorDecision> = _decisions.asStateFlow()

    /** Applies [reading] (via [ThermalReading.effectiveStatus]) and publishes the decision. */
    fun onReading(reading: ThermalReading): GovernorDecision = synchronized(lock) {
        val target = reading.effectiveStatus()
        val now = clock.nanos()
        val previous = level
        if (target > level) {
            level = target
            lowerSinceNanos = null
        } else if (target == level) {
            lowerSinceNanos = null
        } else {
            stepDownIfCooled(target, now)
        }
        val decision = decisionFor(level, changed = level != previous)
        _decisions.value = decision
        decision
    }

    private fun stepDownIfCooled(target: ThermalStatus, now: Long) {
        val since = lowerSinceNanos ?: now.also { lowerSinceNanos = it }
        if (now - since >= cooldownMs * NANOS_PER_MS) {
            level = ThermalStatus.entries[level.ordinal - 1]
            // Next step needs a fresh full cooldown.
            lowerSinceNanos = if (target < level) now else null
        }
    }

    private fun decisionFor(status: ThermalStatus, changed: Boolean): GovernorDecision {
        val policy = table.policyFor(status, sdkInt)
        val normal = table.policyFor(ThermalStatus.NONE, sdkInt)
        return GovernorDecision(
            mode = table.modeFor(status),
            level = status,
            policy = policy,
            reductions = GovernorDecision.reductions(normal, policy),
            changed = changed
        )
    }

    private companion object {
        const val NANOS_PER_MS = 1_000_000L
    }
}
