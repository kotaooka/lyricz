package io.github.kotaooka.lyricz.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.kotaooka.lyricz.lyrics.LyricLine
import io.github.kotaooka.lyricz.lyrics.Candidate
import io.github.kotaooka.lyricz.lyrics.QueryCleaner
import io.github.kotaooka.lyricz.lyrics.SearchResult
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
import kotlinx.coroutines.delay
import android.os.SystemClock
import kotlin.math.abs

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

data class SearchUi(val text: String = "", val status: Status = Status.Idle) {
    sealed interface Status {
        data object Idle : Status
        data object Searching : Status
        data class Results(val candidates: List<Candidate>) : Status
        data object Failed : Status
    }
}

enum class Notice { SeekUnsupported, OtherLength }

interface SeekMemory {
    val blocked: Flow<Set<String>>
    suspend fun block(packageName: String)

    object None : SeekMemory {
        override val blocked: Flow<Set<String>> = kotlinx.coroutines.flow.flowOf(emptySet())
        override suspend fun block(packageName: String) = Unit
    }
}

data class LyricsUiState(
    val screen: Screen = Screen.Idle,
    val track: NowPlaying? = null,
    val content: Content = Content.None,
    val translation: Translation = Translation.Off,
    val syncEnabled: Boolean = true,
    val offsetMs: Long = 0,
    val search: SearchUi? = null,
    val seekUnsupported: Boolean = false,
    val notice: Notice? = null,
    val noticeId: Int = 0,
)

