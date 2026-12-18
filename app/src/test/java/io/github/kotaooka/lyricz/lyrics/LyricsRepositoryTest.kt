package io.github.kotaooka.lyricz.lyrics

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsRepositoryTest {
    private class FakeSource : LyricsSource {
        val asked = mutableListOf<TrackQuery>()
        var running = 0
        var maxRunning = 0
        var result: LyricsResult = LyricsResult.Found(Lyrics.Plain(listOf("line")))

        override suspend fun fetch(query: TrackQuery): LyricsResult {
            running++
            maxRunning = maxOf(maxRunning, running)
            asked += query
            delay(100)
            running--
            return result
        }
    }

    private fun track(n: Int) = TrackQuery("Song $n", "Artist", null, 200_000)

    @Test
    fun `同じ曲は二度目に取りに行かない`() = runTest {
        val source = FakeSource()
        val repo = LyricsRepository(source)
        repo.lyricsFor(track(1))
        repo.lyricsFor(track(1))
        assertEquals(1, source.asked.size)
    }

    @Test
    fun `51曲目を覚えると一番古い曲を忘れる`() = runTest {
        val source = FakeSource()
        val repo = LyricsRepository(source)
        (1..51).forEach { repo.lyricsFor(track(it)) }
        repo.lyricsFor(track(51))
        repo.lyricsFor(track(1))
        assertEquals(52, source.asked.size)
    }

    @Test
    fun `失敗した結果は覚えず次は取りに行く`() = runTest {
        val source = FakeSource().apply { result = LyricsResult.Failed(LyricsResult.Failed.Reason.Network) }
        val repo = LyricsRepository(source)
        repo.lyricsFor(track(1))
        repo.lyricsFor(track(1))
        assertEquals(2, source.asked.size)
    }

    @Test
    fun `同時に頼まれても一つずつ順に取りに行く`() = runTest {
        val source = FakeSource()
        val repo = LyricsRepository(source)
        (1..3).map { async { repo.lyricsFor(track(it)) } }.awaitAll()
        assertEquals(1, source.maxRunning)
        assertEquals(3, source.asked.size)
    }

    private class MemoryStore : LyricsStore {
        val saved = mutableMapOf<TrackQuery, Saved>()
        override suspend fun read(query: TrackQuery) = saved[query]
        override suspend fun write(query: TrackQuery, value: Saved) {
            saved[query] = value
        }
    }

    private val plain = Lyrics.Plain(listOf("line"))

    @Test
    fun `取れた歌詞は保存し作り直しても通信せずに出す`() = runTest {
        val store = MemoryStore()
        LyricsRepository(FakeSource(), store, clock = { 7 }).lyricsFor(track(1))
        assertEquals(Saved(plain, 7), store.saved[track(1)])
        val source = FakeSource().apply { result = LyricsResult.Failed(LyricsResult.Failed.Reason.Network) }
        assertEquals(LyricsResult.Found(plain), LyricsRepository(source, store).lyricsFor(track(1)))
        assertEquals(0, source.asked.size)
    }

    @Test
    fun `探し直しを頼まれたら見つからなかった結果は取り直し見つかった歌詞はそのまま使う`() = runTest {
        val store = MemoryStore()
        store.saved[track(1)] = Saved(null, 100)
        store.saved[track(2)] = Saved(Lyrics.Plain(listOf("kept")), 100)
        val source = FakeSource()
        val repo = LyricsRepository(source, store, clock = { 200 })
        assertEquals(LyricsResult.Found(plain), repo.lyricsFor(track(1), refresh = true))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("kept"))), repo.lyricsFor(track(2), refresh = true))
        assertEquals(listOf(track(1)), source.asked)
    }

    @Test
    fun `長さの違う版の歌詞はアプリを閉じるまでだけ覚えて保存しない`() = runTest {
        val store = MemoryStore()
        val source = FakeSource()
        source.result = LyricsResult.Found(plain, exact = false)
        val repo = LyricsRepository(source, store)
        assertEquals(LyricsResult.Found(plain, exact = false), repo.lyricsFor(track(1)))
        assertEquals(LyricsResult.Found(plain, exact = false), repo.lyricsFor(track(1)))
        assertEquals(1, source.asked.size)
        assertEquals(null, store.saved[track(1)])
        repo.lyricsFor(track(1), refresh = true)
        assertEquals(2, source.asked.size)
        LyricsRepository(source, store).lyricsFor(track(1))
        assertEquals(3, source.asked.size)
    }

    private val romanized = Lyrics.Plain(listOf("naengjanggoe karega isseo", "eojeboda oneul deo masisseo", "neoneun naui jeonyeogiya"))

    @Test
    fun `アプリを更新する前に保存したローマ字の歌詞は原文に替え選んだ歌詞は変えない`() = runTest {
        val store = MemoryStore()
        store.saved[track(1)] = Saved(romanized, 100, offsetMs = 500)
        store.saved[track(2)] = Saved(romanized, 100, chosen = true)
        store.saved[track(3)] = Saved(romanized, 200)
        val source = FakeSource().also { it.result = LyricsResult.Found(hangul) }
        val repo = LyricsRepository(source, store, clock = { 300 }, retryMissingBefore = 150)
        assertEquals(LyricsResult.Found(hangul), repo.lyricsFor(track(1)))
        assertEquals(Saved(hangul, 300), store.saved[track(1)])
        assertEquals(LyricsResult.Found(romanized), repo.lyricsFor(track(2)))
        assertEquals(LyricsResult.Found(romanized), repo.lyricsFor(track(3)))
        assertEquals(listOf(track(1)), source.asked)
    }

    private val hangul = Lyrics.Plain(listOf("냉장고에 카레가 있어", "어제보다 오늘 더 맛있어", "너는 나의 저녁이야"))

    @Test
    fun `時刻つきのローマ字の歌詞は時刻なしの原文に替えない`() = runTest {
        val synced = Lyrics.Synced(romanized.lines.mapIndexed { i, text -> LyricLine(i * 1000L, text) })
        val store = MemoryStore()
        store.saved[track(1)] = Saved(synced, 100, offsetMs = 500)
        val source = FakeSource().also { it.result = LyricsResult.Found(hangul) }
        assertEquals(LyricsResult.Found(synced), LyricsRepository(source, store, clock = { 300 }, retryMissingBefore = 150).lyricsFor(track(1)))
        assertEquals(Saved(synced, 300, offsetMs = 500), store.saved[track(1)])
    }

    @Test
    fun `原文を確かめられなかったら次にアプリを開いたときに取り直す`() = runTest {
        val store = MemoryStore()
        val source = FakeSource().also { it.result = LyricsResult.Found(romanized, checked = false) }
        fun repo() = LyricsRepository(source, store, clock = { 300 }, retryMissingBefore = 150)
        repo().let { repo -> repeat(2) { repo.lyricsFor(track(1)) } }
        assertEquals(1, source.asked.size)
        repo().let { repo -> repeat(2) { assertEquals(LyricsResult.Found(romanized), repo.lyricsFor(track(1))) } }
        assertEquals(2, source.asked.size)
        source.result = LyricsResult.Found(hangul)
        assertEquals(LyricsResult.Found(hangul), repo().lyricsFor(track(1)))
    }

    @Test
    fun `取り直しが長引いたら保存した歌詞を出し取り直す間に読み込んだ歌詞は上書きしない`() = runTest {
        val store = MemoryStore()
        store.saved[track(1)] = Saved(romanized, 100)
        val slow = LyricsRepository({ delay(60_000); LyricsResult.Found(hangul) }, store, clock = { 300 }, retryMissingBefore = 150)
        assertEquals(LyricsResult.Found(romanized), slow.lyricsFor(track(1)))
        assertEquals(true, testScheduler.currentTime <= 6_000)

        val imported = Saved(Lyrics.Plain(listOf("imported")), 50, chosen = true)
        lateinit var repo: LyricsRepository
        repo = LyricsRepository({ repo.importAll(listOf(track(1) to imported)); LyricsResult.Found(hangul) }, store, clock = { 300 }, retryMissingBefore = 150)
        assertEquals(LyricsResult.Found(imported.lyrics!!), repo.lyricsFor(track(1)))
        assertEquals(imported, store.saved[track(1)])
    }

    @Test
    fun `取り直せなかったローマ字の歌詞は消さずに使い続ける`() = runTest {
        val others = listOf(LyricsResult.NotFound, LyricsResult.Found(plain, exact = false), LyricsResult.Found(romanized))
        for (result in others) {
            val store = MemoryStore()
            store.saved[track(1)] = Saved(romanized, 100, offsetMs = 500)
            val source = FakeSource().also { it.result = result }
            val repo = LyricsRepository(source, store, clock = { 300 }, retryMissingBefore = 150)
            repeat(2) { assertEquals(LyricsResult.Found(romanized), repo.lyricsFor(track(1))) }
            assertEquals(1, source.asked.size)
            assertEquals(Saved(romanized, 300, offsetMs = 500), store.saved[track(1)])
        }
        val store = MemoryStore()
        store.saved[track(1)] = Saved(romanized, 100, offsetMs = 500)
        val source = FakeSource().also { it.result = LyricsResult.Failed(LyricsResult.Failed.Reason.Network) }
        assertEquals(LyricsResult.Found(romanized), LyricsRepository(source, store, clock = { 300 }, retryMissingBefore = 150).lyricsFor(track(1)))
        assertEquals(Saved(romanized, 100, offsetMs = 500), store.saved[track(1)])
    }

    @Test
    fun `アプリを更新する前に見つからなかった結果は3日たたなくても取り直す`() = runTest {
        val store = MemoryStore()
        store.saved[track(1)] = Saved(null, 100)
        store.saved[track(2)] = Saved(null, 200)
        val source = FakeSource()
        val repo = LyricsRepository(source, store, clock = { 300 }, retryMissingBefore = 150)
        assertEquals(LyricsResult.Found(plain), repo.lyricsFor(track(1)))
        assertEquals(LyricsResult.NotFound, repo.lyricsFor(track(2)))
        assertEquals(1, source.asked.size)
    }

    @Test
    fun `見つからなかった結果は3日のあいだは取りに行かずその後は取り直す`() = runTest {
        val store = MemoryStore()
        store.saved[track(1)] = Saved(null, 0)
        val day = 24 * 60 * 60 * 1000L
        val source = FakeSource()
        assertEquals(LyricsResult.NotFound, LyricsRepository(source, store, clock = { 3 * day - 1 }).lyricsFor(track(1)))
        assertEquals(0, source.asked.size)
        assertEquals(LyricsResult.Found(plain), LyricsRepository(source, store, clock = { 3 * day }).lyricsFor(track(1)))
        assertEquals(1, source.asked.size)
    }

    @Test
    fun `取り直してもずらした時間は残す`() = runTest {
        val store = MemoryStore()
        store.saved[track(1)] = Saved(null, 0, offsetMs = 500)
        LyricsRepository(FakeSource(), store, clock = { 10 * 24 * 60 * 60 * 1000L }).lyricsFor(track(1))
        assertEquals(500L, store.saved[track(1)]!!.offsetMs)
    }

    @Test
    fun `選んだ歌詞はその曲の歌詞になりずらした時間は0に戻る`() = runTest {
        val store = MemoryStore()
        val repo = LyricsRepository(FakeSource(), store, clock = { 9 })
        repo.lyricsFor(track(1))
        repo.setOffset(track(1), 1000)
        val other = Lyrics.Plain(listOf("other"))
        repo.choose(track(1), other)
        assertEquals(LyricsResult.Found(other), repo.lyricsFor(track(1)))
        assertEquals(Saved(other, 9, chosen = true, offsetMs = 0), store.saved[track(1)])
    }

    @Test
    fun `ずらした時間を保存して読み出せる`() = runTest {
        val store = MemoryStore()
        val repo = LyricsRepository(FakeSource(), store)
        repo.lyricsFor(track(1))
        assertEquals(0L, repo.offsetFor(track(1)))
        repo.setOffset(track(1), -1500)
        assertEquals(-1500L, repo.offsetFor(track(1)))
        assertEquals(-1500L, LyricsRepository(FakeSource(), store).offsetFor(track(1)))
    }

    @Test
    fun `検索は一つずつ順に送り結果をそのまま返す`() = runTest {
        val found = listOf(Candidate(1, "Paper Moons", "The Harbor Lights", "Low Tide Letters", 214_000, plain))
        val search = object : LyricsSearch {
            var running = 0
            var maxRunning = 0
            override suspend fun search(text: String): SearchResult {
                running++
                maxRunning = maxOf(maxRunning, running)
                delay(100)
                running--
                return SearchResult.Found(found)
            }
        }
        val repo = LyricsRepository(FakeSource(), search = search)
        val results = (1..2).map { async { repo.search("paper moons") } }.awaitAll()
        assertEquals(listOf(SearchResult.Found(found), SearchResult.Found(found)), results)
        assertEquals(1, search.maxRunning)
    }

    @Test
    fun `読み込んだ歌詞は通信せずに出し、書き出すと同じものが出る`() = runTest {
        val source = FakeSource()
        val saved = mutableMapOf<TrackQuery, Saved>()
        val store = object : LyricsStore {
            override suspend fun read(query: TrackQuery) = saved[query]
            override suspend fun write(query: TrackQuery, value: Saved) { saved[query] = value }
            override suspend fun entries() = saved.toList()
        }
        val repo = LyricsRepository(source, store)
        val chosen = Saved(Lyrics.Plain(listOf("chosen")), 1, chosen = true, offsetMs = 1_500)
        repo.importAll(listOf(track(1) to chosen))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("chosen"))), repo.lyricsFor(track(1)))
        assertEquals(1_500, repo.offsetFor(track(1)))
        assertEquals(0, source.asked.size)
        assertEquals(listOf(track(1) to chosen), repo.exportAll())
    }

    @Test
    fun `長さの違う版を出した曲で歌詞を選ぶか読み込むと次からはその歌詞を出す`() = runTest {
        val source = FakeSource().apply { result = LyricsResult.Found(plain, exact = false) }
        val repo = LyricsRepository(source, MemoryStore())
        repo.lyricsFor(track(1))
        repo.lyricsFor(track(2))
        val chosen = Lyrics.Plain(listOf("chosen"))
        repo.choose(track(1), chosen)
        assertEquals(LyricsResult.Found(chosen), repo.lyricsFor(track(1)))
        repo.importAll(listOf(track(2) to Saved(chosen, 1, chosen = true)))
        assertEquals(LyricsResult.Found(chosen), repo.lyricsFor(track(2)))
    }

    @Test
    fun `取りに行っている間に読み込んだ歌詞は取れた結果で上書きしない`() = runTest {
        val store = MemoryStore()
        val repo = LyricsRepository(FakeSource(), store)
        val imported = Saved(Lyrics.Plain(listOf("imported")), 1, chosen = true, offsetMs = 1_500)
        val fetching = async { repo.lyricsFor(track(1)) }
        delay(50)
        repo.importAll(listOf(track(1) to imported))
        fetching.await()
        assertEquals(imported, store.saved[track(1)])
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("imported"))), repo.lyricsFor(track(1)))
        assertEquals(1_500, repo.offsetFor(track(1)))
    }

    @Test
    fun `取りに行く間にずらした時間を変えても取れた歌詞を保存し変えた時間を残す`() = runTest {
        val store = MemoryStore()
        store.saved[track(1)] = Saved(null, 0, offsetMs = 500)
        val repo = LyricsRepository(FakeSource(), store, clock = { 7 })
        val fetching = async { repo.lyricsFor(track(1), refresh = true) }
        delay(50)
        repo.setOffset(track(1), 1_000)
        assertEquals(LyricsResult.Found(plain), fetching.await())
        assertEquals(Saved(plain, 7, offsetMs = 1_000), store.saved[track(1)])
    }

    @Test
    fun `長さの違う版を取りに行く間に読み込んだ歌詞はその後も読み込んだほうを出す`() = runTest {
        val source = FakeSource().apply { result = LyricsResult.Found(plain, exact = false) }
        val repo = LyricsRepository(source, MemoryStore())
        val imported = Lyrics.Plain(listOf("imported"))
        val fetching = async { repo.lyricsFor(track(1)) }
        delay(50)
        repo.importAll(listOf(track(1) to Saved(imported, 1, chosen = true)))
        fetching.await()
        assertEquals(LyricsResult.Found(imported), repo.lyricsFor(track(1)))
    }
}
