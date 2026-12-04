package io.github.danielyatacoblas.volumetra.perf

import android.content.Context
import android.os.Build
import android.os.PerformanceHintManager
import androidx.annotation.RequiresApi
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Creates ADPF hint sessions; falls back to [NoOpHintSession] and explains why in [statusMessage]. */
class HintSessionManager(context: Context) {
    private val manager: PerformanceHintManager? =
        context.getSystemService(PerformanceHintManager::class.java)

    private val status = AtomicReference(if (manager == null) MSG_NO_MANAGER else MSG_IDLE)

    /** "ADPF hint session activa", or the reason no session is active. */
    val statusMessage: String
        get() = status.get()

    /** [tids] are the pipeline thread ids; [targetNanos] the per-frame work budget. */
    fun create(tids: IntArray, targetNanos: Long): CpuHintSession {
        val hintManager = manager
        if (hintManager == null) {
            status.set(MSG_NO_MANAGER)
            return NoOpHintSession
        }
        if (tids.isEmpty() || targetNanos <= 0L) {
            status.set(MSG_BAD_ARGS)
            return NoOpHintSession
        }
        val session = try {
            hintManager.createHintSession(tids, targetNanos)
        } catch (e: RuntimeException) {
            status.set("ADPF error: ${e.message ?: e.javaClass.simpleName}")
            return NoOpHintSession
        }
        if (session == null) {
            status.set(MSG_UNSUPPORTED)
            return NoOpHintSession
        }
        status.set(MSG_ACTIVE)
        return AndroidCpuHintSession(session)
    }

    companion object {
        const val MSG_ACTIVE = "ADPF hint session activa"
        const val MSG_IDLE = "ADPF disponible, sin sesión"
        const val MSG_NO_MANAGER = "ADPF no disponible: sin PerformanceHintManager"
        const val MSG_UNSUPPORTED = "ADPF no soportado: createHintSession devolvió null"
        const val MSG_BAD_ARGS = "ADPF: tids vacíos o duración objetivo inválida"
    }
}

/** Wraps a platform session; ignores calls after [close] and non-positive durations. */
private class AndroidCpuHintSession(
    private val session: PerformanceHintManager.Session
) : CpuHintSession {
    private val closed = AtomicBoolean(false)

    override val supported: Boolean = true

    override fun reportActualWorkDuration(nanos: Long) {
        if (nanos > 0L && !closed.get()) session.reportActualWorkDuration(nanos)
    }

    override fun updateTargetWorkDuration(nanos: Long) {
        if (nanos > 0L && !closed.get()) session.updateTargetWorkDuration(nanos)
    }

    override fun setPreferPowerEfficiency(enabled: Boolean) {
        if (closed.get()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            Api35.setPreferPowerEfficiency(session, enabled)
        }
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) session.close()
    }
}

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private object Api35 {
    fun setPreferPowerEfficiency(session: PerformanceHintManager.Session, enabled: Boolean) {
        session.setPreferPowerEfficiency(enabled)
    }
}
