package io.github.kotaooka.lyricz.lyrics

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileLyricsStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun track(n: Int) = TrackQuery("Song $n", "The Harbor Lights", "Low Tide Letters", 214_000)

    private val synced = Lyrics.Synced(listOf(LyricLine(41_000, "I folded every letter"), LyricLine(61_000, "Paper moons over Lisbon")))

    @Test
    fun `書いた歌詞を作り直した保存先からも読める`() = runTest {
        val dir = folder.newFolder()
        FileLyricsStore(dir).write(track(1), Saved(synced, savedAtMs = 5, chosen = true, offsetMs = -500))
        assertEquals(Saved(synced, savedAtMs = 5, chosen = true, offsetMs = -500), FileLyricsStore(dir).read(track(1)))
    }

    @Test
    fun `普通の歌詞と歌詞のない曲と見つからない結果も読める`() = runTest {
        val store = FileLyricsStore(folder.newFolder())
        store.write(track(1), Saved(Lyrics.Plain(listOf("a", "", "b")), 1))
        store.write(track(2), Saved(Lyrics.Instrumental, 2))
        store.write(track(3), Saved(null, 3))
        assertEquals(Saved(Lyrics.Plain(listOf("a", "", "b")), 1), store.read(track(1)))
        assertEquals(Saved(Lyrics.Instrumental, 2), store.read(track(2)))
        assertEquals(Saved(null, 3), store.read(track(3)))
    }

    @Test
    fun `書いていない曲は無い`() = runTest {
        assertNull(FileLyricsStore(folder.newFolder()).read(track(1)))
    }

    @Test
    fun `長さが1秒未満違うだけなら同じ曲として読む`() = runTest {
        val store = FileLyricsStore(folder.newFolder())
        store.write(track(1), Saved(synced, 1))
        assertEquals(Saved(synced, 1), store.read(track(1).copy(durationMs = 214_400)))
    }

    @Test
    fun `上限を超えたら古いものから消す`() = runTest {
        val dir = folder.newFolder()
        var now = 0L
        val store = FileLyricsStore(dir, maxEntries = 3, clock = { now })
        (1..4).forEach {
            now = it * 1000L
            store.write(track(it), Saved(synced, now))
        }
        assertNull(store.read(track(1)))
        assertEquals(Saved(synced, 4000), store.read(track(4)))
        assertEquals(3, dir.listFiles()!!.size)
    }

    @Test
    fun `壊れたファイルは無いものとして扱う`() = runTest {
        val dir = folder.newFolder()
        val store = FileLyricsStore(dir)
        store.write(track(1), Saved(synced, 1))
        dir.listFiles()!!.single().writeText("{broken")
        assertNull(store.read(track(1)))
    }
}
