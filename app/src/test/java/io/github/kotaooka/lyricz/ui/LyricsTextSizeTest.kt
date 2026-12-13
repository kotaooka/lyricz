package io.github.kotaooka.lyricz.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsTextSizeTest {
    @Test
    fun `4段階の大きさを小さい順に並べ標準を1倍にする`() {
        assertEquals(listOf(LyricsTextSize.Small, LyricsTextSize.Standard, LyricsTextSize.Large, LyricsTextSize.Huge), LyricsTextSize.entries)
        assertEquals(1f, LyricsTextSize.Standard.scale)
        assertEquals(listOf(0.85f, 1f, 1.2f, 1.4f), LyricsTextSize.entries.map { it.scale })
    }

    @Test
    fun `保存した名前から戻し知らない名前は標準にする`() {
        assertEquals(LyricsTextSize.Large, LyricsTextSize.of("large"))
        assertEquals(LyricsTextSize.Standard, LyricsTextSize.of(null))
        assertEquals(LyricsTextSize.Standard, LyricsTextSize.of("gigantic"))
        assertEquals("huge", LyricsTextSize.Huge.key)
    }
}
