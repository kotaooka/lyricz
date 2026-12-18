package io.github.kotaooka.lyricz.translate

object HangulRomanizer {
    private const val BASE = 0xAC00
    private const val LAST = 0xD7A3

    private val initials = listOf("g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h")
    private val vowels = listOf(
        "a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo",
        "u", "wo", "we", "wi", "yu", "eu", "ui", "i",
    )

    private const val G = 0
    private const val N = 2
    private const val D = 3
    private const val R = 5
    private const val M = 6
    private const val B = 7
    private const val S = 9
    private const val SILENT = 11
    private const val J = 12
    private const val CH = 14
    private const val K = 15
    private const val T = 16
    private const val P = 17
    private const val H = 18
    private const val VOWEL_I = 20

    private val liaison = mapOf(
        1 to (0 to G), 2 to (0 to 1), 3 to (1 to S), 4 to (0 to N), 5 to (4 to J), 6 to (0 to N),
        7 to (0 to D), 8 to (0 to R), 9 to (8 to G), 10 to (8 to M), 11 to (8 to B), 12 to (8 to S),
        13 to (8 to T), 14 to (8 to P), 15 to (0 to R), 16 to (0 to M), 17 to (0 to B), 18 to (17 to S),
        19 to (0 to S), 20 to (0 to 10), 22 to (0 to J), 23 to (0 to CH), 24 to (0 to K), 25 to (0 to T),
        26 to (0 to P), 27 to (0 to SILENT),
    )

    private val finalSound = mapOf(
        1 to "k", 2 to "k", 3 to "k", 4 to "n", 5 to "n", 6 to "n", 7 to "t", 8 to "l", 9 to "k",
        10 to "m", 11 to "l", 12 to "l", 13 to "l", 14 to "p", 15 to "l", 16 to "m", 17 to "p", 18 to "p",
        19 to "t", 20 to "t", 21 to "ng", 22 to "t", 23 to "t", 24 to "k", 25 to "t", 26 to "p", 27 to "t",
    )

    fun hasHangul(text: String): Boolean = text.any { it.code in BASE..LAST }

    fun romanize(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            if (text[i].code in BASE..LAST) {
                var j = i
                while (j < text.length && text[j].code in BASE..LAST) j++
                out.append(word(text.substring(i, j)))
                i = j
            } else {
                out.append(text[i])
                i++
            }
        }
        return out.toString()
    }

    private fun word(word: String): String {
        val n = word.length
        val init = IntArray(n)
        val vowel = IntArray(n)
        val fin = IntArray(n)
        word.forEachIndexed { k, c ->
            val code = c.code - BASE
            init[k] = code / 588
            vowel[k] = code % 588 / 28
            fin[k] = code % 28
        }
        for (k in 0 until n - 1) joinSounds(k, init, vowel, fin)
        val finStr = Array(n) { finalSound[fin[it]] ?: "" }
        val initStr = Array(n) { initials[init[it]] }
        for (k in 0 until n - 1) assimilate(k, init, finStr, initStr)
        for (k in 1 until n) if (init[k] == R && initStr[k] == "r" && finStr[k - 1] == "l") initStr[k] = "l"
        return (0 until n).joinToString("") { initStr[it] + vowels[vowel[it]] + finStr[it] }
    }

    private fun joinSounds(k: Int, init: IntArray, vowel: IntArray, fin: IntArray) {
        val next = k + 1
        val f = fin[k]
        if (f == 0) return
        if (init[next] == SILENT && f != 21) {
            val (remain, moved) = liaison.getValue(f)
            fin[k] = remain
            init[next] = when {
                moved == D && vowel[next] == VOWEL_I -> J
                moved == T && vowel[next] == VOWEL_I -> CH
                else -> moved
            }
            return
        }
        if (f in setOf(27, 6, 15) && init[next] == S) {
            fin[k] = when (f) {
                6 -> 4
                15 -> 8
                else -> 0
            }
            return
        }
        if (f == 9 && init[next] == G) {
            fin[k] = 8
            return
        }
        if (f in setOf(27, 6, 15) && init[next] in setOf(G, D, J)) {
            init[next] = when (init[next]) {
                G -> K
                D -> T
                else -> CH
            }
            fin[k] = when (f) {
                6 -> 4
                15 -> 8
                else -> 0
            }
            return
        }
        if (init[next] == H) {
            val aspirated = when (f) {
                1, 2, 3, 24 -> 0 to K
                5 -> 4 to CH
                9 -> 8 to K
                22, 23 -> 0 to CH
                7, 19, 20, 25 -> 0 to T
                17, 18, 26 -> 0 to P
                11 -> 8 to P
                else -> null
            }
            if (aspirated != null) {
                fin[k] = aspirated.first
                init[next] = if (aspirated.second == T && vowel[next] == VOWEL_I) CH else aspirated.second
            }
        }
    }

    private fun assimilate(k: Int, init: IntArray, finStr: Array<String>, initStr: Array<String>) {
        val next = init[k + 1]
        when (finStr[k]) {
            "k", "t", "p" -> if (next == N || next == M || next == R) {
                finStr[k] = when (finStr[k]) {
                    "k" -> "ng"
                    "t" -> "n"
                    else -> "m"
                }
                if (next == R) initStr[k + 1] = "n"
            }
            "m", "ng" -> if (next == R) initStr[k + 1] = "n"
            "n" -> if (next == R) {
                finStr[k] = "l"
                initStr[k + 1] = "l"
            }
            "l" -> if (next == N || next == R) initStr[k + 1] = "l"
        }
    }
}
