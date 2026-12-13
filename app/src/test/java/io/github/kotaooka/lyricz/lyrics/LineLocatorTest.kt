package io.github.kotaooka.lyricz.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class LineLocatorTest {
    private val lines = listOf(
        LyricLine(41_000, "I folded every letter"),
        LyricLine(46_000, "and floated them like boats"),
        LyricLine(61_000, "Paper moons over Lisbon"),
    )

    @Test
    fun `最初の行より前はまだどの行でもない`() {
        assertEquals(-1, LineLocator.indexAt(lines, 40_999))
    }

    @Test
    fun `行の時刻ちょうどでその行になる`() {
        assertEquals(0, LineLocator.indexAt(lines, 41_000))
        assertEquals(2, LineLocator.indexAt(lines, 61_000))
    }

    @Test
    fun `次の行の1ミリ秒前までは前の行のまま`() {
        assertEquals(1, LineLocator.indexAt(lines, 60_999))
    }

    @Test
    fun `最後の行より後は最後の行のまま`() {
        assertEquals(2, LineLocator.indexAt(lines, 214_000))
    }

    @Test
    fun `行が無ければどの行でもない`() {
        assertEquals(-1, LineLocator.indexAt(emptyList(), 10_000))
    }
}
