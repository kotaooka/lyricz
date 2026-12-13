package io.github.kotaooka.lyricz.lyrics

object QueryCleaner {
    private val trailingBrackets = Regex("""\s*[(\[（【][^()\[\]（）【】]*[)\]）】]\s*$""")
    private val dashNote = Regex(
        """\s+[-–—]\s+.*\b(remaster(ed)?|re-master(ed)?|radio edit|live|mono|stereo|version|edit|demo|acoustic|instrumental|single|mix|bonus)\b[^-–—]*$""",
        RegexOption.IGNORE_CASE,
    )
    private val featuring = Regex("""\s+(feat\.?|ft\.?|featuring)\s+.*$""", RegexOption.IGNORE_CASE)
    private val artistSplit = Regex("""\s*[,;]\s+|\s+&\s+|\s+(feat\.?|ft\.?|featuring)\s+""", RegexOption.IGNORE_CASE)

    fun title(title: String): String {
        var cleaned = title.trim()
        while (true) {
            val next = cleaned.replace(featuring, "").replace(trailingBrackets, "").replace(dashNote, "").trim()
            if (next == cleaned || next.isBlank()) break
            cleaned = next
        }
        return cleaned.ifBlank { title }
    }

    fun artist(artist: String): String =
        artist.split(artistSplit).map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: artist

    fun variants(query: TrackQuery): List<TrackQuery> {
        val title = title(query.title)
        val candidates = mutableListOf(query.copy(title = title))
        if (query.durationMs != null) candidates += query.copy(title = title, artist = artist(query.artist))
        return candidates.distinct().filter { it != query }
    }
}
