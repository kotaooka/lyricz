package io.github.kotaooka.lyricz.lyrics

data class LyricLine(val timeMs: Long, val text: String)

sealed interface Lyrics {
    data class Synced(val lines: List<LyricLine>) : Lyrics
    data class Plain(val lines: List<String>) : Lyrics
    data object Instrumental : Lyrics
}

sealed interface LyricsResult {
    data class Found(val lyrics: Lyrics, val exact: Boolean = true, val checked: Boolean = true) : LyricsResult
    data object NotFound : LyricsResult
    data class Failed(val reason: Reason) : LyricsResult {
        enum class Reason { Network, Busy, Server }
    }
}

data class TrackQuery(
    val title: String,
    val artist: String,
    val album: String?,
    val durationMs: Long?,
)

data class Saved(
    val lyrics: Lyrics?,
    val savedAtMs: Long,
    val chosen: Boolean = false,
    val offsetMs: Long = 0,
)

interface LyricsStore {
    suspend fun read(query: TrackQuery): Saved?
    suspend fun write(query: TrackQuery, value: Saved)
    suspend fun entries(): List<Pair<TrackQuery, Saved>> = emptyList()

    suspend fun unnamedCount(): Int = 0
}

object SavedParts {
    data class Parts(val kind: String, val times: List<Long>, val lines: List<String>)

    fun of(lyrics: Lyrics?): Parts = when (lyrics) {
        is Lyrics.Synced -> Parts("synced", lyrics.lines.map { it.timeMs }, lyrics.lines.map { it.text })
        is Lyrics.Plain -> Parts("plain", emptyList(), lyrics.lines)
        Lyrics.Instrumental -> Parts("instrumental", emptyList(), emptyList())
        null -> Parts("missing", emptyList(), emptyList())
    }

    fun lyrics(kind: String, times: List<Long>, lines: List<String>): Lyrics? = when (kind) {
        "synced" -> {
            require(times.size == lines.size)
            Lyrics.Synced(times.zip(lines) { t, l -> LyricLine(t, l) }.sortedBy { it.timeMs })
        }
        "plain" -> Lyrics.Plain(lines)
        "instrumental" -> Lyrics.Instrumental
        "missing" -> null
        else -> throw IllegalArgumentException("unknown kind: $kind")
    }
}

object NoStore : LyricsStore {
    override suspend fun read(query: TrackQuery): Saved? = null
    override suspend fun write(query: TrackQuery, value: Saved) = Unit
}

data class Candidate(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String?,
    val durationMs: Long?,
    val lyrics: Lyrics,
)

sealed interface SearchResult {
    data class Found(val candidates: List<Candidate>) : SearchResult
    data class Failed(val reason: LyricsResult.Failed.Reason) : SearchResult
}

fun interface LyricsSearch {
    suspend fun search(text: String): SearchResult
}
