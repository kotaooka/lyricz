package io.github.kotaooka.lyricz.nowplaying

import android.graphics.Bitmap
import io.github.kotaooka.lyricz.lyrics.TrackQuery

data class NowPlaying(
    val packageName: String,
    val title: String,
    val artist: String,
    val album: String?,
    val durationMs: Long?,
    val positionMs: Long,
    val positionUpdatedAtMs: Long,
    val speed: Float,
    val isPlaying: Boolean,
    val artwork: Bitmap? = null,
    val canSeek: Boolean = true,
) {
    val query: TrackQuery get() = TrackQuery(title, artist, album, durationMs)

    fun positionAt(nowMs: Long): Long {
        val moved = if (isPlaying) ((nowMs - positionUpdatedAtMs) * speed).toLong() else 0L
        val position = (positionMs + moved).coerceAtLeast(0)
        return durationMs?.takeIf { it > 0 }?.let { position.coerceAtMost(it) } ?: position
    }
}

data class SessionState(val packageName: String, val isPlaying: Boolean)

object SessionPicker {
    const val QOBUZ = "com.qobuz.music"

    fun pick(sessions: List<SessionState>, shown: String? = null): Int? {
        sessions.indexOfFirst { it.packageName == QOBUZ && it.isPlaying }.takeIf { it >= 0 }?.let { return it }
        sessions.indexOfFirst { it.isPlaying }.takeIf { it >= 0 }?.let { return it }
        sessions.indexOfFirst { it.packageName == shown }.takeIf { it >= 0 }?.let { return it }
        return sessions.indexOfFirst { it.packageName == QOBUZ }.takeIf { it >= 0 }
    }
}

sealed interface PlayerCommand {
    data object TogglePlay : PlayerCommand
    data object Next : PlayerCommand
    data object Previous : PlayerCommand
    data class SeekTo(val positionMs: Long) : PlayerCommand
}
