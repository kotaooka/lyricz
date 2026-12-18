package io.github.kotaooka.lyricz.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcParserTest {

    @Test
    fun `分と秒と百分の一秒の時刻をミリ秒にする`() {
        val lines = LrcParser.parse("[01:02.34]Paper moons over Lisbon")
        assertEquals(listOf(LyricLine(62_340, "Paper moons over Lisbon")), lines)
    }

    @Test
    fun `小数の無い時刻と千分の一秒の時刻も読む`() {
        val lines = LrcParser.parse("[00:05]first\n[00:07.125]second")
        assertEquals(listOf(LyricLine(5_000, "first"), LyricLine(7_125, "second")), lines)
    }

    @Test
    fun `一行に複数の時刻があれば同じ文の行をそれぞれ作り時刻順に並べる`() {
        val lines = LrcParser.parse("[00:30.00][00:10.00]the tide is low\n[00:20.00]middle")
        assertEquals(
            listOf(
                LyricLine(10_000, "the tide is low"),
                LyricLine(20_000, "middle"),
                LyricLine(30_000, "the tide is low"),
            ),
            lines,
        )
    }

    @Test
    fun `曲の情報のタグと時刻の無い行は飛ばす`() {
        val text = "[ar:The Harbor Lights]\n[ti:Paper Moons]\n[length:03:34]\nno time here\n[00:01.00]sung"
        assertEquals(listOf(LyricLine(1_000, "sung")), LrcParser.parse(text))
    }

    @Test
    fun `文の無い時刻は間奏の空行として残し前後の空白を取る`() {
        val lines = LrcParser.parse("[00:01.00]  hello  \r\n[00:04.00]")
        assertEquals(listOf(LyricLine(1_000, "hello"), LyricLine(4_000, "")), lines)
    }

    @Test
    fun `空の文字列からは何も作らない`() {
        assertEquals(emptyList<LyricLine>(), LrcParser.parse(""))
    }

    @Test
    fun `時刻の間の空白や先頭のBOMや1桁の秒や4桁以上の小数も読む`() {
        assertEquals(
            listOf(LyricLine(1_000, "folded"), LyricLine(5_000, "folded"), LyricLine(5_100, "single"), LyricLine(7_123, "long"), LyricLine(9_000, "bom")),
            LrcParser.parse("[00:01.00] [00:05.00]folded\n[0:5.10]single\n[00:07.1234]long").plus(LrcParser.parse("\uFEFF[00:09.00]bom")).sortedBy { it.timeMs },
        )
    }
}
