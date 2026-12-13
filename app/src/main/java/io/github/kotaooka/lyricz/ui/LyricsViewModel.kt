package io.github.kotaooka.lyricz.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.kotaooka.lyricz.lyrics.LyricLine
import io.github.kotaooka.lyricz.lyrics.Lyrics
import io.github.kotaooka.lyricz.lyrics.LyricsRepository
import io.github.kotaooka.lyricz.lyrics.LyricsResult
import io.github.kotaooka.lyricz.lyrics.TrackQuery
import io.github.kotaooka.lyricz.nowplaying.FeedState
import io.github.kotaooka.lyricz.nowplaying.NowPlaying
import io.github.kotaooka.lyricz.nowplaying.NowPlayingFeed
import io.github.kotaooka.lyricz.nowplaying.PlayerCommand
import io.github.kotaooka.lyricz.translate.LineTranslator
import io.github.kotaooka.lyricz.translate.TranslationOutcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Screen { NeedsAccess, Idle, Track }

sealed interface Content {
    data object None : Content
    data object Loading : Content
    data class Synced(val lines: List<LyricLine>) : Content
    data class Plain(val lines: List<String>) : Content
    data object Instrumental : Content
    data object NotFound : Content
    data class Failed(val reason: LyricsResult.Failed.Reason) : Content
}

sealed interface Translation {
    data object Off : Translation
    data object Working : Translation
    data object Downloading : Translation
    data class Shown(val lines: List<String>) : Translation
    data object AlreadyInTarget : Translation
    data object Unsupported : Translation
    data object Failed : Translation
}

data class LyricsUiState(
    val screen: Screen = Screen.Idle,
    val track: NowPlaying? = null,
    val content: Content = Content.None,
    val translation: Translation = Translation.Off,
    val syncEnabled: Boolean = true,
)

class LyricsViewModel(
    private val feed: NowPlayingFeed,
    private val repository: LyricsRepository,
    private val translator: LineTranslator,
    translateByDefault: Flow<Boolean>,
    private val translationTarget: () -> String = { "ja" },
) : ViewModel() {
    private val _state = MutableStateFlow(LyricsUiState())
    val state: StateFlow<LyricsUiState> = _state.asStateFlow()

    private var translationWanted = false
    private var translatedTarget: String? = null
    private var loadedQuery: TrackQuery? = null
    private var loadJob: Job? = null
    private var translateJob: Job? = null

    init {
        viewModelScope.launch { feed.state.collect(::onFeed) }
        viewModelScope.launch {
            translateByDefault.distinctUntilChanged().collect { wanted ->
                if (wanted != translationWanted) toggleTranslation()
            }
        }
    }

    fun refreshAccess() = feed.refresh()

    fun retry() {
        loadedQuery?.let(::load)
    }

    fun control(command: PlayerCommand) = feed.send(command)

    fun seekTo(fraction: Float) {
        val duration = _state.value.track?.durationMs?.takeIf { it > 0 } ?: return
        feed.send(PlayerCommand.SeekTo((duration * fraction.coerceIn(0f, 1f)).toLong()))
    }

    fun checkTranslationTarget() {
        if (translationWanted && translatedTarget != null && translatedTarget != translationTarget()) translateCurrent()
    }

    fun toggleSync() = _state.update { it.copy(syncEnabled = !it.syncEnabled) }

    fun toggleTranslation() {
        translationWanted = !translationWanted
        if (translationWanted) {
            translateCurrent()
        } else {
            translateJob?.cancel()
            _state.update { it.copy(translation = Translation.Off) }
        }
    }

    private fun onFeed(feedState: FeedState) {
        when (feedState) {
            FeedState.NoAccess -> _state.update { it.copy(screen = Screen.NeedsAccess) }
            FeedState.Idle -> _state.update { it.copy(screen = Screen.Idle, track = null) }
            is FeedState.Playing -> {
                _state.update { it.copy(screen = Screen.Track, track = feedState.track) }
                val query = feedState.track.query
                if (query != loadedQuery) load(query)
            }
        }
    }

    private fun load(query: TrackQuery) {
        loadedQuery = query
        loadJob?.cancel()
        translateJob?.cancel()
        _state.update { it.copy(content = Content.Loading, translation = Translation.Off) }
        loadJob = viewModelScope.launch {
            val content = when (val result = repository.lyricsFor(query)) {
                is LyricsResult.Found -> when (val lyrics = result.lyrics) {
                    is Lyrics.Synced -> Content.Synced(lyrics.lines)
                    is Lyrics.Plain -> Content.Plain(lyrics.lines)
                    Lyrics.Instrumental -> Content.Instrumental
                }
                LyricsResult.NotFound -> Content.NotFound
                is LyricsResult.Failed -> Content.Failed(result.reason)
            }
            _state.update { it.copy(content = content) }
            if (translationWanted) translateCurrent()
        }
    }

    private fun translateCurrent() {
        val lines = when (val content = _state.value.content) {
            is Content.Synced -> content.lines.map { it.text }
            is Content.Plain -> content.lines
            else -> return
        }
        translateJob?.cancel()
        _state.update { it.copy(translation = Translation.Working) }
        val target = translationTarget()
        translatedTarget = target
        translateJob = viewModelScope.launch {
            val outcome = translator.translate(lines, target) {
                _state.update { it.copy(translation = Translation.Downloading) }
            }
            val translation = when (outcome) {
                is TranslationOutcome.Done -> Translation.Shown(outcome.lines)
                TranslationOutcome.AlreadyInTarget -> Translation.AlreadyInTarget
                TranslationOutcome.Unsupported -> Translation.Unsupported
                TranslationOutcome.Failed -> Translation.Failed
            }
            _state.update { it.copy(translation = translation) }
        }
    }
}
