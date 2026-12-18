package io.github.kotaooka.lyricz.nowplaying

import android.view.KeyEvent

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

data class SessionState(val packageName: String, val isPlaying: Boolean, val hasTitle: Boolean = true)

object PlayerKeys {
    fun toggle(isPlaying: Boolean): Int = if (isPlaying) KeyEvent.KEYCODE_MEDIA_PAUSE else KeyEvent.KEYCODE_MEDIA_PLAY
}

object SessionPicker {
    const val QOBUZ = "com.qobuz.music"

    fun pick(all: List<SessionState>, shown: String? = null): Int? {
        val titled = all.withIndex().filter { it.value.hasTitle }
        return choose(titled.map { it.value }, shown)?.let { titled[it].index }
    }

    private fun choose(sessions: List<SessionState>, shown: String?): Int? {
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
