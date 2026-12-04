package io.github.danielyatacoblas.volumetra.feature.debugoverlay

import io.github.danielyatacoblas.volumetra.inference.Attempt
import io.github.danielyatacoblas.volumetra.perf.PerfSnapshot
import io.github.danielyatacoblas.volumetra.perf.Stage
import java.util.Locale

/** Text lines of the debug overlay. Pure, so it is unit-tested. */
object DebugFormat {
    fun lines(perf: PerfSnapshot, attempts: List<Attempt>, modelStatus: String, droppedFrames: Long): List<String> {
        val out = mutableListOf<String>()
        out += String.format(Locale.ROOT, "FPS %.1f · descartados %d", perf.fps, droppedFrames)
        out += "Acelerador: ${perf.accelerator ?: "—"}"
        if (attempts.isNotEmpty()) {
            out += "Cadena: " + attempts.joinToString(" → ") { a ->
                if (a.error == null) "${a.accelerator} ok" else "${a.accelerator} ✗"
            }
        }
        if (modelStatus.isNotBlank()) out += modelStatus
        Stage.entries.forEach { stage ->
            val s = perf.stages[stage] ?: return@forEach
            if (s.count == 0) return@forEach
            out += String.format(
                Locale.ROOT,
                "%-7s p50 %6.1f ms  p95 %6.1f ms  n=%d",
                stage.name.lowercase(Locale.ROOT),
                s.p50Ms,
                s.p95Ms,
                s.count
            )
        }
        val thermal = perf.thermal
        out += if (thermal == null) {
            "Térmica: —"
        } else {
            val headroom = thermal.headroom10s?.let { String.format(Locale.ROOT, "%.2f", it) } ?: "n/d"
            "Térmica: ${thermal.status} · headroom(10 s) $headroom · modo ${perf.mode}"
        }
        if (perf.reductions.isNotEmpty()) out += "Bajó: " + perf.reductions.joinToString(", ")
        return out
    }
}
