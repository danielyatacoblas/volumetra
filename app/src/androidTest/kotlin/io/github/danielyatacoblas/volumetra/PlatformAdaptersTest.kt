package io.github.danielyatacoblas.volumetra

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.danielyatacoblas.volumetra.feature.history.data.HistoryStore
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasureMode
import io.github.danielyatacoblas.volumetra.feature.history.data.MeasurementRecord
import io.github.danielyatacoblas.volumetra.frames.DeviceCapabilities
import io.github.danielyatacoblas.volumetra.perf.AndroidThermalMonitor
import io.github.danielyatacoblas.volumetra.perf.HintSessionManager
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith

/** Real Android adapters behind the interfaces the unit tests fake. */
@RunWith(AndroidJUnit4::class)
class PlatformAdaptersTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun thermalMonitorEmitsAReading() = runBlocking {
        val reading = withTimeout(TIMEOUT_MS) { AndroidThermalMonitor(context).readings.first() }
        assertThat(reading.status).isNotNull()
        Unit
    }

    @Test
    fun hintSessionNeverThrows() {
        val session = HintSessionManager(context).create(intArrayOf(android.os.Process.myTid()), TARGET_NANOS)
        session.reportActualWorkDuration(TARGET_NANOS / 2)
        session.close()
    }

    @Test
    fun deviceProbeReturnsSdk() {
        val caps = DeviceCapabilities.probe(context)
        assertThat(caps.sdkInt).isAtLeast(31)
    }

    @Test
    fun historyStorePersistsInFilesDir() = runBlocking {
        val file = File(context.cacheDir, "history-test.tsv").apply { delete() }
        val store = HistoryStore(file)
        store.add(MeasurementRecord("t1", 1L, 40.0, 30.0, 20.0, 4.8, 5000, MeasureMode.DEMO))
        val reloaded = HistoryStore(file).also { it.load() }
        assertThat(reloaded.records.value.single().id).isEqualTo("t1")
        file.delete()
        Unit
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val TARGET_NANOS = 33_000_000L
    }
}
