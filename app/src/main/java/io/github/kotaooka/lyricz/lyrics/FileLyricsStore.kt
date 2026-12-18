package io.github.kotaooka.lyricz.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

class FileLyricsStore(
    private val dir: File,
    private val maxEntries: Int = 500,
    private val clock: () -> Long = System::currentTimeMillis,
) : LyricsStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private val protectedNames = mutableMapOf<String, Boolean>()

    override suspend fun read(query: TrackQuery): Saved? = lock.withLock {
        withContext(Dispatchers.IO) {
            val file = fileFor(query)
            if (!file.exists()) return@withContext null
            val record = runCatching { json.decodeFromString<Record>(file.readText()) }.getOrNull()
            val saved = record?.let { runCatching { it.toSaved() }.getOrNull() } ?: return@withContext null
            if (record.query == null) {
                writeFile(query, file, record.copy(query = StoredQuery.of(query)))
            } else {
                file.setLastModified(clock())
            }
            saved
        }
    }

    override suspend fun write(query: TrackQuery, value: Saved) = lock.withLock {
        withContext(Dispatchers.IO) {
            val file = fileFor(query)
            writeFile(query, file, Record.of(value, query))
            protectedNames[file.name] = value.chosen || value.offsetMs != 0L
            prune()
        }
    }

    override suspend fun entries(): List<Pair<TrackQuery, Saved>> = lock.withLock {
        withContext(Dispatchers.IO) {
            val files = dir.listFiles { f -> f.name.endsWith(".json") } ?: return@withContext emptyList()
            files.sortedBy { it.lastModified() }.mapNotNull { file ->
                runCatching {
                    val record = json.decodeFromString<Record>(file.readText())
                    record.query?.let { it.toQuery() to record.toSaved() }
                }.getOrNull()
            }
        }
    }

    override suspend fun unnamedCount(): Int = lock.withLock {
        withContext(Dispatchers.IO) {
            val files = dir.listFiles { f -> f.name.endsWith(".json") } ?: return@withContext 0
            files.count { file ->
                runCatching { json.decodeFromString<Record>(file.readText()).query == null }.getOrDefault(false)
            }
        }
    }

    private fun writeFile(query: TrackQuery, file: File, record: Record) {
        dir.mkdirs()
        val temp = File(dir, file.name + ".tmp")
        temp.writeText(json.encodeToString(Record.serializer(), record))
        if (!temp.renameTo(file)) {
            file.delete()
            temp.renameTo(file)
        }
        file.setLastModified(clock())
    }

    private fun prune() {
        dir.listFiles { f -> f.name.endsWith(".tmp") }?.forEach { it.delete() }
        val files = dir.listFiles { f -> f.name.endsWith(".json") } ?: return
        if (files.size <= maxEntries) return
        var kept = 0
        var removed = 0
        for (file in files.map { it to it.lastModified() }.sortedBy { it.second }.map { it.first }) {
            if (files.size - removed <= maxEntries + kept) break
            val keep = protectedNames.getOrPut(file.name) {
                runCatching { json.decodeFromString<Record>(file.readText()) }.getOrNull()?.let { it.chosen || it.offsetMs != 0L } ?: false
            }
            if (keep) {
                kept++
            } else if (file.delete()) {
                protectedNames.remove(file.name)
                removed++
            }
        }
    }

    private fun fileFor(query: TrackQuery): File {
        val seconds = query.durationMs?.let { Math.round(it / 1000.0) }
        val key = listOf(query.title, query.artist, query.album.orEmpty(), seconds?.toString().orEmpty()).joinToString("\u0000")
        val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(dir, "$hash.json")
    }

    @Serializable
    private data class StoredQuery(val title: String, val artist: String, val album: String? = null, val durationMs: Long? = null) {
        fun toQuery() = TrackQuery(title, artist, album, durationMs)

        companion object {
            fun of(query: TrackQuery) = StoredQuery(query.title, query.artist, query.album, query.durationMs)
        }
    }

    @Serializable
    private data class Record(
        val version: Int = 1,
        val kind: String,
        val times: List<Long> = emptyList(),
        val lines: List<String> = emptyList(),
        val savedAtMs: Long,
        val chosen: Boolean = false,
        val offsetMs: Long = 0,
        val query: StoredQuery? = null,
    ) {
        fun toSaved(): Saved = Saved(SavedParts.lyrics(kind, times, lines), savedAtMs, chosen, offsetMs)

        companion object {
            fun of(saved: Saved, query: TrackQuery): Record {
                val parts = SavedParts.of(saved.lyrics)
                return Record(
                    kind = parts.kind,
                    times = parts.times,
                    lines = parts.lines,
                    savedAtMs = saved.savedAtMs,
                    chosen = saved.chosen,
                    offsetMs = saved.offsetMs,
                    query = StoredQuery.of(query),
                )
            }
        }
    }
}
