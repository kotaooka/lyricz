package io.github.kotaooka.lyricz.lyrics

import java.net.URLEncoder

object SearchLink {
    fun forTrack(title: String, artist: String): String {
        val words = listOf(title, artist, "lyrics").filter { it.isNotBlank() }.joinToString(" ")
        return "https://www.google.com/search?q=" + URLEncoder.encode(words, Charsets.UTF_8)
    }
}
