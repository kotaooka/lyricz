package io.github.kotaooka.lyricz.lyrics

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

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

    private val rechecked = mutableSetOf<TrackQuery>()
    private val provisional = mutableMapOf<TrackQuery, Lyrics>()

    suspend fun lyricsFor(query: TrackQuery, refresh: Boolean = false): LyricsResult = network.withLock {
        if (!refresh) local.withLock { provisional[query] }?.let { return@withLock LyricsResult.Found(it, exact = false) }
        val saved = savedFor(query)
        val romanized = saved?.takeIf { it.lyrics != null && !it.chosen && it.savedAtMs < retryMissingBefore && query !in rechecked && Romanized.suspected(it.lyrics) }
        if (romanized != null) return@withLock replaceRomanized(query, romanized)
        if (saved != null && (saved.lyrics != null || (!refresh && saved.savedAtMs >= retryMissingBefore && clock() - saved.savedAtMs < MISSING_KEPT_MS))) return@withLock resultOf(saved)
        val fetched = source.fetch(query)
        local.withLock { provisional.remove(query) }
        when (fetched) {
            is LyricsResult.Found -> if (!fetched.exact) {
                writes.withLock {
                    val now = savedFor(query)
                    if (!sameLyrics(now, saved)) return@withLock now?.let(::resultOf)
                    local.withLock { provisional[query] = fetched.lyrics }
                    null
                }?.let { return@withLock it }
            } else {
                if (!fetched.checked) rechecked += query
                keepUnlessChanged(query, saved, Saved(fetched.lyrics, if (fetched.checked) clock() else 0, offsetMs = saved?.offsetMs ?: 0))?.let { return@withLock it }
            }
            LyricsResult.NotFound -> keepUnlessChanged(query, saved, Saved(null, clock(), offsetMs = saved?.offsetMs ?: 0))?.let { return@withLock it }
            is LyricsResult.Failed -> Unit
        }
        fetched
    }

    private suspend fun replaceRomanized(query: TrackQuery, saved: Saved): LyricsResult {
        rechecked += query
        val fetched = withTimeoutOrNull(RECHECK_MS) { source.fetch(query) }
        if (fetched == null || fetched is LyricsResult.Failed) return resultOf(saved)
        val found = fetched as? LyricsResult.Found
        if (found?.checked == false) return resultOf(saved)
        val better = found?.takeIf { it.exact && Romanized.canReplace(saved.lyrics ?: return@takeIf false, it.lyrics) }
        val next = if (better != null) Saved(better.lyrics, clock()) else saved.copy(savedAtMs = clock())
        return writes.withLock {
            val now = savedFor(query) ?: saved
            if (now == saved) keepLocked(query, next)
            resultOf(if (now == saved) next else now)
        }
    }

    private fun sameLyrics(now: Saved?, before: Saved?): Boolean =
        now == null || (now.lyrics == before?.lyrics && now.chosen == before?.chosen)

    private suspend fun keepUnlessChanged(query: TrackQuery, before: Saved?, next: Saved): LyricsResult? = writes.withLock {
        val now = savedFor(query)
        if (sameLyrics(now, before)) {
            keepLocked(query, next.copy(offsetMs = now?.offsetMs ?: next.offsetMs))
            null
        } else {
            now?.let(::resultOf)
        }
    }

    suspend fun choose(query: TrackQuery, lyrics: Lyrics) {
        local.withLock { provisional.remove(query) }
        keep(query, Saved(lyrics, clock(), chosen = true))
    }

    suspend fun offsetFor(query: TrackQuery): Long = savedFor(query)?.offsetMs ?: 0

    suspend fun setOffset(query: TrackQuery, offsetMs: Long) = writes.withLock {
        val saved = savedFor(query) ?: return@withLock
        keepLocked(query, saved.copy(offsetMs = offsetMs))
    }

    suspend fun exportAll(): List<Pair<TrackQuery, Saved>> = writes.withLock { store.entries() }

    suspend fun unexportedCount(): Int = writes.withLock { store.unnamedCount() }

    suspend fun importAll(entries: List<Pair<TrackQuery, Saved>>) = writes.withLock {
        local.withLock { entries.forEach { provisional.remove(it.first) } }
        entries.forEach { (query, saved) -> keepLocked(query, saved) }
    }

    suspend fun search(text: String): SearchResult = network.withLock { search.search(text) }

    private suspend fun savedFor(query: TrackQuery): Saved? {
        local.withLock { remembered[query] }?.let { return it }
        val read = store.read(query) ?: return null
        return local.withLock { remembered[query] ?: read.also { remembered[query] = it } }
    }

    private suspend fun keep(query: TrackQuery, saved: Saved) = writes.withLock { keepLocked(query, saved) }

    private suspend fun keepLocked(query: TrackQuery, saved: Saved) {
        local.withLock { remembered[query] = saved }
        store.write(query, saved)
    }

    private fun resultOf(saved: Saved): LyricsResult = saved.lyrics?.let { LyricsResult.Found(it) } ?: LyricsResult.NotFound

    private companion object {
        const val RECHECK_MS = 5_000L
        const val MISSING_KEPT_MS = 3 * 24 * 60 * 60 * 1000L
    }
}