class LyricsViewModel(
    private val feed: NowPlayingFeed,
    private val repository: LyricsRepository,
    private val translator: LineTranslator,
    translateByDefault: Flow<Boolean>,
    private val translationTarget: () -> String = { "ja" },
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
    private val seekMemory: SeekMemory = SeekMemory.None,
) : ViewModel() {
    private val _state = MutableStateFlow(LyricsUiState())
    val state: StateFlow<LyricsUiState> = _state.asStateFlow()

    private var translationWanted = false
    private var translatedTarget: String? = null
    private var loadedQuery: TrackQuery? = null
    private var loadJob: Job? = null
    private var waitJob: Job? = null
    private var waitingQuery: TrackQuery? = null
    private var translateJob: Job? = null
    private var searchJob: Job? = null
    private var seekCheckJob: Job? = null
    private val seekBlocked = mutableSetOf<String>()
    private val seekMisses = mutableMapOf<String, Int>()
    private var searchQuery: TrackQuery? = null

    init {
        viewModelScope.launch {
            seekMemory.blocked.distinctUntilChanged().collect { remembered ->
                seekBlocked.clear()
                seekBlocked += remembered
                seekMisses.clear()
                _state.update { it.copy(seekUnsupported = it.track?.packageName in seekBlocked) }
            }
        }
        viewModelScope.launch { feed.state.collect(::onFeed) }
        viewModelScope.launch {
            translateByDefault.distinctUntilChanged().collect { wanted ->
                if (wanted != translationWanted) toggleTranslation()
            }
        }
    }

    fun refreshAccess() = feed.refresh()

    fun reload() {
        loadedQuery?.let { load(it) }
    }

    fun retry() {
        loadedQuery?.let { load(it, refresh = true) }
    }

    fun control(command: PlayerCommand) {
        seekCheckJob?.cancel()
        feed.send(command)
    }

    fun seekTo(fraction: Float) {
        val duration = _state.value.track?.durationMs?.takeIf { it > 0 } ?: return
        sendSeek((duration * fraction.coerceIn(0f, 1f)).toLong())
    }

    fun seekToLine(index: Int) {
        val state = _state.value
        val track = state.track ?: return
        if (!track.canSeek) return
        val line = (state.content as? Content.Synced)?.lines?.getOrNull(index) ?: return
        if (!sendSeek((line.timeMs + state.offsetMs).coerceAtLeast(0))) return
        if (!state.syncEnabled) _state.update { it.copy(syncEnabled = true) }
    }

    fun clearNotice() = _state.update { it.copy(notice = null) }

    private fun showNotice(notice: Notice) = _state.update { it.copy(notice = notice, noticeId = it.noticeId + 1) }

    private fun sendSeek(targetMs: Long): Boolean {
        val track = _state.value.track ?: return false
        if (track.packageName in seekBlocked) {
            showNotice(Notice.SeekUnsupported)
            return false
        }
        feed.send(PlayerCommand.SeekTo(targetMs))
        seekCheckJob?.cancel()
        val nearEnd = track.durationMs?.let { targetMs > it - SEEK_END_MARGIN_MS } ?: false
        if (!track.isPlaying || nearEnd) return true
        seekCheckJob = viewModelScope.launch {
            delay(SEEK_CHECK_MS)
            val now = _state.value.track ?: return@launch
            if (now.packageName != track.packageName || now.query != track.query || !now.isPlaying) return@launch
            if (abs(now.positionAt(clock()) - targetMs) <= SEEK_TOLERANCE_MS) {
                seekMisses.remove(track.packageName)
                return@launch
            }
            val misses = (seekMisses[track.packageName] ?: 0) + 1
            seekMisses[track.packageName] = misses
            if (misses >= SEEK_MISSES_TO_BLOCK) {
                seekBlocked += track.packageName
                seekMemory.block(track.packageName)
                _state.update { it.copy(seekUnsupported = true) }
                showNotice(Notice.SeekUnsupported)
            }
        }
        return true
    }

    fun shiftOffset(deltaMs: Long) = saveOffset((_state.value.offsetMs + deltaMs).coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS))

    fun resetOffset() = saveOffset(0)

    private fun saveOffset(offsetMs: Long) {
        val query = loadedQuery ?: return
        _state.update { it.copy(offsetMs = offsetMs) }
        viewModelScope.launch { repository.setOffset(query, offsetMs) }
    }

    fun openSearch() {
        val track = _state.value.track ?: return
        val text = QueryCleaner.searchText(track.title, track.artist)
        searchQuery = loadedQuery ?: waitingQuery
        _state.update { it.copy(search = SearchUi(text)) }
    }

    fun search(text: String) {
        if (text.isBlank()) return
        searchJob?.cancel()
        _state.update { it.copy(search = SearchUi(text, SearchUi.Status.Searching)) }
        searchJob = viewModelScope.launch {
            val status = when (val result = repository.search(text.trim())) {
                is SearchResult.Found -> SearchUi.Status.Results(result.candidates)
                is SearchResult.Failed -> SearchUi.Status.Failed
            }
            _state.update { state -> state.copy(search = state.search?.takeIf { it.text == text }?.copy(status = status) ?: state.search) }
        }
    }

    fun closeSearch() {
        searchJob?.cancel()
        _state.update { it.copy(search = null) }
    }

    fun choose(candidate: Candidate) {
        val query = loadedQuery ?: waitingQuery ?: return
        if (searchQuery != query) return
        if (query == waitingQuery) {
            cancelWait()
            loadedQuery = query
        }
        searchJob?.cancel()
        loadJob?.cancel()
        translateJob?.cancel()
        loadJob = viewModelScope.launch {
            repository.choose(query, candidate.lyrics)
            _state.update {
                it.copy(search = null, content = contentOf(LyricsResult.Found(candidate.lyrics)), offsetMs = 0, translation = Translation.Off)
            }
            if (translationWanted) translateCurrent()
        }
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
            FeedState.NoAccess -> {
                cancelWait()
                _state.update { it.copy(screen = Screen.NeedsAccess, track = null) }
            }
            FeedState.Idle -> {
                cancelWait()
                _state.update { it.copy(screen = Screen.Idle, track = null) }
            }
            is FeedState.Playing -> {
                _state.update {
                    it.copy(screen = Screen.Track, track = feedState.track, seekUnsupported = feedState.track.packageName in seekBlocked)
                }
                val query = feedState.track.query
                if (query == loadedQuery || query == waitingQuery) return
                if (query.durationMs == null) waitForDuration(query) else load(query)
            }
        }
    }

    private fun waitForDuration(query: TrackQuery) {
        clearForLoad()
        loadedQuery = null
        waitingQuery = query
        waitJob = viewModelScope.launch {
            delay(DURATION_WAIT_MS)
            load(query, keepSearch = true)
        }
    }

    private fun cancelWait() {
        waitJob?.cancel()
        waitJob = null
        waitingQuery = null
    }

    private fun clearForLoad(keepSearch: Boolean = false) {
        cancelWait()
        loadJob?.cancel()
        translateJob?.cancel()
        if (!keepSearch) searchJob?.cancel()
        seekCheckJob?.cancel()
        _state.update { it.copy(content = Content.Loading, translation = Translation.Off, offsetMs = 0, search = if (keepSearch) it.search else null, notice = null) }
    }

    private fun load(query: TrackQuery, refresh: Boolean = false, keepSearch: Boolean = false) {
        clearForLoad(keepSearch)
        loadedQuery = query
        loadJob = viewModelScope.launch {
            val result = repository.lyricsFor(query, refresh)
            val content = contentOf(result)
            val offset = repository.offsetFor(query)
            _state.update { it.copy(content = content, offsetMs = offset) }
            if (result is LyricsResult.Found && !result.exact) showNotice(Notice.OtherLength)
            if (translationWanted) translateCurrent()
        }
    }

    private fun contentOf(result: LyricsResult): Content = when (result) {
        is LyricsResult.Found -> when (val lyrics = result.lyrics) {
            is Lyrics.Synced -> Content.Synced(lyrics.lines)
            is Lyrics.Plain -> Content.Plain(lyrics.lines)
            Lyrics.Instrumental -> Content.Instrumental
        }
        LyricsResult.NotFound -> Content.NotFound
        is LyricsResult.Failed -> Content.Failed(result.reason)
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

    private companion object {
        const val MAX_OFFSET_MS = 30_000L
        const val DURATION_WAIT_MS = 1_000L
        const val SEEK_CHECK_MS = 2_000L
        const val SEEK_TOLERANCE_MS = 4_000L
        const val SEEK_END_MARGIN_MS = 5_000L
        const val SEEK_MISSES_TO_BLOCK = 2
    }
}
