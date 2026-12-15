package io.github.kotaooka.lyricz.lyrics

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

fun interface LyricsSource {
    suspend fun fetch(query: TrackQuery): LyricsResult
}

class LyricsRepository(
    private val source: LyricsSource,
    private val store: LyricsStore = NoStore,
    private val search: LyricsSearch = LyricsSearch { SearchResult.Found(emptyList()) },
    private val clock: () -> Long = System::currentTimeMillis,
    private val capacity: Int = 50,
    private val retryMissingBefore: Long = 0,
) {
    private val network = Mutex()
    private val local = Mutex()
    private val writes = Mutex()
    private val remembered = object : LinkedHashMap<TrackQuery, Saved>(capacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TrackQuery, Saved>) = size > capacity
    }

    private val provisional = mutableMapOf<TrackQuery, Lyrics>()

    suspend fun lyricsFor(query: TrackQuery, refresh: Boolean = false): LyricsResult = network.withLock {
        if (!refresh) local.withLock { provisional[query] }?.let { return@withLock LyricsResult.Found(it, exact = false) }
        val saved = savedFor(query)
        val romanized = saved?.takeIf { it.lyrics != null && !it.chosen && it.savedAtMs < retryMissingBefore && Romanized.suspected(it.lyrics) }
        if (romanized != null) return@withLock replaceRomanized(query, romanized)
        if (saved != null && (saved.lyrics != null || (!refresh && saved.savedAtMs >= retryMissingBefore && clock() - saved.savedAtMs < MISSING_KEPT_MS))) return@withLock resultOf(saved)
        val fetched = source.fetch(query)
        local.withLock { provisional.remove(query) }
        when (fetched) {
            is LyricsResult.Found -> if (!fetched.exact) local.withLock { provisional[query] = fetched.lyrics } else keep(query, Saved(fetched.lyrics, clock(), offsetMs = saved?.offsetMs ?: 0))
            LyricsResult.NotFound -> keep(query, Saved(null, clock(), offsetMs = saved?.offsetMs ?: 0))
            is LyricsResult.Failed -> Unit
        }
        fetched
    }

    private suspend fun replaceRomanized(query: TrackQuery, saved: Saved): LyricsResult {
        val fetched = source.fetch(query)
        if (fetched is LyricsResult.Failed) return resultOf(saved)
        val better = (fetched as? LyricsResult.Found)?.takeIf { it.exact && it.lyrics != saved.lyrics }
        val next = if (better != null) Saved(better.lyrics, clock()) else saved.copy(savedAtMs = clock())
        keep(query, next)
        return resultOf(next)
    }

    suspend fun choose(query: TrackQuery, lyrics: Lyrics) = keep(query, Saved(lyrics, clock(), chosen = true))

    suspend fun offsetFor(query: TrackQuery): Long = savedFor(query)?.offsetMs ?: 0

    suspend fun setOffset(query: TrackQuery, offsetMs: Long) = writes.withLock {
        val saved = savedFor(query) ?: return@withLock
        keepLocked(query, saved.copy(offsetMs = offsetMs))
    }

    suspend fun exportAll(): List<Pair<TrackQuery, Saved>> = writes.withLock { store.entries() }

    suspend fun unexportedCount(): Int = writes.withLock { store.unnamedCount() }

    suspend fun importAll(entries: List<Pair<TrackQuery, Saved>>) = writes.withLock {
        entries.forEach { (query, saved) -> keepLocked(query, saved) }
    }

    suspend fun search(text: String): SearchResult = network.withLock { search.search(text) }

    private suspend fun savedFor(query: TrackQuery): Saved? {
        local.withLock { remembered[query] }?.let { return it }
        val read = store.read(query) ?: return null
        local.withLock { remembered[query] = read }
        return read
    }

    private suspend fun keep(query: TrackQuery, saved: Saved) = writes.withLock { keepLocked(query, saved) }

    private suspend fun keepLocked(query: TrackQuery, saved: Saved) {
        local.withLock { remembered[query] = saved }
        store.write(query, saved)
    }

    private fun resultOf(saved: Saved): LyricsResult = saved.lyrics?.let { LyricsResult.Found(it) } ?: LyricsResult.NotFound

    private companion object {
        const val MISSING_KEPT_MS = 3 * 24 * 60 * 60 * 1000L
    }
}
