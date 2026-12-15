package io.github.kotaooka.lyricz.lyrics

import io.github.kotaooka.lyricz.translate.HangulRomanizer

object Romanized {
    private val word = Regex("""[\p{IsLatin}']+""")
    private val asian = Regex("""[\p{IsHangul}\p{IsHiragana}\p{IsKatakana}\p{IsHan}]""")
    private val kana = Regex("""[\p{IsHiragana}\p{IsKatakana}]""")
    private val koreanVowel = Regex("eo|eu")
    private val japaneseWord = Regex(
        """(?:(?:kk|ss|tt|pp|tch|ssh|[kgnhbpmr]y|sh|ch|ts|[kgsztdnhfbpmrywj])?[aiueoāīūēō]|n(?![aiueoy]))+""",
    )

    fun suspected(lyrics: Lyrics): Boolean {
        val text = latinText(lyrics) ?: return false
        val words = words(text)
        return words.size >= MIN_WORDS && (koreanShare(words) >= SUSPECT_KOREAN || japaneseShare(words) >= SUSPECT_JAPANESE)
    }

    fun isRomanizationOf(lyrics: Lyrics, original: Lyrics): Boolean {
        val words = latinText(lyrics)?.let(::words) ?: return false
        val source = text(original) ?: return false
        if (words.size < MIN_WORDS) return false
        if (HangulRomanizer.hasHangul(source)) return koreanOverlap(words, source) >= SAME_KOREAN
        if (!kana.containsMatchIn(source)) return false
        val added = words - words(source)
        return added.size >= MIN_WORDS && japaneseShare(added) >= SAME_JAPANESE
    }

    internal fun koreanOverlap(words: Set<String>, source: String): Double {
        val sung = source.split(Regex("""\s+""")).filter(HangulRomanizer::hasHangul)
            .flatMap { words(HangulRomanizer.romanize(it)) }.toSet()
        return if (sung.isEmpty()) 0.0 else sung.count { it in words }.toDouble() / sung.size
    }

    internal fun koreanShare(words: Set<String>) = share(words) { koreanVowel.containsMatchIn(it) }

    internal fun japaneseShare(words: Set<String>) = share(words) { japaneseWord.matches(it) }

    private fun share(words: Set<String>, test: (String) -> Boolean) =
        if (words.isEmpty()) 0.0 else words.count(test).toDouble() / words.size

    internal fun words(text: String): Set<String> =
        word.findAll(text.lowercase()).map { it.value.replace("'", "") }.filter { it.isNotEmpty() }.toSet()

    private fun latinText(lyrics: Lyrics): String? = text(lyrics)?.takeIf { !asian.containsMatchIn(it) }

    private fun text(lyrics: Lyrics): String? = when (lyrics) {
        is Lyrics.Synced -> lyrics.lines.joinToString("\n") { it.text }
        is Lyrics.Plain -> lyrics.lines.joinToString("\n")
        Lyrics.Instrumental -> null
    }

    private const val MIN_WORDS = 6
    private const val SUSPECT_KOREAN = 0.12
    private const val SUSPECT_JAPANESE = 0.7
    private const val SAME_KOREAN = 0.3
    private const val SAME_JAPANESE = 0.8
}
