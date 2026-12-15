package io.github.kotaooka.lyricz.lyrics

import io.github.kotaooka.lyricz.translate.HangulRomanizer

object Romanized {
    private val word = Regex("""[\p{IsLatin}']+""")
    private val asian = Regex("""[\p{IsHangul}\p{IsHiragana}\p{IsKatakana}\p{IsHan}]""")
    private val kana = Regex("""[\p{IsHiragana}\p{IsKatakana}]""")
    private val koreanVowel = Regex("eo|eu")
    private val japaneseWord = Regex(
        """(?:(?:kk|ss|tt|pp|[tc]ch|ssh|[kgnhbpmrj]y|sh|ch|ts|[kgsztdnhfbpmrywj])?[aiueoāīūēō]|n(?![aiueoy]))+""",
    )

    fun suspected(lyrics: Lyrics): Boolean {
        val text = latinText(lyrics) ?: return false
        val words = words(text)
        if (words.size < MIN_WORDS) return false
        val korean = koreanShare(words) >= SUSPECT_KOREAN && share(words) { "eo" in it } >= SUSPECT_KOREAN_EO
        return korean || japaneseLines(text) >= SUSPECT_LINES
    }

    private fun japaneseLines(text: String): Double {
        val lines = text.lines().map(::words).filter { it.size >= 3 }
        return if (lines.isEmpty()) 0.0 else lines.count { japaneseShare(it) >= SAME_JAPANESE }.toDouble() / lines.size
    }

    fun canReplace(lyrics: Lyrics, original: Lyrics): Boolean =
        (lyrics !is Lyrics.Synced || original is Lyrics.Synced) && isRomanizationOf(lyrics, original)

    fun isRomanizationOf(lyrics: Lyrics, original: Lyrics): Boolean {
        val words = latinText(lyrics)?.let(::words) ?: return false
        val source = text(original) ?: return false
        if (words.size < MIN_WORDS) return false
        if (HangulRomanizer.hasHangul(source)) {
            val sung = koreanWords(source)
            val same = sung.count { it in words }
            return same >= MIN_SAME_WORDS && same >= sung.size * SAME_KOREAN
        }
        if (!kana.containsMatchIn(source)) return false
        val added = words - words(source)
        return added.size >= MIN_WORDS && japaneseShare(added) >= SAME_JAPANESE
    }

    private fun koreanWords(source: String): Set<String> =
        source.split(Regex("""\s+""")).filter(HangulRomanizer::hasHangul)
            .flatMap { words(HangulRomanizer.romanize(it)) }.filter { it.length >= 3 }.toSet() - words(source)

    private fun koreanShare(words: Set<String>) = share(words) { koreanVowel.containsMatchIn(it) }

    private fun japaneseShare(words: Set<String>) = share(words) { japaneseWord.matches(it) }

    private fun share(words: Set<String>, test: (String) -> Boolean) =
        if (words.isEmpty()) 0.0 else words.count(test).toDouble() / words.size

    private fun words(text: String): Set<String> =
        word.findAll(text.lowercase()).map { it.value.replace("'", "") }.filter { it.isNotEmpty() }.toSet()

    private fun latinText(lyrics: Lyrics): String? = text(lyrics)?.takeIf { !asian.containsMatchIn(it) }

    private fun text(lyrics: Lyrics): String? = when (lyrics) {
        is Lyrics.Synced -> lyrics.lines.joinToString("\n") { it.text }
        is Lyrics.Plain -> lyrics.lines.joinToString("\n")
        Lyrics.Instrumental -> null
    }

    private const val MIN_WORDS = 6
    private const val SUSPECT_KOREAN = 0.12
    private const val SUSPECT_KOREAN_EO = 0.04
    private const val SUSPECT_LINES = 0.3
    private const val MIN_SAME_WORDS = 4
    private const val SAME_KOREAN = 0.3
    private const val SAME_JAPANESE = 0.8
}
