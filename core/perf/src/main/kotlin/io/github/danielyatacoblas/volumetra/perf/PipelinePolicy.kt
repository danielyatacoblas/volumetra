package io.github.danielyatacoblas.volumetra.perf

/** Camera analysis resolution. */
enum class AnalysisResolution(val width: Int, val height: Int) {
    HIGH(640, 480),
    LOW(320, 240)
}

/** Detector model variant. */
enum class ModelTier { FULL, LITE }

/** What the vision pipeline should do right now. [paused] = freeze the last measurement. */
data class PipelinePolicy(
    val inputSize: Int,
    val inferEveryNFrames: Int,
    val targetFps: Int,
    val resolution: AnalysisResolution,
    val modelTier: ModelTier,
    val preferPowerEfficiency: Boolean,
    val paused: Boolean
)

/** Governor mode shown as a UI chip: Normal / Ahorro / Crítico. */
enum class GovernorMode { NORMAL, SAVER, CRITICAL }

/** Thermal status → pipeline policy. */
data class PolicyTable(
    val normal: PipelinePolicy,
    val moderate: PipelinePolicy,
    val severe: PipelinePolicy,
    val critical: PipelinePolicy
) {
    /** Policy for [status]; preferPowerEfficiency is forced off below API 35 (no platform support). */
    fun policyFor(status: ThermalStatus, sdkInt: Int): PipelinePolicy {
        val base = when (status) {
            ThermalStatus.NONE, ThermalStatus.LIGHT -> normal
            ThermalStatus.MODERATE -> moderate
            ThermalStatus.SEVERE -> severe
            ThermalStatus.CRITICAL, ThermalStatus.EMERGENCY, ThermalStatus.SHUTDOWN -> critical
        }
        return if (sdkInt >= MIN_SDK_POWER_EFFICIENCY) base else base.copy(preferPowerEfficiency = false)
    }

    fun modeFor(status: ThermalStatus): GovernorMode = when (status) {
        ThermalStatus.NONE, ThermalStatus.LIGHT -> GovernorMode.NORMAL
        ThermalStatus.MODERATE, ThermalStatus.SEVERE -> GovernorMode.SAVER
        ThermalStatus.CRITICAL, ThermalStatus.EMERGENCY, ThermalStatus.SHUTDOWN -> GovernorMode.CRITICAL
    }

    companion object {
        /** First API with PerformanceHintManager.Session.setPreferPowerEfficiency. */
        const val MIN_SDK_POWER_EFFICIENCY = 35

        private val NORMAL_POLICY = PipelinePolicy(
            inputSize = 320,
            inferEveryNFrames = 1,
            targetFps = 30,
            resolution = AnalysisResolution.HIGH,
            modelTier = ModelTier.FULL,
            preferPowerEfficiency = false,
            paused = false
        )

        private val SEVERE_POLICY = PipelinePolicy(
            inputSize = 256,
            inferEveryNFrames = 2,
            targetFps = 15,
            resolution = AnalysisResolution.LOW,
            modelTier = ModelTier.LITE,
            preferPowerEfficiency = true,
            paused = false
        )

        /**
         * Plan: NONE–LIGHT full quality; MODERATE infer every 2 frames at 15 FPS; SEVERE also
         * 256 px input, LOW res, LITE model, power efficiency; CRITICAL+ paused (keeps SEVERE knobs).
         */
        val DEFAULT = PolicyTable(
            normal = NORMAL_POLICY,
            moderate = NORMAL_POLICY.copy(inferEveryNFrames = 2, targetFps = 15),
            severe = SEVERE_POLICY,
            critical = SEVERE_POLICY.copy(paused = true)
        )
    }
}
