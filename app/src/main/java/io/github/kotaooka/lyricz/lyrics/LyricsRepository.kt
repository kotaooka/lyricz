package io.github.kotaooka.lyricz.lyrics

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

fun interface LyricsSource {
    suspend fun fetch(query: TrackQuery): LyricsResult
}

class LyricsRepository(
    private val source: LyricsSource,
    private val capacity: Int = 50,
) {
    private val mutex = Mutex()
    private val remembered = object : LinkedHashMap<TrackQuery, LyricsResult>(capacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TrackQuery, LyricsResult>) = size > capacity
    }

    suspend fun lyricsFor(query: TrackQuery): LyricsResult = mutex.withLock {
        remembered[query]?.let { return@withLock it }
        val result = source.fetch(query)
        if (result !is LyricsResult.Failed) remembered[query] = result
        result
    }
}
