package io.github.kotaooka.lyricz.lyrics

data class LyricLine(val timeMs: Long, val text: String)

sealed interface Lyrics {
    data class Synced(val lines: List<LyricLine>) : Lyrics
    data class Plain(val lines: List<String>) : Lyrics
    data object Instrumental : Lyrics
}

sealed interface LyricsResult {
    data class Found(val lyrics: Lyrics) : LyricsResult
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
