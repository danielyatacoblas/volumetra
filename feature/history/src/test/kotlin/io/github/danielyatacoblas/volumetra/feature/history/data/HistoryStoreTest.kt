package io.github.danielyatacoblas.volumetra.feature.history.data

import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HistoryStoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val file: File
        get() = File(tmp.root, "history.tsv")

    private fun newStore(): HistoryStore = HistoryStore(file, Dispatchers.Unconfined)

    private fun record(id: String, timestampMs: Long, note: String? = null) = MeasurementRecord(
        id = id,
        timestampMs = timestampMs,
        lengthCm = 10.0,
        widthCm = 20.0,
        heightCm = 30.0,
        volumetricKg = 1.2,
        divisor = 5000,
        mode = MeasureMode.DEMO,
        note = note
    )

    private fun HistoryStore.ids(): List<String> = records.value.map { it.id }

    @Test
    fun loadWithoutFileIsEmpty() = runTest {
        val store = newStore()
        store.load()
        assertThat(store.records.value).isEmpty()
        assertThat(file.exists()).isFalse()
    }

    @Test
    fun addKeepsNewestFirstAndPersists() = runTest {
        val store = newStore()
        store.load()
        store.add(record("a", 1_000))
        store.add(record("b", 3_000))
        store.add(record("c", 2_000))
        assertThat(store.ids()).containsExactly("b", "c", "a").inOrder()

        val reloaded = newStore()
        reloaded.load()
        assertThat(reloaded.ids()).containsExactly("b", "c", "a").inOrder()
        assertThat(reloaded.records.value).isEqualTo(store.records.value)
    }

    @Test
    fun equalTimestampsShowLastAddedFirst() = runTest {
        val store = newStore()
        store.add(record("first", 5_000))
        store.add(record("second", 5_000))
        assertThat(store.ids()).containsExactly("second", "first").inOrder()
    }

    @Test
    fun deleteRemovesRecordAtomically() = runTest {
        val store = newStore()
        store.add(record("a", 1_000))
        store.add(record("b", 2_000))
        store.add(record("c", 3_000))
        store.delete("b")
        assertThat(store.ids()).containsExactly("c", "a").inOrder()
        assertThat(tmp.root.list()!!.toList()).containsExactly("history.tsv")

        val reloaded = newStore()
        reloaded.load()
        assertThat(reloaded.ids()).containsExactly("c", "a").inOrder()
    }

    @Test
    fun deleteUnknownIdIsNoOp() = runTest {
        val store = newStore()
        store.add(record("a", 1_000))
        val before = file.readText()
        store.delete("zzz")
        assertThat(store.ids()).containsExactly("a")
        assertThat(file.readText()).isEqualTo(before)
    }

    @Test
    fun clearRemovesEverything() = runTest {
        val store = newStore()
        store.add(record("a", 1_000))
        store.add(record("b", 2_000))
        store.clear()
        assertThat(store.records.value).isEmpty()
        assertThat(file.exists()).isFalse()

        val reloaded = newStore()
        reloaded.load()
        assertThat(reloaded.records.value).isEmpty()
    }

    @Test
    fun loadSkipsCorruptLinesAndKeepsWorking() = runTest {
        file.writeText(
            "garbage\n" +
                RecordCodec.encode(record("a", 1_000)) + "\n" +
                "v1\tbroken\n" +
                "\n" +
                RecordCodec.encode(record("b", 2_000)) + "\n"
        )
        val store = newStore()
        store.load()
        assertThat(store.ids()).containsExactly("b", "a").inOrder()

        store.add(record("c", 3_000))
        val reloaded = newStore()
        reloaded.load()
        assertThat(reloaded.ids()).containsExactly("c", "b", "a").inOrder()
    }

    @Test
    fun addBeforeLoadKeepsExistingRecords() = runTest {
        newStore().add(record("a", 1_000))
        val second = newStore()
        second.add(record("b", 2_000))
        assertThat(second.ids()).containsExactly("b", "a").inOrder()
    }

    @Test
    fun appendRepairsMissingTrailingNewline() = runTest {
        file.writeText(RecordCodec.encode(record("a", 1_000)))
        newStore().add(record("b", 2_000))
        val reloaded = newStore()
        reloaded.load()
        assertThat(reloaded.ids()).containsExactly("b", "a").inOrder()
    }

    @Test
    fun addingExistingIdReplacesIt() = runTest {
        val store = newStore()
        store.add(record("a", 1_000, note = "old"))
        store.add(record("a", 1_000, note = "new"))
        assertThat(store.records.value.map { it.note }).containsExactly("new")

        val reloaded = newStore()
        reloaded.load()
        assertThat(reloaded.records.value.map { it.note }).containsExactly("new")
    }

    @Test
    fun specialCharactersSurviveTheFile() = runTest {
        val note = "Frágil\n\"arriba\"\t📦 \\ok"
        newStore().add(record("a", 1_000, note = note))
        val reloaded = newStore()
        reloaded.load()
        assertThat(reloaded.records.value.single().note).isEqualTo(note)
    }

    @Test
    fun createsParentDirectories() = runTest {
        val nested = File(tmp.root, "deep/dir/history.tsv")
        val store = HistoryStore(nested, Dispatchers.Unconfined)
        store.add(record("a", 1_000))
        assertThat(nested.exists()).isTrue()
    }
}
