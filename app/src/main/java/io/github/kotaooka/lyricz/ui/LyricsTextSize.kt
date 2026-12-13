package io.github.kotaooka.lyricz.ui

import androidx.compose.runtime.staticCompositionLocalOf

enum class LyricsTextSize(val key: String, val scale: Float) {
    Small("small", 0.85f),
    Standard("standard", 1f),
    Large("large", 1.2f),
    Huge("huge", 1.4f);

    companion object {
        fun of(key: String?): LyricsTextSize = entries.firstOrNull { it.key == key } ?: Standard
    }
}

val LocalLyricsTextSize = staticCompositionLocalOf { LyricsTextSize.Standard }

val LocalRomanize = staticCompositionLocalOf { true }
