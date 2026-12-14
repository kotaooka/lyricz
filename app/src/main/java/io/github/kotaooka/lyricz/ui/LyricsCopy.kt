package io.github.kotaooka.lyricz.ui

object LyricsCopy {
    fun line(text: String, translation: String?): String? {
        if (text.isBlank()) return null
        return if (translation.isNullOrBlank()) text.trim() else "${text.trim()}\n${translation.trim()}"
    }

    fun all(texts: List<String>, translations: List<String>?): String =
        texts.mapIndexed { i, text -> line(text, translations?.getOrNull(i)).orEmpty() }
            .joinToString("\n")
            .trim('\n')
}
