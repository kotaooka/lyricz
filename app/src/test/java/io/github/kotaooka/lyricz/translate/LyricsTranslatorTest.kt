package io.github.kotaooka.lyricz.translate

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LyricsTranslatorTest {
    private class FakeDetector(
        private val perLine: (String) -> String? = { null },
        private val answer: (String) -> String,
    ) : LanguageDetector {
        val asked = mutableListOf<String>()
        val linesAsked = mutableListOf<String>()
        override suspend fun detect(text: String): String {
            asked += text
            return answer(text)
        }
        override suspend fun detectLine(text: String): String? {
            linesAsked += text
            return perLine(text)
        }
    }

    private class FakeEngine(
        private val supported: Set<String> = setOf("en", "ko", "ja", "fr", "es"),
        private val ready: Boolean = true,
        private val fail: Boolean = false,
    ) : TranslationEngine {
        val calls = mutableListOf<Triple<String, String, List<String>>>()
        override fun supports(tag: String) = tag in supported
        override suspend fun isReady(source: String, target: String) = ready
        override suspend fun translate(source: String, target: String, texts: List<String>): List<String> {
            if (fail) error("offline")
            calls += Triple(source, target, texts)
            return texts.map { "[$source>$target]$it" }
        }
    }

    private val english = FakeDetector { "en" }

    @Test
    fun `韓国語と英語が混ざった歌詞は行ごとにそれぞれの言語から訳す`() = runTest {
        val engine = FakeEngine()
        val outcome = LyricsTranslator(english, engine).translate(
            listOf("비가 내리는 밤에", "Neon lights are calling", "", "골목 끝에서"),
            target = "ja",
        ) {}
        assertEquals(
            TranslationOutcome.Done(listOf("[ko>ja]비가 내리는 밤에", "[en>ja]Neon lights are calling", "", "[ko>ja]골목 끝에서")),
            outcome,
        )
    }

    @Test
    fun `同じ言語の行はまとめて1回で訳す`() = runTest {
        val engine = FakeEngine()
        LyricsTranslator(english, engine).translate(listOf("비가", "Neon", "골목", "Rain"), target = "ja") {}
        assertEquals(
            listOf(Triple("ko", "ja", listOf("비가", "골목")), Triple("en", "ja", listOf("Neon", "Rain"))),
            engine.calls,
        )
    }

    @Test
    fun `ハングルの無い行の言語は全体をまとめて一度だけ判定する`() = runTest {
        val detector = FakeDetector { "fr" }
        LyricsTranslator(detector, FakeEngine()).translate(listOf("Je t'attends", "비가", "sous la pluie"), target = "ja") {}
        assertEquals(listOf("Je t'attends\nsous la pluie"), detector.asked)
    }

    @Test
    fun `訳の先と同じ言語の行には訳を付けない`() = runTest {
        val outcome = LyricsTranslator(english, FakeEngine()).translate(listOf("비가 내리는 밤에", "Neon lights"), target = "en") {}
        assertEquals(TranslationOutcome.Done(listOf("[ko>en]비가 내리는 밤에", "")), outcome)
    }

    @Test
    fun `かなを含む行は日本語として訳さない`() = runTest {
        val outcome = LyricsTranslator(english, FakeEngine()).translate(listOf("夜の街を走る", "Running tonight"), target = "ja") {}
        assertEquals(TranslationOutcome.Done(listOf("", "[en>ja]Running tonight")), outcome)
    }

    @Test
    fun `全部が訳の先の言語なら訳さない`() = runTest {
        val engine = FakeEngine()
        val outcome = LyricsTranslator(english, engine).translate(listOf("Neon lights", "Running tonight"), target = "en") {}
        assertEquals(TranslationOutcome.AlreadyInTarget, outcome)
        assertTrue(engine.calls.isEmpty())
    }

    @Test
    fun `言語が分からなければ訳せない`() = runTest {
        val outcome = LyricsTranslator(FakeDetector { "und" }, FakeEngine()).translate(listOf("la la la"), target = "ja") {}
        assertEquals(TranslationOutcome.Unsupported, outcome)
    }

    @Test
    fun `訳せない言語の行があっても訳せる行は訳す`() = runTest {
        val outcome = LyricsTranslator(FakeDetector { "sw" }, FakeEngine()).translate(listOf("Nakupenda", "비가"), target = "ja") {}
        assertEquals(TranslationOutcome.Done(listOf("", "[ko>ja]비가")), outcome)
    }

    @Test
    fun `モデルが無ければダウンロード中を知らせる`() = runTest {
        var downloading = false
        LyricsTranslator(english, FakeEngine(ready = false)).translate(listOf("Neon"), target = "ja") { downloading = true }
        assertTrue(downloading)
    }

    @Test
    fun `モデルがあればダウンロード中を知らせない`() = runTest {
        var downloading = false
        LyricsTranslator(english, FakeEngine()).translate(listOf("Neon"), target = "ja") { downloading = true }
        assertFalse(downloading)
    }

    @Test
    fun `訳の途中で失敗したら失敗を返す`() = runTest {
        val outcome = LyricsTranslator(english, FakeEngine(fail = true)).translate(listOf("Neon"), target = "ja") {}
        assertEquals(TranslationOutcome.Failed, outcome)
    }

    @Test
    fun `端末の言語が日本語なら日本語に訳す`() {
        assertEquals("ja", TranslationTarget.of(Locale.JAPAN))
    }

    @Test
    fun `端末の言語が日本語以外なら英語に訳す`() {
        assertEquals("en", TranslationTarget.of(Locale.US))
        assertEquals("en", TranslationTarget.of(Locale.KOREA))
    }

    @Test
    fun `日本語の歌詞に言語の分からない掛け声が混ざっても訳さない`() = runTest {
        val outcome = LyricsTranslator(FakeDetector { "und" }, FakeEngine()).translate(listOf("夜の街を走る", "la la la"), target = "ja") {}
        assertEquals(TranslationOutcome.AlreadyInTarget, outcome)
    }

    @Test
    fun `かなのある歌詞では漢字だけの行も日本語として訳さない`() = runTest {
        val engine = FakeEngine(supported = setOf("en", "zh", "ja"))
        val outcome = LyricsTranslator(FakeDetector { "zh" }, engine).translate(listOf("夜の街を走る", "永遠", "Running tonight"), target = "ja") {}
        assertEquals(TranslationOutcome.Done(listOf("", "", "[zh>ja]Running tonight")), outcome)
    }

    @Test
    fun `漢字だけの行は英語の行と分けて判定する`() = runTest {
        val detector = FakeDetector { if (it.any { c -> c in 'a'..'z' }) "en" else "zh" }
        val outcome = LyricsTranslator(detector, FakeEngine(supported = setOf("en", "zh", "ja"))).translate(listOf("我爱你", "Running tonight"), target = "ja") {}
        assertEquals(TranslationOutcome.Done(listOf("[zh>ja]我爱你", "[en>ja]Running tonight")), outcome)
        assertEquals(listOf("Running tonight", "我爱你"), detector.asked)
    }

    private val spanishLines = mapOf(
        "I will wait for you tonight" to "en",
        "te espero esta noche mi amor" to "es",
        "bailando bajo la luna" to "es",
    )

    @Test
    fun `英語とスペイン語が混ざった歌詞は行ごとに判定してそれぞれの言語から訳す`() = runTest {
        val detector = FakeDetector(perLine = { spanishLines[it] }) { "en" }
        val outcome = LyricsTranslator(detector, FakeEngine()).translate(
            listOf("I will wait for you tonight", "te espero esta noche mi amor", "Oh oh", "bailando bajo la luna"),
            target = "ja",
        ) {}
        assertEquals(
            TranslationOutcome.Done(
                listOf("[en>ja]I will wait for you tonight", "[es>ja]te espero esta noche mi amor", "[en>ja]Oh oh", "[es>ja]bailando bajo la luna"),
            ),
            outcome,
        )
    }

    @Test
    fun `3語に満たない行は1行ずつ判定せず全体の言語にする`() = runTest {
        val detector = FakeDetector(perLine = { "es" }) { "en" }
        LyricsTranslator(detector, FakeEngine()).translate(listOf("Oh oh", "Hola amor", "I will wait for you"), target = "ja") {}
        assertEquals(listOf("I will wait for you"), detector.linesAsked)
    }

    @Test
    fun `1行の判定が確かでない行は全体の言語から訳す`() = runTest {
        val detector = FakeDetector(perLine = { null }) { "fr" }
        val outcome = LyricsTranslator(detector, FakeEngine()).translate(listOf("je t'attends sous la pluie"), target = "ja") {}
        assertEquals(TranslationOutcome.Done(listOf("[fr>ja]je t'attends sous la pluie")), outcome)
    }

    @Test
    fun `訳の先と同じ言語の歌詞でも別の言語の行には訳を付ける`() = runTest {
        val detector = FakeDetector(perLine = { spanishLines[it] }) { "en" }
        val outcome = LyricsTranslator(detector, FakeEngine()).translate(
            listOf("I will wait for you tonight", "te espero esta noche mi amor", "bailando bajo la luna"),
            target = "en",
        ) {}
        assertEquals(TranslationOutcome.Done(listOf("", "[es>en]te espero esta noche mi amor", "[es>en]bailando bajo la luna")), outcome)
    }

    @Test
    fun `訳せない言語と1行で判定された行は全体の言語のままにする`() = runTest {
        val detector = FakeDetector(perLine = { "xx" }) { "en" }
        val outcome = LyricsTranslator(detector, FakeEngine()).translate(listOf("I will wait for you"), target = "ja") {}
        assertEquals(TranslationOutcome.Done(listOf("[en>ja]I will wait for you")), outcome)
    }

    @Test
    fun `1行だけ別の言語と判定された行は全体の言語のままにする`() = runTest {
        val detector = FakeDetector(perLine = { if (it.startsWith("Ooh")) "fr" else "en" }) { "en" }
        val outcome = LyricsTranslator(detector, FakeEngine()).translate(
            listOf("I will wait for you tonight", "Ooh la la la", "running through the rain"),
            target = "en",
        ) {}
        assertEquals(TranslationOutcome.AlreadyInTarget, outcome)
    }
}
