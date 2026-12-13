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
}
