package io.github.kotaooka.lyricz

import io.github.kotaooka.lyricz.lyrics.LyricsSearch
import io.github.kotaooka.lyricz.lyrics.LyricsSource

object VariantHooks {
    fun lyricsSource(real: LyricsSource): LyricsSource = real
    fun lyricsSearch(real: LyricsSearch): LyricsSearch = real
}
