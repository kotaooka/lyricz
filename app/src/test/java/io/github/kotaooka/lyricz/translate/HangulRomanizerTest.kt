package io.github.kotaooka.lyricz.translate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HangulRomanizerTest {
    private fun check(vararg pairs: Pair<String, String>) = pairs.forEach { (hangul, roman) ->
        assertEquals(hangul, roman, HangulRomanizer.romanize(hangul))
    }

    @Test
    fun `子音と母音をそのまま写す`() = check(
        "구미" to "gumi", "영동" to "yeongdong", "서울" to "seoul", "부산" to "busan",
        "옥천" to "okcheon", "합덕" to "hapdeok", "호법" to "hobeop",
        "월곶" to "wolgot", "벚꽃" to "beotkkot", "한밭" to "hanbat",
        "압구정" to "apgujeong", "낙동강" to "nakdonggang", "샛별" to "saetbyeol", "팔당" to "paldang", "울산" to "ulsan",
    )

    @Test
    fun `パッチムは次の母音に移す`() = check("백암" to "baegam", "넋이" to "neoksi", "읽어" to "ilgeo", "앉아" to "anja", "영어" to "yeongeo")

    @Test
    fun `鼻音化と流音化を写す`() = check("백마" to "baengma", "종로" to "jongno", "왕십리" to "wangsimni", "별내" to "byeollae", "신라" to "silla")

    @Test
    fun `口蓋音化を写す`() = check("해돋이" to "haedoji", "같이" to "gachi")

    @Test
    fun `ㅎの激音化と脱落を写す`() = check("좋고" to "joko", "놓다" to "nota", "잡혀" to "japyeo", "낳지" to "nachi", "좋아" to "joa", "않아" to "ana", "싫어" to "sireo", "축하해" to "chukahae")

    @Test
    fun `ㅎの後のㅅとㄺの後のㄱと激音化の後のㅣを発音どおりに書く`() = check(
        "좋소" to "joso", "않소" to "anso", "읽고" to "ilgo", "맑게" to "malge", "닫히다" to "dachida", "굳히다" to "guchida",
    )

    @Test
    fun `空白で区切った語の間では音を変えずハングル以外はそのまま残す`() {
        assertEquals("changmun yeolji ma", HangulRomanizer.romanize("창문 열지 마"))
        assertEquals("(bamhaneuriya) oh-la-la, think it over", HangulRomanizer.romanize("(밤하늘이야) oh-la-la, think it over"))
        assertEquals("saranghae ㅋㅋ", HangulRomanizer.romanize("사랑해 ㅋㅋ"))
    }

    @Test
    fun `ハングルの音節を含む行だけを対象にする`() {
        assertTrue(HangulRomanizer.hasHangul("Run it back 밤하늘이야"))
        assertFalse(HangulRomanizer.hasHangul("Paper moons over Lisbon"))
        assertFalse(HangulRomanizer.hasHangul("ㅋㅋㅋ"))
    }

    @Test
    fun `ㄵの後のㅎはㅊにする`() = check("앉히다" to "anchida")
}
