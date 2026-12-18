package io.github.kotaooka.lyricz.ui

import io.github.kotaooka.lyricz.lyrics.LyricLine
import io.github.kotaooka.lyricz.lyrics.Lyrics
import io.github.kotaooka.lyricz.lyrics.LyricsRepository
import io.github.kotaooka.lyricz.lyrics.LyricsResult
import io.github.kotaooka.lyricz.lyrics.LyricsSource
import io.github.kotaooka.lyricz.lyrics.Candidate
import io.github.kotaooka.lyricz.lyrics.LyricsStore
import io.github.kotaooka.lyricz.lyrics.Saved
import io.github.kotaooka.lyricz.lyrics.SearchResult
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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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

    private val store = object : LyricsStore {
        val saved = mutableMapOf<TrackQuery, Saved>()
        override suspend fun read(query: TrackQuery) = saved[query]
        override suspend fun write(query: TrackQuery, value: Saved) {
            saved[query] = value
        }
    }

    private val searches = mutableListOf<String>()
    private var searchResult: SearchResult = SearchResult.Found(listOf(candidate))

    private val seekMemory = object : SeekMemory {
        override val blocked = MutableStateFlow(emptySet<String>())
        override suspend fun block(packageName: String) {
            blocked.value = blocked.value + packageName
        }
    }

    private val repository by lazy { LyricsRepository(source, store, search = { searches += it; searchResult }) }

    private fun viewModel() = LyricsViewModel(
        feed,
        repository,
        translator,
        defaultTranslation,
        { target },
        { dispatcher.scheduler.currentTime },
        seekMemory,
    )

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
    fun `見つからなかったあと、もう一度探すで保存を使わずに取り直す`() = runTest(dispatcher) {
        source.results += LyricsResult.NotFound
        val vm = viewModel()
        play(song())
        assertEquals(Content.NotFound, vm.state.value.content)
        vm.retry()
        advanceUntilIdle()
        assertEquals(Content.Synced(synced.lines), vm.state.value.content)
        assertEquals(2, source.asked.size)
    }

    @Test
    fun `長さの違う版の歌詞なら時刻なしで出して知らせる`() = runTest(dispatcher) {
        source.results += LyricsResult.Found(Lyrics.Plain(listOf("Low tide")), exact = false)
        val vm = viewModel()
        play(song())
        assertEquals(Content.Plain(listOf("Low tide")), vm.state.value.content)
        assertEquals(Notice.OtherLength, vm.state.value.notice)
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
        val chosenLyrics = Lyrics.Plain(listOf("Low tide", "Letters"))
        val candidate = Candidate(9, "Paper Moons Over Lisbon (Live)", "The Harbor Lights", null, 241_000, chosenLyrics)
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

    @Test
    fun `時刻つきの行を押すとその行の時刻へ移る`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.seekToLine(1)
        assertEquals(listOf(PlayerCommand.SeekTo(61_000)), feed.sent)
    }

    @Test
    fun `シークできないアプリや時刻の無い歌詞では行を押しても移らない`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song().copy(canSeek = false))
        vm.seekToLine(1)
        source.results += LyricsResult.Found(Lyrics.Plain(listOf("a", "b")))
        play(song("Low Tide"))
        vm.seekToLine(1)
        assertEquals(emptyList<PlayerCommand>(), feed.sent)
    }

    @Test
    fun `歌詞を遅らせると行を押したときの時刻もその分遅れる`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.shiftOffset(500)
        vm.shiftOffset(500)
        advanceUntilIdle()
        assertEquals(1000L, vm.state.value.offsetMs)
        vm.seekToLine(1)
        assertEquals(listOf(PlayerCommand.SeekTo(62_000)), feed.sent)
    }

    @Test
    fun `ずらした時間は曲ごとに保存され次に流れたときにも使う`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.shiftOffset(-500)
        advanceUntilIdle()
        play(song("Low Tide"))
        assertEquals(0L, vm.state.value.offsetMs)
        play(song())
        assertEquals(-500L, vm.state.value.offsetMs)
        vm.resetOffset()
        advanceUntilIdle()
        assertEquals(0L, vm.state.value.offsetMs)
        assertEquals(0L, store.saved[song().query]!!.offsetMs)
    }

    @Test
    fun `別の歌詞を探すを開くと注記を外した曲名とアーティストが入っている`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song("Paper Moons Over Lisbon - 2011 Remaster"))
        vm.openSearch()
        assertEquals(SearchUi(text = "Paper Moons Over Lisbon The Harbor Lights"), vm.state.value.search)
    }

    @Test
    fun `アーティストがカタカナなら別の歌詞を探すには曲名だけが入っている`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song("Paper Moons Over Lisbon (Christmas Song)").copy(artist = "ハーバー・ライツ"))
        vm.openSearch()
        assertEquals(SearchUi(text = "Paper Moons Over Lisbon"), vm.state.value.search)
    }

    @Test
    fun `検索すると候補が出て選ぶとその歌詞になり保存される`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.openSearch()
        vm.search("paper moons")
        assertEquals(SearchUi.Status.Searching, vm.state.value.search?.status)
        advanceUntilIdle()
        assertEquals(listOf("paper moons"), searches)
        assertEquals(SearchUi(text = "paper moons", status = SearchUi.Status.Results(listOf(candidate))), vm.state.value.search)
        vm.choose(candidate)
        advanceUntilIdle()
        assertEquals(null, vm.state.value.search)
        assertEquals(Content.Plain(chosenLyrics.lines), vm.state.value.content)
        assertEquals(Saved(chosenLyrics, store.saved[song().query]!!.savedAtMs, chosen = true), store.saved[song().query])
    }

    @Test
    fun `選んだ歌詞に訳を出していれば訳し直す`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.toggleTranslation()
        advanceUntilIdle()
        vm.openSearch()
        vm.choose(candidate)
        advanceUntilIdle()
        assertEquals(Translation.Shown(listOf("訳:Low tide", "訳:Letters")), vm.state.value.translation)
    }

    @Test
    fun `検索に失敗したら失敗を出し閉じると消える`() = runTest(dispatcher) {
        searchResult = SearchResult.Failed(LyricsResult.Failed.Reason.Network)
        val vm = viewModel()
        play(song())
        vm.openSearch()
        vm.search("paper")
        advanceUntilIdle()
        assertEquals(SearchUi.Status.Failed, vm.state.value.search?.status)
        vm.closeSearch()
        assertEquals(null, vm.state.value.search)
    }

    @Test
    fun `空の言葉では検索しない`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.openSearch()
        vm.search("   ")
        advanceUntilIdle()
        assertEquals(emptyList<String>(), searches)
    }

    @Test
    fun `同期を切っているときに行を押すと移って同期に戻る`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.toggleSync()
        vm.seekToLine(0)
        assertEquals(listOf(PlayerCommand.SeekTo(41_000)), feed.sent)
        assertEquals(true, vm.state.value.syncEnabled)
    }

    @Test
    fun `シークしても再生位置が動かないことが2回続けばそのアプリではシークできないと知らせ以後は送らない`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.seekToLine(0)
        advanceTimeBy(4_000)
        assertEquals(false, vm.state.value.seekUnsupported)
        assertEquals(null, vm.state.value.notice)
        vm.seekToLine(0)
        advanceTimeBy(4_000)
        assertEquals(true, vm.state.value.seekUnsupported)
        assertEquals(Notice.SeekUnsupported, vm.state.value.notice)
        vm.seekToLine(1)
        vm.seekTo(0.5f)
        assertEquals(listOf(PlayerCommand.SeekTo(41_000), PlayerCommand.SeekTo(41_000)), feed.sent)
        play(song("Low Tide"))
        assertEquals(true, vm.state.value.seekUnsupported)
        assertEquals(null, vm.state.value.notice)
    }

    @Test
    fun `シークして再生位置が移ればシークできるままにする`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.seekToLine(0)
        advanceTimeBy(300)
        feed.state.value = FeedState.Playing(song(position = 41_000).copy(positionUpdatedAtMs = dispatcher.scheduler.currentTime))
        advanceTimeBy(2_500)
        assertEquals(false, vm.state.value.seekUnsupported)
        assertEquals(null, vm.state.value.notice)
    }

    @Test
    fun `知らせを消せる`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        repeat(2) {
            vm.seekToLine(0)
            advanceTimeBy(4_000)
        }
        vm.clearNotice()
        assertEquals(null, vm.state.value.notice)
    }

    @Test
    fun `一時停止中や曲の終わり近くへのシークや別の操作をしたときはシークの確認をしない`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song().copy(isPlaying = false))
        repeat(2) {
            vm.seekToLine(0)
            advanceTimeBy(4_000)
        }
        assertEquals(false, vm.state.value.seekUnsupported)
        play(song())
        repeat(2) {
            vm.seekTo(0.99f)
            advanceTimeBy(4_000)
        }
        assertEquals(false, vm.state.value.seekUnsupported)
        repeat(2) {
            vm.seekToLine(0)
            vm.control(PlayerCommand.Previous)
            advanceTimeBy(4_000)
        }
        assertEquals(false, vm.state.value.seekUnsupported)
    }

    @Test
    fun `同じ知らせがもう一度出ると知らせの番号が変わる`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        repeat(2) {
            vm.seekToLine(0)
            advanceTimeBy(4_000)
        }
        val first = vm.state.value.noticeId
        vm.seekToLine(0)
        assertEquals(Notice.SeekUnsupported, vm.state.value.notice)
        assertEquals(first + 1, vm.state.value.noticeId)
    }

    @Test
    fun `検索を開いた後に曲が変わったら古い候補を選んでも新しい曲には保存しない`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        vm.openSearch()
        play(song("Low Tide"))
        vm.choose(candidate)
        advanceUntilIdle()
        assertEquals(Content.Synced(synced.lines), vm.state.value.content)
        assertEquals(false, store.saved[song("Low Tide").query]!!.chosen)
    }

    @Test
    fun `検索の欄には注記を外した曲名と元のアーティストが入る`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song("Paper Moons (feat. Mara Vale)").copy(artist = "The Harbor Lights, Mara Vale"))
        vm.openSearch()
        assertEquals("Paper Moons The Harbor Lights, Mara Vale", vm.state.value.search?.text)
    }

    @Test
    fun `シークできないと覚えているアプリでは最初からシークを止める`() = runTest(dispatcher) {
        seekMemory.blocked.value = setOf("com.qobuz.music")
        val vm = viewModel()
        play(song())
        assertEquals(true, vm.state.value.seekUnsupported)
        vm.seekToLine(0)
        assertEquals(emptyList<PlayerCommand>(), feed.sent)
        assertEquals(Notice.SeekUnsupported, vm.state.value.notice)
    }

    @Test
    fun `シークできないと分かったアプリを覚える`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        repeat(2) {
            vm.seekToLine(0)
            advanceTimeBy(4_000)
        }
        assertEquals(setOf("com.qobuz.music"), seekMemory.blocked.value)
    }

    @Test
    fun `記録が同じまま流れ直しても数えたシークの失敗は消さない`() = runTest(dispatcher) {
        val repeating = object : SeekMemory {
            val flow = MutableSharedFlow<Set<String>>(replay = 1)
            override val blocked = flow
            override suspend fun block(packageName: String) {
                flow.emit(setOf(packageName))
            }
        }
        repeating.flow.emit(emptySet())
        val vm = LyricsViewModel(
            feed,
            LyricsRepository(source, store, search = { searchResult }),
            translator,
            defaultTranslation,
            { target },
            { dispatcher.scheduler.currentTime },
            repeating,
        )
        play(song())
        vm.seekToLine(0)
        advanceTimeBy(4_000)
        repeating.flow.emit(emptySet())
        vm.seekToLine(0)
        advanceTimeBy(4_000)
        assertEquals(setOf("com.qobuz.music"), repeating.flow.replayCache.single())
    }

    @Test
    fun `記録が消えたらまたシークを送る`() = runTest(dispatcher) {
        seekMemory.blocked.value = setOf("com.qobuz.music")
        val vm = viewModel()
        play(song())
        seekMemory.blocked.value = emptySet()
        advanceUntilIdle()
        assertEquals(false, vm.state.value.seekUnsupported)
        vm.seekToLine(0)
        assertEquals(1, feed.sent.filterIsInstance<PlayerCommand.SeekTo>().size)
    }

    @Test
    fun `長さが届く前の曲は少し待ち長さが届けば長さつきで一度だけ取りに行く`() = runTest(dispatcher) {
        viewModel()
        feed.state.value = FeedState.Playing(song().copy(durationMs = null))
        advanceTimeBy(300)
        feed.state.value = FeedState.Playing(song())
        advanceUntilIdle()
        assertEquals(listOf(TrackQuery("Paper Moons Over Lisbon", "The Harbor Lights", "Low Tide Letters", 214_000)), source.asked)
    }

    @Test
    fun `長さが届かなければ待った後に長さなしで取りに行く`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song().copy(durationMs = null))
        assertEquals(1, source.asked.size)
        assertEquals(Content.Synced(synced.lines), vm.state.value.content)
    }

    @Test
    fun `通知へのアクセスが無くなったら前の曲を残さない`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        feed.state.value = FeedState.NoAccess
        advanceUntilIdle()
        assertEquals(null, vm.state.value.track)
    }

    @Test
    fun `読み込んだ後に読み直すと今の曲に読み込んだ歌詞とずらした時間を出す`() = runTest(dispatcher) {
        val vm = viewModel()
        play(song())
        val query = TrackQuery("Paper Moons Over Lisbon", "The Harbor Lights", "Low Tide Letters", 214_000)
        repository.importAll(listOf(query to Saved(Lyrics.Plain(listOf("imported")), 1, chosen = true, offsetMs = 1_500)))
        vm.reload()
        advanceUntilIdle()
        assertEquals(Content.Plain(listOf("imported")), vm.state.value.content)
        assertEquals(1_500L, vm.state.value.offsetMs)
        assertEquals(1, source.asked.size)
    }

    @Test
    fun `長さを待つ間に別の歌詞を探して選ぶとその歌詞になり待った後も取りに行かない`() = runTest(dispatcher) {
        val vm = viewModel()
        feed.state.value = FeedState.Playing(song().copy(durationMs = null))
        advanceTimeBy(100)
        vm.openSearch()
        vm.search("paper moons")
        advanceTimeBy(100)
        vm.choose(candidate)
        advanceUntilIdle()
        assertEquals(Content.Plain(chosenLyrics.lines), vm.state.value.content)
        assertEquals(true, store.saved[song().copy(durationMs = null).query]?.chosen)
        assertEquals(emptyList<TrackQuery>(), source.asked)
    }

    @Test
    fun `長さを待つ間に開いた検索は待ち終わっても閉じない`() = runTest(dispatcher) {
        val vm = viewModel()
        feed.state.value = FeedState.Playing(song().copy(durationMs = null))
        advanceTimeBy(100)
        vm.openSearch()
        advanceUntilIdle()
        assertEquals(true, vm.state.value.search != null)
    }
}
