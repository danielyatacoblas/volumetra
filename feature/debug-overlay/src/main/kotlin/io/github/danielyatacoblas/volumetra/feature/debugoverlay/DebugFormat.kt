package io.github.danielyatacoblas.volumetra.feature.debugoverlay

import io.github.danielyatacoblas.volumetra.inference.Attempt
import io.github.danielyatacoblas.volumetra.inference.ModelStatus
import io.github.danielyatacoblas.volumetra.perf.PerfSnapshot
import io.github.danielyatacoblas.volumetra.perf.Stage
import java.util.Locale

/** Text lines of the debug overlay. Pure, so it is unit-tested. */
object DebugFormat {
    fun lines(
        perf: PerfSnapshot,
        attempts: List<Attempt>,
        modelStatus: ModelStatus?,
        droppedFrames: Long,
        strings: DebugStrings
    ): List<String> {
        val locale = strings.locale
        val out = mutableListOf<String>()
        out += strings.format(strings.fpsLine, String.format(locale, "%.1f", perf.fps), droppedFrames)
        out += strings.format(strings.accelerator, perf.accelerator ?: "—")
        if (attempts.isNotEmpty()) {
            out += strings.format(
                strings.chain,
                attempts.joinToString(" → ") { a ->
                    if (a.error == null) "${a.accelerator} ok" else "${a.accelerator} ✗"
                }
            )
        }
        if (modelStatus != null) out += strings.model.text(modelStatus, locale)
        Stage.entries.forEach { stage ->
            val s = perf.stages[stage] ?: return@forEach
            if (s.count == 0) return@forEach
            out += String.format(
                locale,
                "%-7s p50 %6.1f ms  p95 %6.1f ms  n=%d",
                stage.name.lowercase(Locale.ROOT),
                s.p50Ms,
                s.p95Ms,
                s.count
            )
        }
        val thermal = perf.thermal
        out += if (thermal == null) {
            strings.thermalUnknown
        } else {
            val headroom = thermal.headroom10s?.let { String.format(locale, "%.2f", it) } ?: strings.notAvailable
            strings.format(strings.thermal, thermal.status, headroom, perf.mode)
        }
        if (perf.reductions.isNotEmpty()) {
            out += strings.format(
                strings.reduced,
                perf.reductions.joinToString(", ") { strings.reductions.text(it, locale) }
            )
        }
        return out
    }
}
