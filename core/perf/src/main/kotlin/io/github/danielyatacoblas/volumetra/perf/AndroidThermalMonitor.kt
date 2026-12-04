package io.github.danielyatacoblas.volumetra.perf

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

/**
 * Thermal status listener + getThermalHeadroom(10) polled every [pollIntervalMs].
 * Thresholds come from the platform on API 35+, else null (callers fall back to ASSUMED_DEFAULT).
 * The listener is removed when collection stops.
 */
class AndroidThermalMonitor(
    context: Context,
    private val pollIntervalMs: Long = 1000
) : ThermalMonitor {
    private val powerManager: PowerManager? = context.getSystemService(PowerManager::class.java)

    override val readings: Flow<ThermalReading> = callbackFlow {
        val pm = powerManager
        if (pm == null) {
            trySend(ThermalReading(ThermalStatus.NONE, timestampNanos = SystemNanoClock.nanos()))
            awaitClose()
            return@callbackFlow
        }
        val thresholds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            platformThresholds(pm)
        } else {
            null
        }
        val status = AtomicInteger(pm.currentThermalStatus)
        val headroom = AtomicReference<Float?>(readHeadroom(pm))
        val publish: () -> Unit = {
            trySend(
                ThermalReading(
                    status = ThermalStatus.fromPlatform(status.get()),
                    headroom10s = headroom.get(),
                    thresholds = thresholds,
                    timestampNanos = SystemNanoClock.nanos()
                )
            )
        }
        publish()

        val listener = PowerManager.OnThermalStatusChangedListener { code ->
            status.set(code)
            publish()
        }
        val directExecutor = Executor { command -> command.run() }
        pm.addThermalStatusListener(directExecutor, listener)

        val poller = launch {
            while (true) {
                delay(pollIntervalMs)
                headroom.set(readHeadroom(pm))
                publish()
            }
        }

        awaitClose {
            poller.cancel()
            pm.removeThermalStatusListener(listener)
        }
    }.conflate()

    private fun readHeadroom(pm: PowerManager): Float? =
        pm.getThermalHeadroom(HEADROOM_FORECAST_SECONDS).takeUnless { it.isNaN() }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun platformThresholds(pm: PowerManager): ThermalThresholds? {
        val mapped = pm.thermalHeadroomThresholds.entries
            .filter { (code, value) -> code in PLATFORM_STATUS_CODES && !value.isNaN() }
            .associate { (code, value) -> ThermalStatus.fromPlatform(code) to value }
        return if (mapped.isEmpty()) null else ThermalThresholds(mapped)
    }

    private companion object {
        const val HEADROOM_FORECAST_SECONDS = 10
        val PLATFORM_STATUS_CODES = 0..6
    }
}
