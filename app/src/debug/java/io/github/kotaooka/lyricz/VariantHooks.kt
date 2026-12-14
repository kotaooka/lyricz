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
            DemoSong.SPANISH_TITLE -> LyricsResult.Found(Lyrics.Synced(DemoSong.spanishLines))
            else -> real.fetch(query)
        }
    }

    fun lyricsSearch(real: LyricsSearch): LyricsSearch = LyricsSearch { text ->
        if (text.contains("curry", ignoreCase = true) || text.contains("leftovers", ignoreCase = true) || text.contains("dishes", ignoreCase = true)) {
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
    const val TITLE = "Second-Day Curry"
    const val PLAIN_TITLE = "Second Helpings"
    const val MISSING_TITLE = "Unwashed Dishes"
    const val MIXED_TITLE = "One Bar of Signal"
    const val SPANISH_TITLE = "Microwave Serenade"
    val TITLES = listOf(TITLE, PLAIN_TITLE, MIXED_TITLE, SPANISH_TITLE, MISSING_TITLE)
    const val ARTIST = "The Leftovers"
    const val ALBUM = "Second Helpings"
    const val DURATION_MS = 214_000L

    val lines = listOf(
        LyricLine(41_000, "I met you on a Sunday, you were way too hot to taste"),
        LyricLine(46_000, "so I put you in the fridge and said I'll see you later, babe"),
        LyricLine(51_000, "I dreamed about you all night long in your plastic little case"),
        LyricLine(56_000, "and Monday morning, darling, you had finally found your taste"),
        LyricLine(61_000, "Second-day curry"),
        LyricLine(65_000, "you got better overnight"),
        LyricLine(69_000, "Second-day curry"),
        LyricLine(73_000, "every spoon is love at first bite"),
        LyricLine(79_000, "My roommate says you're only food, he doesn't understand"),
        LyricLine(84_000, "we've been through so much together, from the pot into the pan"),
        LyricLine(90_000, "So if you're running low tonight, I'll add a little rice"),
        LyricLine(95_000, "you're the only one I'd ever reheat twice"),
    )

    val mixedLines = listOf(
        LyricLine(41_000, "와이파이 비밀번호 알려줘"),
        LyricLine(46_000, "Every bar is calling out your name"),
        LyricLine(51_000, "편의점 앞에서 기다릴게"),
        LyricLine(56_000, "Don't you let the signal fade away"),
        LyricLine(61_000, "Oh oh, buffering"),
        LyricLine(65_000, "로딩은 멈추지 않아"),
        LyricLine(69_000, "Running through the lag tonight"),
        LyricLine(73_000, "이 영상이 끝날 때까지"),
    )

    val spanishLines = listOf(
        LyricLine(41_000, "I'm standing in the kitchen at a quarter to three"),
        LyricLine(46_000, "la cena está fría y me espera a mí"),
        LyricLine(51_000, "the microwave is humming like it's singing just for me"),
        LyricLine(56_000, "noventa segundos y vuelvo a vivir"),
        LyricLine(61_000, "Oh oh"),
        LyricLine(65_000, "baila conmigo, plato de ayer"),
        LyricLine(69_000, "nobody cooks the way the leftovers do"),
        LyricLine(73_000, "mañana te quiero otra vez"),
    )
}
