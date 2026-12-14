package io.github.kotaooka.lyricz.overlay

import io.github.kotaooka.lyricz.lyrics.LyricLine
import io.github.kotaooka.lyricz.lyrics.LyricsResult
import io.github.kotaooka.lyricz.nowplaying.NowPlaying
import io.github.kotaooka.lyricz.ui.Content
import io.github.kotaooka.lyricz.ui.LyricsUiState
import io.github.kotaooka.lyricz.ui.Screen
import io.github.kotaooka.lyricz.ui.Translation
import org.junit.Assert.assertEquals
import org.junit.Test

class FloatingViewTest {
    private val track = NowPlaying("com.qobuz.music", "Paper Moons Over Lisbon", "The Harbor Lights", null, 214_000, 0, 0, 1f, true)
    private val lines = listOf(LyricLine(1_000, "I folded every letter"), LyricLine(5_000, ""), LyricLine(9_000, "Paper moons over Lisbon"))
    private fun state(content: Content, translation: Translation = Translation.Off) =
        LyricsUiState(screen = Screen.Track, track = track, content = content, translation = translation)

    @Test
    fun `今の行と訳と次の行を出す`() {
        val shown = Translation.Shown(listOf("手紙を全部折りたたんだ", "", "リスボンの上の紙の月"))
        assertEquals(
            FloatingView.Lines("I folded every letter", "手紙を全部折りたたんだ", "♪"),
            floatingView(state(Content.Synced(lines), shown), 0),
        )
        assertEquals(FloatingView.Lines("Paper moons over Lisbon", "リスボンの上の紙の月", null), floatingView(state(Content.Synced(lines), shown), 2))
    }

    @Test
    fun `最初の行の前は次の行だけを出し空の行は音符にする`() {
        assertEquals(FloatingView.Lines(null, null, "I folded every letter"), floatingView(state(Content.Synced(lines)), -1))
        assertEquals(FloatingView.Lines("♪", null, "Paper moons over Lisbon"), floatingView(state(Content.Synced(lines)), 1))
    }

    @Test
    fun `時刻つきの歌詞が無いときはその旨を出す`() {
        assertEquals(FloatingView.Message(FloatingView.Kind.NoTiming), floatingView(state(Content.Plain(listOf("a"))), 0))
        assertEquals(FloatingView.Message(FloatingView.Kind.Loading), floatingView(state(Content.Loading), 0))
        assertEquals(FloatingView.Message(FloatingView.Kind.Loading), floatingView(state(Content.None), 0))
        assertEquals(FloatingView.Message(FloatingView.Kind.NotFound), floatingView(state(Content.NotFound), 0))
        assertEquals(FloatingView.Message(FloatingView.Kind.Instrumental), floatingView(state(Content.Instrumental), 0))
        assertEquals(FloatingView.Message(FloatingView.Kind.Failed), floatingView(state(Content.Failed(LyricsResult.Failed.Reason.Network)), 0))
    }

    @Test
    fun `何も再生していないときと許可が無いときは待っていると出す`() {
        assertEquals(FloatingView.Message(FloatingView.Kind.Idle), floatingView(LyricsUiState(screen = Screen.Idle), 0))
        assertEquals(FloatingView.Message(FloatingView.Kind.Idle), floatingView(LyricsUiState(screen = Screen.NeedsAccess), 0))
    }
}
