package io.github.kotaooka.lyricz.settings

import io.github.kotaooka.lyricz.lyrics.LyricLine
import io.github.kotaooka.lyricz.lyrics.Lyrics
import io.github.kotaooka.lyricz.lyrics.Saved
import io.github.kotaooka.lyricz.lyrics.TrackQuery
import io.github.kotaooka.lyricz.ui.LyricsTextSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val tracks = listOf(
        TrackQuery("Paper Moons Over Lisbon", "The Harbor Lights", "Low Tide Letters", 214_000) to
            Saved(Lyrics.Synced(listOf(LyricLine(41_000, "I folded every letter"))), 10, chosen = true, offsetMs = -500),
        TrackQuery("Unwritten Harbor", "The Harbor Lights", null, null) to Saved(Lyrics.Plain(listOf("a", "", "b")), 11),
        TrackQuery("Low Tide", "The Harbor Lights", null, 100_000) to Saved(Lyrics.Instrumental, 12),
        TrackQuery("Neon Rain Signal", "The Harbor Lights", null, 200_000) to Saved(null, 13),
    )
    private val settings = BackupSettings(
        keepScreenOn = false,
        translateByDefault = true,
        autoUpdateCheck = false,
        textSize = LyricsTextSize.Huge,
        romanize = false,
        seekBlocked = setOf("com.qobuz.music"),
        tileOpensFloating = true,
        floatOnLeave = true,
    )

    @Test
    fun `書き出して読み戻すと同じになる`() {
        val backup = Backup(settings, tracks)
        assertEquals(backup, Backup.decode(backup.encode(exportedAtMs = 99)))
    }

    @Test
    fun `書き出したファイルには形式の名前と版番号が入る`() {
        val text = Backup(settings, tracks).encode(exportedAtMs = 99)
        assertTrue(text.contains("\"format\":\"lyricz-backup\""))
        assertTrue(text.contains("\"version\":1"))
    }

    @Test
    fun `知らない項目は読み飛ばし、無い項目は既定の値にする`() {
        val text = """{"format":"lyricz-backup","version":1,"future":true,"settings":{"keepScreenOn":false},"tracks":[{"title":"Low Tide","artist":"The Harbor Lights","kind":"plain","lines":["x"],"savedAtMs":3,"extra":1}]}"""
        assertEquals(
            Backup(BackupSettings(keepScreenOn = false), listOf(TrackQuery("Low Tide", "The Harbor Lights", null, null) to Saved(Lyrics.Plain(listOf("x")), 3))),
            Backup.decode(text),
        )
    }

    @Test(expected = BackupError.NotBackup::class)
    fun `別の形式のファイルは読まない`() {
        Backup.decode("""{"name":"something else"}""")
    }

    @Test
    fun `形式の名前や版番号の型が違うファイルは読まない`() {
        listOf(
            """{"format":{},"version":1}""",
            """{"format":[1],"version":1}""",
            """{"format":"lyricz-backup","version":{}}""",
            """{"format":"lyricz-backup","version":1,"tracks":{}}""",
            "[]",
        ).forEach { text ->
            try {
                Backup.decode(text)
                throw AssertionError(text)
            } catch (e: BackupError.NotBackup) {
            }
        }
    }

    @Test(expected = BackupError.NotBackup::class)
    fun `JSON でないファイルは読まない`() {
        Backup.decode("not json")
    }

    @Test(expected = BackupError.TooNew::class)
    fun `新しい版の形式は読まない`() {
        Backup.decode("""{"format":"lyricz-backup","version":2,"tracks":[]}""")
    }

    @Test
    fun `時刻と行の数が合わない曲は読み込まず時刻は順に並べる`() {
        val text = Backup(BackupSettings(), listOf(
            TrackQuery("A", "B", null, 1_000) to Saved(Lyrics.Synced(listOf(LyricLine(2_000, "two"), LyricLine(1_000, "one"))), 1),
        )).encode(0)
        val shuffled = text.replace("[2000,1000]", "[2000,1000]")
        val broken = Backup.decode(text.replace("\"times\":[2000,1000]", "\"times\":[2000]"))
        assertEquals(0, broken.tracks.size)
        val sorted = Backup.decode(shuffled)
        assertEquals(Lyrics.Synced(listOf(LyricLine(1_000, "one"), LyricLine(2_000, "two"))), sorted.tracks.single().second.lyrics)
    }

    @Test
    fun `読み込みではこの端末で覚えたシークできないアプリを消さず足し合わせる`() {
        assertEquals(setOf("a", "b"), BackupSettings(seekBlocked = setOf("b")).mergedSeekBlocked(setOf("a")))
    }
}
