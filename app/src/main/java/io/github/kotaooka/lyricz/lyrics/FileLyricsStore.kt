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

    override suspend fun read(query: TrackQuery): Saved? = lock.withLock {
        withContext(Dispatchers.IO) {
            val file = fileFor(query)
            if (!file.exists()) return@withContext null
            val saved = runCatching { json.decodeFromString<Record>(file.readText()).toSaved() }.getOrNull()
            if (saved != null) file.setLastModified(clock())
            saved
        }
    }

    override suspend fun write(query: TrackQuery, value: Saved) = lock.withLock {
        withContext(Dispatchers.IO) {
            dir.mkdirs()
            val file = fileFor(query)
            val temp = File(dir, file.name + ".tmp")
            temp.writeText(json.encodeToString(Record.serializer(), Record.of(value)))
            if (!temp.renameTo(file)) {
                file.delete()
                temp.renameTo(file)
            }
            file.setLastModified(clock())
            prune()
        }
    }

    private fun prune() {
        dir.listFiles { f -> f.name.endsWith(".tmp") }?.forEach { it.delete() }
        val files = dir.listFiles { f -> f.name.endsWith(".json") } ?: return
        if (files.size <= maxEntries) return
        files.sortedBy { it.lastModified() }.take(files.size - maxEntries).forEach { it.delete() }
    }

    private fun fileFor(query: TrackQuery): File {
        val seconds = query.durationMs?.let { Math.round(it / 1000.0) }
        val key = listOf(query.title, query.artist, query.album.orEmpty(), seconds?.toString().orEmpty()).joinToString("\u0000")
        val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(dir, "$hash.json")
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
    ) {
        fun toSaved(): Saved {
            val lyrics = when (kind) {
                "synced" -> Lyrics.Synced(times.zip(lines) { t, l -> LyricLine(t, l) })
                "plain" -> Lyrics.Plain(lines)
                "instrumental" -> Lyrics.Instrumental
                "missing" -> null
                else -> error("unknown kind")
            }
            return Saved(lyrics, savedAtMs, chosen, offsetMs)
        }

        companion object {
            fun of(saved: Saved): Record {
                val base = Record(kind = "missing", savedAtMs = saved.savedAtMs, chosen = saved.chosen, offsetMs = saved.offsetMs)
                return when (val lyrics = saved.lyrics) {
                    is Lyrics.Synced -> base.copy(kind = "synced", times = lyrics.lines.map { it.timeMs }, lines = lyrics.lines.map { it.text })
                    is Lyrics.Plain -> base.copy(kind = "plain", lines = lyrics.lines)
                    Lyrics.Instrumental -> base.copy(kind = "instrumental")
                    null -> base
                }
            }
        }
    }
}
