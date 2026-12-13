package io.github.kotaooka.lyricz.ui

import io.github.kotaooka.lyricz.lyrics.LyricLine
import io.github.kotaooka.lyricz.lyrics.Lyrics
import io.github.kotaooka.lyricz.lyrics.LyricsRepository
import io.github.kotaooka.lyricz.lyrics.LyricsResult
import io.github.kotaooka.lyricz.lyrics.LyricsSource
import io.github.kotaooka.lyricz.lyrics.TrackQuery
import io.github.kotaooka.lyricz.nowplaying.FeedState
import io.github.kotaooka.lyricz.nowplaying.NowPlaying
import io.github.kotaooka.lyricz.nowplaying.NowPlayingFeed
import io.github.kotaooka.lyricz.nowplaying.PlayerCommand
import io.github.kotaooka.lyricz.translate.LineTranslator
import io.github.kotaooka.lyricz.translate.TranslationOutcome
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LyricsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private class FakeFeed : NowPlayingFeed {
        override val state = MutableStateFlow<FeedState>(FeedState.Idle)
        var refreshed = 0
        val sent = mutableListOf<PlayerCommand>()
        override fun refresh() {
            refreshed++
        }

        override fun send(command: PlayerCommand) {
            sent += command
        }
    }

    private class FakeSource : LyricsSource {
        val asked = mutableListOf<TrackQuery>()
        val results = ArrayDeque<LyricsResult>()
        override suspend fun fetch(query: TrackQuery): LyricsResult {
            asked += query
            return results.removeFirstOrNull() ?: LyricsResult.Found(synced)
        }
    }

    private class FakeTranslator : LineTranslator {
        var gate: CompletableDeferred<Unit>? = null
        val targets = mutableListOf<String>()
        override suspend fun translate(lines: List<String>, target: String, onDownloading: () -> Unit): TranslationOutcome {
            targets += target
            gate?.let {
                onDownloading()
                it.await()
            }
            return TranslationOutcome.Done(lines.map { "訳:$it" })
        }
    }

    private val feed = FakeFeed()
    private val source = FakeSource()
    private val translator = FakeTranslator()
    private val defaultTranslation = MutableStateFlow(false)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private var target = "ja"

    private fun viewModel() = LyricsViewModel(feed, LyricsRepository(source), translator, defaultTranslation) { target }

    private fun song(title: String = "Paper Moons Over Lisbon", position: Long = 60_000) = NowPlaying(
        packageName = "com.qobuz.music",
        title = title,
        artist = "The Harbor Lights",
        album = "Low Tide Letters",
        durationMs = 214_000,
        positionMs = position,
        positionUpdatedAtMs = 0,
        speed = 1f,
        isPlaying = true,
    )

    private fun TestScope.play(track: NowPlaying) {
        feed.state.value = FeedState.Playing(track)
        advanceUntilIdle()
    }

    @Test
    fun `通知へのアクセスが無ければ許可の案内の状態になる`() = runTest(dispatcher) {
        val vm = viewModel()
        feed.state.value = FeedState.NoAccess
        advanceUntilIdle()
        assertEquals(Screen.NeedsAccess, vm.state.value.screen)
    }

    @Test
    fun `何も再生していなければ待ちの状態になる`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(Screen.Idle, vm.state.value.screen)
    }

    @Test
    fun `曲が流れると歌詞を取りに行き時刻つきの行を出す`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        assertEquals(Screen.Track, vm.state.value.screen)
        assertEquals(Content.Synced(synced.lines), vm.state.value.content)
        assertEquals(listOf(TrackQuery("Paper Moons Over Lisbon", "The Harbor Lights", "Low Tide Letters", 214_000)), source.asked)
    }

    @Test
    fun `同じ曲の再生位置が変わっても取り直さない`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song(position = 60_000))
        play(song(position = 90_000))
        assertEquals(1, source.asked.size)
        assertEquals(90_000L, vm.state.value.track?.positionMs)
    }

    @Test
    fun `曲が変わると次の曲の歌詞を取りに行く`() = runTest(dispatcher) {
        viewModel()
        play(song("Paper Moons Over Lisbon"))
        play(song("Low Tide"))
        assertEquals(listOf("Paper Moons Over Lisbon", "Low Tide"), source.asked.map { it.title })
    }

    @Test
    fun `通信に失敗したあと、もう一度試すで取り直す`() = runTest(dispatcher) {
        source.results += LyricsResult.Failed(LyricsResult.Failed.Reason.Network)
        val vm = viewModel()
        play(song())
        assertEquals(Content.Failed(LyricsResult.Failed.Reason.Network), vm.state.value.content)
        vm.retry()
        advanceUntilIdle()
        assertEquals(Content.Synced(synced.lines), vm.state.value.content)
        assertEquals(2, source.asked.size)
    }

    @Test
    fun `見つからない曲と歌詞のない曲はそれぞれの状態になる`() = runTest(dispatcher) {
        source.results += LyricsResult.NotFound
        source.results += LyricsResult.Found(Lyrics.Instrumental)
        val vm = viewModel()
        play(song("A"))
        assertEquals(Content.NotFound, vm.state.value.content)
        play(song("B"))
        assertEquals(Content.Instrumental, vm.state.value.content)
    }

    @Test
    fun `訳を入れると初回はダウンロード中になり、そのあと各行に訳が付く`() = runTest(dispatcher) {
        translator.gate = CompletableDeferred()
        val vm = viewModel()
        play(song())
        vm.toggleTranslation()
        advanceUntilIdle()
        assertEquals(Translation.Downloading, vm.state.value.translation)
        translator.gate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(Translation.Shown(listOf("訳:I folded every letter", "訳:Paper moons over Lisbon")), vm.state.value.translation)
        vm.toggleTranslation()
        assertEquals(Translation.Off, vm.state.value.translation)
    }

    @Test
    fun `訳を最初から出す設定なら曲が流れると訳が付く`() = runTest(dispatcher) {
        defaultTranslation.value = true
        val vm = viewModel()
        play(song())
        assertEquals(Translation.Shown(listOf("訳:I folded every letter", "訳:Paper moons over Lisbon")), vm.state.value.translation)
    }

    @Test
    fun `訳を最初から出す設定があとから読み込まれても訳が付く`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        assertEquals(Translation.Off, vm.state.value.translation)
        defaultTranslation.value = true
        advanceUntilIdle()
        assertEquals(Translation.Shown(listOf("訳:I folded every letter", "訳:Paper moons over Lisbon")), vm.state.value.translation)
    }

    @Test
    fun `同期を切っても行はそのまま残る`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.toggleSync()
        assertEquals(false, vm.state.value.syncEnabled)
        assertEquals(Content.Synced(synced.lines), vm.state.value.content)
    }

    private companion object {
        val synced = Lyrics.Synced(listOf(LyricLine(41_000, "I folded every letter"), LyricLine(61_000, "Paper moons over Lisbon")))
    }

    @Test
    fun `再生のボタンで再生中のアプリに命令を送る`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.control(PlayerCommand.TogglePlay)
        vm.control(PlayerCommand.Next)
        vm.control(PlayerCommand.Previous)
        assertEquals(listOf(PlayerCommand.TogglePlay, PlayerCommand.Next, PlayerCommand.Previous), feed.sent)
    }

    @Test
    fun `シークバーの位置を曲の長さに掛けた時刻へ移る`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.seekTo(0.5f)
        assertEquals(listOf(PlayerCommand.SeekTo(107_000)), feed.sent)
    }

    @Test
    fun `長さの分からない曲ではシークしない`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song().copy(durationMs = null))
        vm.seekTo(0.5f)
        assertEquals(emptyList<PlayerCommand>(), feed.sent)
    }

    @Test
    fun `端末の言語で決めた先の言語に訳す`() = runTest(dispatcher) {
        target = "en"
        val vm = viewModel()
        play(song())
        vm.toggleTranslation()
        advanceUntilIdle()
        assertEquals(listOf("en"), translator.targets)
    }

    @Test
    fun `言語を切り替えると新しい言語で訳し直す`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.toggleTranslation()
        advanceUntilIdle()
        target = "en"
        vm.checkTranslationTarget()
        advanceUntilIdle()
        assertEquals(listOf("ja", "en"), translator.targets)
    }

    @Test
    fun `言語が変わらなければ訳し直さない`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.toggleTranslation()
        advanceUntilIdle()
        vm.checkTranslationTarget()
        advanceUntilIdle()
        assertEquals(listOf("ja"), translator.targets)
    }
}
