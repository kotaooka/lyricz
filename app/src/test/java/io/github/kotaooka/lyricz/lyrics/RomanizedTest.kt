package io.github.kotaooka.lyricz.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class RomanizedTest {
    private fun plain(vararg lines: String) = Lyrics.Plain(lines.toList())

    private val korean = plain("냉장고에 카레가 있어", "어제보다 오늘 더 맛있어", "oh baby one more spoon", "너는 나의 저녁이야", "그릇은 내가 씻을게")
    private val koreanLatin = plain("naengjanggoe karega isseo", "eojeboda oneul deo masisseo", "oh baby one more spoon", "neoneun naui jeonyeogiya", "geureuseun naega ssiseulge")
    private val japanese = plain("冷蔵庫にカレーがある", "昨日より今日がおいしい", "oh baby one more spoon", "きみはぼくの晩ごはん", "お皿はあとで洗うから")
    private val japaneseLatin = plain("reizouko ni karee ga aru", "kinou yori kyou ga oishii", "oh baby one more spoon", "kimi wa boku no bangohan", "osara wa ato de arau kara")
    private val english = plain("There is curry in the fridge", "It tastes better than yesterday", "oh baby one more spoon", "You are the dinner that I want", "I will wash the dishes later")
    private val spanish = plain("Hay curry en la nevera", "Sabe mejor que ayer", "oh baby one more spoon", "Eres la cena que quiero", "Luego lavo los platos")

    @Test
    fun `ハングルとかなの歌詞をローマ字に直したものを見分ける`() {
        assertEquals(true, Romanized.isRomanizationOf(koreanLatin, korean))
        assertEquals(true, Romanized.isRomanizationOf(japaneseLatin, japanese))
    }

    @Test
    fun `英語やスペイン語の歌詞は訳や別の言語の版があってもローマ字とみなさない`() {
        for (latin in listOf(english, spanish)) for (original in listOf(korean, japanese)) {
            assertEquals(false, Romanized.isRomanizationOf(latin, original))
        }
    }

    @Test
    fun `原文の文字を含む歌詞や英字だけの歌詞どうしは比べない`() {
        assertEquals(false, Romanized.isRomanizationOf(korean, korean))
        assertEquals(false, Romanized.isRomanizationOf(koreanLatin, english))
        assertEquals(false, Romanized.isRomanizationOf(koreanLatin, japanese))
        assertEquals(false, Romanized.isRomanizationOf(Lyrics.Instrumental, korean))
    }

    @Test
    fun `原文が無くてもローマ字らしい歌詞だけを疑う`() {
        assertEquals(listOf(true, true), listOf(koreanLatin, japaneseLatin).map(Romanized::suspected))
        assertEquals(List(4) { false }, listOf(english, spanish, korean, japanese).map(Romanized::suspected))
        assertEquals(false, Romanized.suspected(Lyrics.Instrumental))
    }
}
