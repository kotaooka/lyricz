package io.github.kotaooka.lyricz.ui

import io.github.kotaooka.lyricz.lyrics.Candidate
import io.github.kotaooka.lyricz.lyrics.Lyrics
import org.junit.Assert.assertEquals
import org.junit.Test

class CandidateOrderTest {
    private fun c(id: Long, durationMs: Long?) = Candidate(id, "Paper Moons", "The Harbor Lights", null, durationMs, Lyrics.Plain(listOf("x")))

    @Test
    fun `候補は今の曲と長さが近い順に並べ長さの分からないものは最後にする`() {
        val candidates = listOf(c(1, null), c(2, 260_000), c(3, 181_000), c(4, 172_000), c(5, 186_000))
        assertEquals(listOf(4L, 3L, 5L, 2L, 1L), orderCandidates(candidates, 171_000).map { it.id })
    }

    @Test
    fun `今の曲の長さが分からなければ並びを変えない`() {
        val candidates = listOf(c(1, null), c(2, 260_000), c(3, 181_000))
        assertEquals(listOf(1L, 2L, 3L), orderCandidates(candidates, null).map { it.id })
        assertEquals(listOf(1L, 2L, 3L), orderCandidates(candidates, 0).map { it.id })
    }
}
