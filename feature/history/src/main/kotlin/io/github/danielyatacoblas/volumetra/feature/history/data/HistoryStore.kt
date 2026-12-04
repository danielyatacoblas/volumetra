package io.github.danielyatacoblas.volumetra.feature.history.data

import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Measurement history in a line-per-record file ([RecordCodec]). Adds append; delete rewrites
 * atomically (temp file + rename). Corrupt lines are skipped on load and dropped on the next rewrite.
 * All operations are serialized by a [Mutex]; file I/O runs on [io].
 */
class HistoryStore(
    private val file: File,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    private val mutex = Mutex()
    private val _records = MutableStateFlow<List<MeasurementRecord>>(emptyList())

    /** Records, newest first (ties: last added first). */
    val records: StateFlow<List<MeasurementRecord>> = _records.asStateFlow()

    /** File order (oldest added first); valid once [loaded]. */
    private var stored: List<MeasurementRecord> = emptyList()
    private var loaded = false

    private val tempFile: File
        get() = File(file.absoluteFile.parentFile, file.name + ".tmp")

    /** (Re)reads the file. */
    suspend fun load() {
        mutex.withLock {
            stored = withContext(io) { readFile() }
            loaded = true
            publish()
        }
    }

    /** Appends [record]; a record with an existing id replaces it. Loads first if needed. */
    suspend fun add(record: MeasurementRecord) {
        mutex.withLock {
            ensureLoaded()
            if (stored.any { it.id == record.id }) {
                val next = stored.filterNot { it.id == record.id } + record
                withContext(io) { rewrite(next) }
                stored = next
            } else {
                withContext(io) { append(record) }
                stored = stored + record
            }
            publish()
        }
    }

    /** Removes the record with [id]; no-op if absent. */
    suspend fun delete(id: String) {
        mutex.withLock {
            ensureLoaded()
            val next = stored.filterNot { it.id == id }
            if (next.size != stored.size) {
                withContext(io) { rewrite(next) }
                stored = next
                publish()
            }
        }
    }

    /** Deletes every record and the backing file. */
    suspend fun clear() {
        mutex.withLock {
            withContext(io) {
                Files.deleteIfExists(file.toPath())
                Files.deleteIfExists(tempFile.toPath())
            }
            stored = emptyList()
            loaded = true
            publish()
        }
    }

    private suspend fun ensureLoaded() {
        if (!loaded) {
            stored = withContext(io) { readFile() }
            loaded = true
        }
    }

    private fun publish() {
        _records.value = stored.asReversed().sortedByDescending { it.timestampMs }
    }

    private fun readFile(): List<MeasurementRecord> {
        if (!file.exists()) return emptyList()
        return file.readLines(Charsets.UTF_8)
            .filter { it.isNotBlank() }
            .mapNotNull { RecordCodec.decode(it) }
    }

    private fun append(record: MeasurementRecord) {
        file.absoluteFile.parentFile?.mkdirs()
        // Guard against a previous truncated write that left no trailing newline.
        val prefix = if (endsWithoutNewline()) "\n" else ""
        val bytes = (prefix + RecordCodec.encode(record) + "\n").toByteArray(Charsets.UTF_8)
        FileOutputStream(file, true).use { out ->
            out.write(bytes)
            out.fd.sync()
        }
    }

    private fun endsWithoutNewline(): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        return RandomAccessFile(file, "r").use { raf ->
            raf.seek(raf.length() - 1)
            raf.read() != '\n'.code
        }
    }

    private fun rewrite(records: List<MeasurementRecord>) {
        file.absoluteFile.parentFile?.mkdirs()
        val tmp = tempFile
        val bytes = records.joinToString("") { RecordCodec.encode(it) + "\n" }.toByteArray(Charsets.UTF_8)
        FileOutputStream(tmp, false).use { out ->
            out.write(bytes)
            out.fd.sync()
        }
        try {
            Files.move(
                tmp.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
