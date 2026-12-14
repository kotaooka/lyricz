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

    @Test
    fun `曲名がラテン文字でアーティストにラテン文字が無ければ最後に曲名だけで探す`() {
        assertEquals(
            listOf(q("Paper Moons", "ハーバー・ライツ"), q("Paper Moons", "")),
            QueryCleaner.variants(q("Paper Moons (Christmas Song)", "ハーバー・ライツ")),
        )
        assertEquals(listOf(q("Paper Moons", "")), QueryCleaner.variants(q("Paper Moons", "하버 라이츠")))
    }

    @Test
    fun `曲名だけで探すのは長さが分かり曲名にラテン文字があるときだけ`() {
        assertEquals(emptyList<TrackQuery>(), QueryCleaner.variants(q("紙の月", "ハーバー・ライツ")))
        assertEquals(emptyList<TrackQuery>(), QueryCleaner.variants(TrackQuery("Paper Moons", "ハーバー・ライツ", null, null)))
        assertEquals(emptyList<TrackQuery>(), QueryCleaner.variants(q("Paper Moons", "Harbor ライツ")))
        assertEquals(emptyList<TrackQuery>(), QueryCleaner.variants(TrackQuery("Paper Moons", "ハーバー・ライツ", null, 0)))
        assertEquals(emptyList<TrackQuery>(), QueryCleaner.variants(q("Paper Moons", "")))
    }

    @Test
    fun `主なアーティストにラテン文字が無ければ共演の名前がラテン文字でも曲名だけで探す`() {
        assertEquals(
            listOf(q("Paper Moons", "ハーバー・ライツ"), q("Paper Moons", "")),
            QueryCleaner.variants(q("Paper Moons", "ハーバー・ライツ & Mara Vale")),
        )
        assertEquals("Paper Moons", QueryCleaner.searchText("Paper Moons", "ハーバー・ライツ & Mara Vale"))
    }

    @Test
    fun `検索欄にはアーティストの文字が曲名と違えば曲名だけを入れる`() {
        assertEquals("Paper Moons The Harbor Lights", QueryCleaner.searchText("Paper Moons - 2011 Remaster", "The Harbor Lights"))
        assertEquals("Paper Moons", QueryCleaner.searchText("Paper Moons (Christmas Song)", "ハーバー・ライツ"))
        assertEquals("紙の月 ハーバー・ライツ", QueryCleaner.searchText("紙の月", "ハーバー・ライツ"))
    }
}
