package io.github.danielyatacoblas.volumetra

import android.content.Context
import io.github.danielyatacoblas.volumetra.feature.history.data.HistoryStore
import io.github.danielyatacoblas.volumetra.inference.InferenceEngineFactory
import io.github.danielyatacoblas.volumetra.inference.LiteRtEngine
import io.github.danielyatacoblas.volumetra.inference.ModelSpec
import io.github.danielyatacoblas.volumetra.perf.AndroidThermalMonitor
import io.github.danielyatacoblas.volumetra.perf.HintSessionManager
import io.github.danielyatacoblas.volumetra.perf.ModelTier
import io.github.danielyatacoblas.volumetra.perf.ThermalMonitor
import java.io.File

/** Manual DI: one instance per process. */
class AppContainer(private val context: Context) {
    val historyStore: HistoryStore by lazy { HistoryStore(File(context.filesDir, "history.tsv")) }
    val prefs: AppPrefs by lazy { AppPrefs(context) }
    val thermalMonitor: ThermalMonitor by lazy { AndroidThermalMonitor(context) }
    val hintSessions: HintSessionManager by lazy { HintSessionManager(context) }
    val engineFactory: InferenceEngineFactory by lazy { LiteRtEngine.Factory(context) }
    val photosDir: File get() = File(context.filesDir, "photos").apply { mkdirs() }
    val exportsDir: File get() = File(context.cacheDir, "exports").apply { mkdirs() }

    /** FULL = EfficientDet-Lite0. LITE falls back to the same model until a smaller one is trained. */
    fun specFor(tier: ModelTier): ModelSpec = when (tier) {
        ModelTier.FULL -> ModelSpec.EFFICIENTDET_LITE0
        ModelTier.LITE -> ModelSpec.EFFICIENTDET_LITE0
    }

    fun modelAvailable(spec: ModelSpec): Boolean {
        val dir = spec.assetPath.substringBeforeLast('/', "")
        val name = spec.assetPath.substringAfterLast('/')
        return runCatching { context.assets.list(dir)?.contains(name) == true }.getOrDefault(false)
    }
}
