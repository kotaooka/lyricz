package io.github.kotaooka.lyricz.lyrics

object LrcParser {
    private val timeTag = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parse(text: String): List<LyricLine> {
        val lines = mutableListOf<LyricLine>()
        for (raw in text.lineSequence()) {
            var rest = raw.trim()
            val times = mutableListOf<Long>()
            while (true) {
                val match = timeTag.matchAt(rest, 0) ?: break
                times += toMillis(match)
                rest = rest.substring(match.range.last + 1)
            }
            if (times.isEmpty()) continue
            val sung = rest.trim()
            times.forEach { lines += LyricLine(it, sung) }
        }
        return lines.sortedBy { it.timeMs }
    }

    private fun toMillis(match: MatchResult): Long {
        val (min, sec, frac) = match.destructured
        val fraction = when (frac.length) {
            0 -> 0
            1 -> frac.toInt() * 100
            2 -> frac.toInt() * 10
            else -> frac.toInt()
        }
        return min.toLong() * 60_000 + sec.toLong() * 1_000 + fraction
    }
}
