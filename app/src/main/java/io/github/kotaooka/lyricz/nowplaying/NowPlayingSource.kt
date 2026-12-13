package io.github.kotaooka.lyricz.nowplaying

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface FeedState {
    data object NoAccess : FeedState
    data object Idle : FeedState
    data class Playing(val track: NowPlaying) : FeedState
}

interface NowPlayingFeed {
    val state: StateFlow<FeedState>
    fun refresh()
}

class NowPlayingSource(private val context: Context) : NowPlayingFeed {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val component = ComponentName(context, MediaListener::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow<FeedState>(FeedState.Idle)
    override val state: StateFlow<FeedState> = _state.asStateFlow()

    private var controllers: List<MediaController> = emptyList()
    private var listening = false

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onSessionDestroyed() = refresh()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        watch(list.orEmpty())
    }

    fun hasAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    override fun refresh() {
        if (!hasAccess()) {
            stopListening()
            _state.value = FeedState.NoAccess
            return
        }
        try {
            if (!listening) {
                manager.addOnActiveSessionsChangedListener(sessionsListener, component, handler)
                listening = true
            }
            watch(manager.getActiveSessions(component))
        } catch (e: SecurityException) {
            stopListening()
            _state.value = FeedState.NoAccess
        }
    }

    private fun stopListening() {
        if (listening) {
            runCatching { manager.removeOnActiveSessionsChangedListener(sessionsListener) }
            listening = false
        }
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = emptyList()
    }

    private fun watch(list: List<MediaController>) {
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = list
        controllers.forEach { it.registerCallback(callback, handler) }
        publish()
    }

    private fun publish() {
        val usable = controllers.filter { it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) != null }
        val index = SessionPicker.pick(usable.map { SessionState(it.packageName, it.playbackState?.state == PlaybackState.STATE_PLAYING) })
        _state.value = index?.let { toNowPlaying(usable[it]) }?.let { FeedState.Playing(it) } ?: FeedState.Idle
    }

    private fun toNowPlaying(controller: MediaController): NowPlaying? {
        val meta = controller.metadata ?: return null
        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        if (title.isEmpty()) return null
        val artist = listOf(MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            .firstNotNullOfOrNull { meta.getString(it)?.trim()?.takeIf(String::isNotEmpty) }.orEmpty()
        val playback = controller.playbackState
        val duration = meta.getLong(MediaMetadata.METADATA_KEY_DURATION).takeIf { it > 0 }
        return NowPlaying(
            packageName = controller.packageName,
            title = title,
            artist = artist,
            album = meta.getString(MediaMetadata.METADATA_KEY_ALBUM)?.trim()?.takeIf(String::isNotEmpty),
            durationMs = duration,
            positionMs = playback?.position ?: 0,
            positionUpdatedAtMs = playback?.lastPositionUpdateTime?.takeIf { it > 0 } ?: SystemClock.elapsedRealtime(),
            speed = playback?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            isPlaying = playback?.state == PlaybackState.STATE_PLAYING,
            artwork = artworkOf(meta),
        )
    }

    private fun artworkOf(meta: MediaMetadata): Bitmap? =
        meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
}
