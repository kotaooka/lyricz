package io.github.kotaooka.lyricz.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class QueryCleanerTest {
    private fun q(title: String, artist: String) = TrackQuery(title, artist, "Album", 200_000)

    @Test
    fun `曲名の括弧の注記を外す`() {
        assertEquals("Paper Moons", QueryCleaner.title("Paper Moons (feat. Mara Vale)"))
        assertEquals("Paper Moons", QueryCleaner.title("Paper Moons [Remastered 2011]"))
        assertEquals("Paper Moons", QueryCleaner.title("Paper Moons (Live at the Harbor) [Deluxe]"))
    }

    @Test
    fun `ハイフンの後のリマスターや版の注記を外す`() {
        assertEquals("Paper Moons", QueryCleaner.title("Paper Moons - 2011 Remaster"))
        assertEquals("Paper Moons", QueryCleaner.title("Paper Moons - Remastered"))
        assertEquals("Paper Moons", QueryCleaner.title("Paper Moons - Radio Edit"))
        assertEquals("Paper Moons", QueryCleaner.title("Paper Moons - Live"))
    }

    @Test
    fun `括弧の外のfeatを外す`() {
        assertEquals("Paper Moons", QueryCleaner.title("Paper Moons feat. Mara Vale"))
        assertEquals("Paper Moons", QueryCleaner.title("Paper Moons ft. Mara Vale"))
    }

    @Test
    fun `曲名そのものの一部のハイフンは残す`() {
        assertEquals("Paper Moons - Part Two", QueryCleaner.title("Paper Moons - Part Two"))
    }

    @Test
    fun `全部が括弧なら元の曲名のまま`() {
        assertEquals("(Interlude)", QueryCleaner.title("(Interlude)"))
    }

    @Test
    fun `アーティストは最初の1組にする`() {
        assertEquals("The Harbor Lights", QueryCleaner.artist("The Harbor Lights, Mara Vale"))
        assertEquals("The Harbor Lights", QueryCleaner.artist("The Harbor Lights & Mara Vale"))
        assertEquals("The Harbor Lights", QueryCleaner.artist("The Harbor Lights feat. Mara Vale"))
        assertEquals("The Harbor Lights", QueryCleaner.artist("The Harbor Lights"))
    }

    @Test
    fun `スラッシュや空白の無い記号ではアーティストを切らない`() {
        assertEquals("AB/CD", QueryCleaner.artist("AB/CD"))
        assertEquals("Salt&Tide", QueryCleaner.artist("Salt&Tide"))
    }

    @Test
    fun `曲名の先頭や途中の括弧は残し末尾の注記だけ外す`() {
        assertEquals("(Lost) Harbor Song", QueryCleaner.title("(Lost) Harbor Song"))
        assertEquals("Harbor (Night) Song", QueryCleaner.title("Harbor (Night) Song [Remastered]"))
        assertEquals("Paper Moons", QueryCleaner.title("Paper Moons（Live）【Deluxe】"))
    }

    @Test
    fun `ハイフンの入った注記や全角のダッシュも外す`() {
        assertEquals("Paper Moons", QueryCleaner.title("Paper Moons - Non-Stop Mix"))
        assertEquals("Paper Moons", QueryCleaner.title("Paper Moons – 2011 Re-Master"))
        assertEquals("Paper Moons", QueryCleaner.title("Paper Moons — Remastered"))
    }

    @Test
    fun `長さが分からなければアーティストを切った候補は作らない`() {
        assertEquals(
            listOf(TrackQuery("Paper Moons", "The Harbor Lights, Mara Vale", null, null)),
            QueryCleaner.variants(TrackQuery("Paper Moons (feat. Mara Vale)", "The Harbor Lights, Mara Vale", null, null)),
        )
    }

    @Test
    fun `探し直す候補は曲名を直したもの次にアーティストも直したもので元と同じものは除く`() {
        assertEquals(
            listOf(q("Paper Moons", "The Harbor Lights, Mara Vale"), q("Paper Moons", "The Harbor Lights")),
            QueryCleaner.variants(q("Paper Moons (feat. Mara Vale)", "The Harbor Lights, Mara Vale")),
        )
        assertEquals(listOf(q("Paper Moons", "The Harbor Lights")), QueryCleaner.variants(q("Paper Moons - Remastered", "The Harbor Lights")))
        assertEquals(listOf(q("Paper Moons", "The Harbor Lights")), QueryCleaner.variants(q("Paper Moons", "The Harbor Lights & Mara Vale")))
        assertEquals(emptyList<TrackQuery>(), QueryCleaner.variants(q("Paper Moons", "The Harbor Lights")))
    }
}
