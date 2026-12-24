package com.whatyoutalkingboutwillis.labellens.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

@Serializable
data class ScanHistoryEntry(
    val barcode: String,
    val timestamp: Long,
    val source: String,
    val product: OffProduct,
    val aiText: String? = null,
)

/**
 * Local scan history, newest first, capped at [MAX] entries, deduped by barcode
 * (re-scanning a product moves it to the top instead of duplicating it).
 * A single JSON file is plenty for hundreds of scans and keeps v1 free of
 * annotation processors. AI text is cached so history works offline.
 */
class ScanHistoryStore(context: android.content.Context) {

    private val file = File(context.filesDir, "scan_history.json")
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private var cache: MutableList<ScanHistoryEntry>? = null

    suspend fun all(): List<ScanHistoryEntry> = mutex.withLock { load().toList() }

    suspend fun record(entry: ScanHistoryEntry) = mutex.withLock {
        val list = load()
        list.removeAll { it.barcode == entry.barcode }
        list.add(0, entry)
        while (list.size > MAX) list.removeAt(list.lastIndex)
        save(list)
    }

    private fun load(): MutableList<ScanHistoryEntry> {
        cache?.let { return it }
        val list = runCatching {
            if (file.exists()) {
                json.decodeFromString(ListSerializer(ScanHistoryEntry.serializer()), file.readText())
                    .toMutableList()
            } else mutableListOf()
        }.getOrDefault(mutableListOf())
        cache = list
        return list
    }

    private fun save(list: List<ScanHistoryEntry>) {
        cache = list.toMutableList()
        runCatching { file.writeText(json.encodeToString(ListSerializer(ScanHistoryEntry.serializer()), list)) }
    }

    suspend fun clear() = mutex.withLock {
        cache = mutableListOf()
        runCatching { file.delete() }
    }

    suspend fun remove(barcode: String) = mutex.withLock {
        val list = load()
        list.removeAll { it.barcode == barcode }
        save(list)
    }

    private companion object {
        const val MAX = 200
    }
}
