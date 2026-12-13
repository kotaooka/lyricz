package io.github.kotaooka.lyricz.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchLinkTest {
    @Test
    fun `曲名とアーティストとlyricsをGoogleで検索するURLにする`() {
        assertEquals(
            "https://www.google.com/search?q=Paper+Moons+Over+Lisbon+The+Harbor+Lights+lyrics",
            SearchLink.forTrack("Paper Moons Over Lisbon", "The Harbor Lights"),
        )
    }

    @Test
    fun `記号と日本語はURLの形に変える`() {
        assertEquals(
            "https://www.google.com/search?q=Rock+%26+Roll+%E6%B8%AF+lyrics",
            SearchLink.forTrack("Rock & Roll", "港"),
        )
    }
}
