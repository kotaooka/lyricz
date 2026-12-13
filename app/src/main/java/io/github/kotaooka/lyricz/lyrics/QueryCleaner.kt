package io.github.kotaooka.lyricz.lyrics

object QueryCleaner {
    private val brackets = Regex("""\s*[(\[][^)\]]*[)\]]""")
    private val dashNote = Regex(
        """\s+-\s+[^-]*\b(remaster(ed)?|radio edit|live|mono|stereo|version|edit|demo|acoustic|instrumental|single|mix|bonus)\b[^-]*$""",
        RegexOption.IGNORE_CASE,
    )
    private val featuring = Regex("""\s+(feat\.?|ft\.?|featuring)\s+.*$""", RegexOption.IGNORE_CASE)
    private val artistSplit = Regex("""\s*[,&;/]\s*|\s+(feat\.?|ft\.?|featuring)\s+""", RegexOption.IGNORE_CASE)

    fun title(title: String): String {
        val cleaned = title
            .replace(brackets, "")
            .replace(dashNote, "")
            .replace(featuring, "")
            .trim()
        return cleaned.ifBlank { title }
    }

    fun artist(artist: String): String =
        artist.split(artistSplit).map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: artist

    fun variants(query: TrackQuery): List<TrackQuery> {
        val title = title(query.title)
        val artist = artist(query.artist)
        return listOf(query.copy(title = title), query.copy(title = title, artist = artist))
            .distinct()
            .filter { it != query }
    }
}
