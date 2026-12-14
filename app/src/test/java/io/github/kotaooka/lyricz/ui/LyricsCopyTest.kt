package io.github.kotaooka.lyricz.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsCopyTest {
    @Test
    fun `1行だけなら歌詞の行をそのまま返す`() {
        assertEquals("Second-day curry", LyricsCopy.line("Second-day curry", null))
    }

    @Test
    fun `訳があれば次の行に訳を付ける`() {
        assertEquals("Second-day curry\n2日目のカレー", LyricsCopy.line("Second-day curry", "2日目のカレー"))
    }

    @Test
    fun `空の訳は付けない`() {
        assertEquals("Oh oh, buffering", LyricsCopy.line("Oh oh, buffering", ""))
    }

    @Test
    fun `空の行はコピーしない`() {
        assertNull(LyricsCopy.line("  ", "訳"))
    }

    @Test
    fun `全文は行を改行でつなぎ空の行も残す`() {
        assertEquals(
            "you got better overnight\n\nevery spoon is love at first bite",
            LyricsCopy.all(listOf("you got better overnight", "", "every spoon is love at first bite"), null),
        )
    }

    @Test
    fun `全文に訳があれば各行の下に訳を入れ前後の空の行を落とす`() {
        assertEquals(
            "Second-day curry\n2日目のカレー\n\n로딩은 멈추지 않아\nLoading does not stop",
            LyricsCopy.all(
                listOf("", "Second-day curry", "", "로딩은 멈추지 않아", ""),
                listOf("", "2日目のカレー", "", "Loading does not stop", ""),
            ),
        )
    }
}
