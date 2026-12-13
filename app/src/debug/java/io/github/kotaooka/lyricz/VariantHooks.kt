package io.github.kotaooka.lyricz

import io.github.kotaooka.lyricz.lyrics.LyricLine
import io.github.kotaooka.lyricz.lyrics.Lyrics
import io.github.kotaooka.lyricz.lyrics.LyricsResult
import io.github.kotaooka.lyricz.lyrics.LyricsSource
import io.github.kotaooka.lyricz.lyrics.Candidate
import io.github.kotaooka.lyricz.lyrics.LyricsSearch
import io.github.kotaooka.lyricz.lyrics.SearchResult

object VariantHooks {
    fun lyricsSource(real: LyricsSource): LyricsSource = LyricsSource { query ->
        when (query.title) {
            DemoSong.TITLE -> LyricsResult.Found(Lyrics.Synced(DemoSong.lines))
            DemoSong.PLAIN_TITLE -> LyricsResult.Found(Lyrics.Plain(DemoSong.lines.map { it.text }))
            DemoSong.MISSING_TITLE -> LyricsResult.NotFound
            DemoSong.MIXED_TITLE -> LyricsResult.Found(Lyrics.Synced(DemoSong.mixedLines))
            else -> real.fetch(query)
        }
    }

    fun lyricsSearch(real: LyricsSearch): LyricsSearch = LyricsSearch { text ->
        if (text.contains("harbor", ignoreCase = true) || text.contains("paper", ignoreCase = true) || text.contains("unwritten", ignoreCase = true)) {
            SearchResult.Found(
                listOf(
                    Candidate(1, DemoSong.TITLE, DemoSong.ARTIST, DemoSong.ALBUM, DemoSong.DURATION_MS, Lyrics.Synced(DemoSong.lines)),
                    Candidate(2, DemoSong.TITLE + " (Live)", DemoSong.ARTIST, null, 241_000, Lyrics.Plain(DemoSong.lines.map { it.text })),
                    Candidate(3, DemoSong.MIXED_TITLE, DemoSong.ARTIST, DemoSong.ALBUM, DemoSong.DURATION_MS, Lyrics.Synced(DemoSong.mixedLines)),
                ),
            )
        } else {
            real.search(text)
        }
    }
}

object DemoSong {
    const val TITLE = "Paper Moons Over Lisbon"
    const val PLAIN_TITLE = "Low Tide Letters"
    const val MISSING_TITLE = "Unwritten Harbor"
    const val MIXED_TITLE = "Neon Rain Signal"
    val TITLES = listOf(TITLE, PLAIN_TITLE, MIXED_TITLE, MISSING_TITLE)
    const val ARTIST = "The Harbor Lights"
    const val ALBUM = "Low Tide Letters"
    const val DURATION_MS = 214_000L

    val lines = listOf(
        LyricLine(41_000, "I folded every letter that you never sent"),
        LyricLine(46_000, "and floated them like boats along the railway bend"),
        LyricLine(51_000, "The tram bell rang for no one at a quarter past two"),
        LyricLine(56_000, "and every window on the hill was keeping watch for you"),
        LyricLine(61_000, "Paper moons over Lisbon"),
        LyricLine(65_000, "hanging on a thread of blue"),
        LyricLine(69_000, "I would cut them down tomorrow"),
        LyricLine(73_000, "if they didn't look like you"),
        LyricLine(79_000, "The harbor keeps the secrets that the sailors bring"),
        LyricLine(84_000, "I keep a little salt for every song you used to sing"),
        LyricLine(90_000, "So if you're coming back, then come back slow"),
        LyricLine(95_000, "the tide is low, the tide is low"),
    )

    val mixedLines = listOf(
        LyricLine(41_000, "비가 내리는 밤에 너를 불러"),
        LyricLine(46_000, "Neon lights are calling out your name"),
        LyricLine(51_000, "골목 끝에서 기다릴게"),
        LyricLine(56_000, "Don't you let the signal fade away"),
        LyricLine(61_000, "Oh oh, yeah"),
        LyricLine(65_000, "우린 멈추지 않아"),
        LyricLine(69_000, "Running through the rain tonight"),
        LyricLine(73_000, "이 노래가 끝날 때까지"),
    )
}
