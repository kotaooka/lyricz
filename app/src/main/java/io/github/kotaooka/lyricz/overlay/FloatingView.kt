package io.github.kotaooka.lyricz.overlay

import io.github.kotaooka.lyricz.ui.Content
import io.github.kotaooka.lyricz.ui.LyricsUiState
import io.github.kotaooka.lyricz.ui.Screen
import io.github.kotaooka.lyricz.ui.Translation

sealed interface FloatingView {
    data class Lines(val current: String?, val translation: String?, val next: String?) : FloatingView
    data class Message(val kind: Kind) : FloatingView

    enum class Kind { Idle, Loading, NotFound, Instrumental, NoTiming, Failed }
}

fun floatingView(state: LyricsUiState, index: Int): FloatingView {
    if (state.screen != Screen.Track) return FloatingView.Message(FloatingView.Kind.Idle)
    return when (val content = state.content) {
        Content.None, Content.Loading -> FloatingView.Message(FloatingView.Kind.Loading)
        Content.NotFound -> FloatingView.Message(FloatingView.Kind.NotFound)
        Content.Instrumental -> FloatingView.Message(FloatingView.Kind.Instrumental)
        is Content.Failed -> FloatingView.Message(FloatingView.Kind.Failed)
        is Content.Plain -> FloatingView.Message(FloatingView.Kind.NoTiming)
        is Content.Synced -> {
            val texts = content.lines.map { it.text.ifBlank { NOTE } }
            val translations = (state.translation as? Translation.Shown)?.lines
            FloatingView.Lines(
                current = texts.getOrNull(index),
                translation = translations?.getOrNull(index)?.takeIf { index >= 0 && it.isNotBlank() },
                next = texts.getOrNull(index + 1),
            )
        }
    }
}

private const val NOTE = "♪"
