package io.github.kotaooka.lyricz.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.random.Random

class LrclibClient(
    private val baseUrl: HttpUrl,
    private val http: OkHttpClient,
    private val userAgent: String,
    private val sleeper: suspend (Long) -> Unit = { delay(it) },
    private val jitter: (Long) -> Long = { Random.nextLong(0, it * 3 / 10 + 1) },
    private val clock: () -> Long = System::currentTimeMillis,
) : LyricsSource, LyricsSearch {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var notBefore = 0L

    override suspend fun fetch(query: TrackQuery): LyricsResult {
        val seen = mutableListOf<Record>()
        val first = fetchExact(query, seen)
        if (first != LyricsResult.NotFound) return first
        for (variant in QueryCleaner.variants(query)) {
            currentCoroutineContext().ensureActive()
            val again = if (QueryCleaner.isTitleOnly(variant, query)) searchTitleOnly(variant) else search(variant, seen)
            if (again != LyricsResult.NotFound) return again
        }
        return otherLength(query, seen)?.let { LyricsResult.Found(it, exact = false) } ?: LyricsResult.NotFound
    }

    private fun otherLength(query: TrackQuery, seen: List<Record>): Lyrics? {
        val wanted = query.durationMs?.takeIf { it > 0 }?.let { it / 1000.0 } ?: return null
        val raw = normalized(query.title)
        val title = normalized(QueryCleaner.title(query.title))
        val artist = normalized(QueryCleaner.artist(query.artist)).takeIf { it.isNotEmpty() } ?: return null
        return seen
            .filter { !it.instrumental && normalized(QueryCleaner.title(it.trackName.orEmpty())) == title }
            .filter { !QueryCleaner.otherVersion(it.trackName.orEmpty(), query.title) }
            .filter { record -> QueryCleaner.artists(record.artistName.orEmpty()).any { normalized(it) == artist } }
            .sortedWith(compareBy({ normalized(it.trackName.orEmpty()) != raw }, { it.duration?.let { d -> abs(d - wanted) } ?: Double.MAX_VALUE }))
            .let(::bestOf)?.withoutTimes()
    }

    private fun bestOf(records: List<Record>): Lyrics? {
        val first = records.firstOrNull { it.toLyrics() != null } ?: return null
        return originalOf(first, records) ?: first.toLyrics()
    }

    private fun originalOf(record: Record, others: List<Record>): Lyrics? {
        val lyrics = record.toLyrics() ?: return null
        return others.filter { sameSong(record, it) }.mapNotNull { it.toLyrics() }
            .firstOrNull { Romanized.canReplace(lyrics, it) }
    }

    private fun sameSong(record: Record, other: Record): Boolean {
        val title = record.trackName.orEmpty()
        val otherTitle = other.trackName.orEmpty()
        val artists = QueryCleaner.artists(record.artistName.orEmpty()).map(::normalized)
        return normalized(QueryCleaner.title(title)) == normalized(QueryCleaner.title(otherTitle)) &&
            !QueryCleaner.otherVersion(otherTitle, title) &&
            QueryCleaner.artists(other.artistName.orEmpty()).any { normalized(it) in artists }
    }

    private fun Lyrics.withoutTimes(): Lyrics? = when (this) {
        is Lyrics.Synced -> Lyrics.Plain(lines.map { it.text })
        is Lyrics.Plain -> this
        Lyrics.Instrumental -> null
    }

    override suspend fun search(text: String): SearchResult {
        val url = baseUrl.newBuilder()
            .addPathSegments("api/search")
            .addQueryParameter("q", text)
            .build()
        return when (val got = send(url)) {
            is Reply.Ok -> {
                val records = runCatching { json.decodeFromString<List<Record>>(got.body) }.getOrDefault(emptyList())
                SearchResult.Found(records.mapNotNull { it.toCandidate() })
            }
            Reply.Missing -> SearchResult.Found(emptyList())
            is Reply.Fail -> SearchResult.Failed(got.reason)
        }
    }

    private suspend fun fetchExact(query: TrackQuery, seen: MutableList<Record>): LyricsResult {
        val album = query.album?.takeIf { it.isNotBlank() }
        val duration = durationSeconds(query)
        if (album == null || duration == null) return search(query, seen)
        val getUrl = baseUrl.newBuilder()
            .addPathSegments("api/get")
            .addQueryParameter("track_name", query.title)
            .addQueryParameter("artist_name", query.artist)
            .addQueryParameter("album_name", album)
            .addQueryParameter("duration", duration.toString())
            .build()
        return when (val got = send(getUrl)) {
            is Reply.Ok -> {
                val record = decodeRecord(got.body)
                val lyrics = record?.toLyrics() ?: return search(query, seen)
                if (!Romanized.suspected(lyrics)) return LyricsResult.Found(lyrics)
                val checked = search(query, seen) !is LyricsResult.Failed
                val near = seen.filter { it.duration != null && abs(it.duration - duration) <= 2.0 }
                LyricsResult.Found(originalOf(record, near) ?: lyrics, checked = checked)
            }
            Reply.Missing -> search(query, seen)
            is Reply.Fail -> LyricsResult.Failed(got.reason)
        }
    }

    private suspend fun searchTitleOnly(query: TrackQuery): LyricsResult {
        val wanted = query.durationMs?.takeIf { it > 0 }?.let { it / 1000.0 } ?: return LyricsResult.NotFound
        val title = normalized(query.title)
        val url = baseUrl.newBuilder()
            .addPathSegments("api/search")
            .addQueryParameter("track_name", query.title)
            .build()
        return when (val got = send(url)) {
            is Reply.Ok -> {
                val records = runCatching { json.decodeFromString<List<Record>>(got.body) }.getOrDefault(emptyList())
                records
                    .filter { !it.instrumental && it.duration != null && abs(it.duration - wanted) <= 2.0 }
                    .filter { normalized(QueryCleaner.title(it.trackName.orEmpty())) == title }
                    .sortedBy { abs(it.duration!! - wanted) }
                    .let(::bestOf)
                    ?.let { LyricsResult.Found(it) } ?: LyricsResult.NotFound
            }
            Reply.Missing -> LyricsResult.NotFound
            is Reply.Fail -> LyricsResult.Failed(got.reason)
        }
    }

    private fun normalized(text: String) = text.trim().lowercase()

    private fun sameTitle(a: String, b: String): Boolean = loose(QueryCleaner.title(a)) == loose(QueryCleaner.title(b))

    private fun loose(text: String): String {
        val wide = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFKC)
        val bare = java.text.Normalizer.normalize(wide, java.text.Normalizer.Form.NFD).replace(MARKS, "")
        return bare.lowercase().filter { it.isLetterOrDigit() }
    }

    private suspend fun search(query: TrackQuery, seen: MutableList<Record>): LyricsResult {
        val url = baseUrl.newBuilder()
            .addPathSegments("api/search")
            .addQueryParameter("track_name", query.title)
            .addQueryParameter("artist_name", query.artist)
            .build()
        return when (val got = send(url)) {
            is Reply.Ok -> {
                val records = runCatching { json.decodeFromString<List<Record>>(got.body) }.getOrDefault(emptyList())
                val wanted = query.durationMs?.let { it / 1000.0 }
                seen += records
                records
                    .filter { wanted == null || it.duration == null || abs(it.duration - wanted) <= 2.0 }
                    .let { near -> near.filter { sameTitle(it.trackName.orEmpty(), query.title) }.ifEmpty { near } }
                    .let(::bestOf)
                    ?.let { LyricsResult.Found(it) } ?: LyricsResult.NotFound
            }
            Reply.Missing -> LyricsResult.NotFound
            is Reply.Fail -> LyricsResult.Failed(got.reason)
        }
    }

    private suspend fun send(url: HttpUrl): Reply {
        if (clock() < notBefore) return Reply.Fail(LyricsResult.Failed.Reason.Busy)
        repeat(MAX_ATTEMPTS) { attempt ->
            currentCoroutineContext().ensureActive()
            val request = Request.Builder().url(url).header("User-Agent", userAgent).build()
            val outcome = try {
                runInterruptible(Dispatchers.IO) {
                    http.newCall(request).execute().use { response ->
                        when (response.code) {
                            200 -> Reply.Ok(response.body.string())
                            400, 404 -> Reply.Missing
                            429, 503 -> Busy(retryAfterMs(response.header("Retry-After")))
                            else -> Reply.Fail(LyricsResult.Failed.Reason.Server)
                        }
                    }
                }
            } catch (e: IOException) {
                Reply.Fail(LyricsResult.Failed.Reason.Network)
            }
            if (outcome !is Busy) return outcome as Reply
            notBefore = clock() + outcome.waitMs
            if (attempt == MAX_ATTEMPTS - 1 || outcome.waitMs > MAX_INLINE_WAIT_MS) return Reply.Fail(LyricsResult.Failed.Reason.Busy)
            sleeper(outcome.waitMs + jitter(outcome.waitMs))
        }
        return Reply.Fail(LyricsResult.Failed.Reason.Busy)
    }

    private fun decodeRecord(body: String): Record? =
        runCatching { json.decodeFromString<Record>(body) }.getOrNull()

    private fun retryAfterMs(header: String?): Long {
        val text = header?.trim() ?: return 1_000
        text.toLongOrNull()?.let { return it.coerceIn(1, MAX_RETRY_AFTER_SECONDS) * 1000 }
        val at = runCatching { java.time.ZonedDateTime.parse(text, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }.getOrNull()
        return at?.let { (it - clock()).coerceIn(1_000, MAX_RETRY_AFTER_SECONDS * 1000) } ?: 1_000
    }

    private fun durationSeconds(query: TrackQuery): Long? =
        query.durationMs?.takeIf { it > 0 }?.let { (it / 1000.0).roundToLong() }?.takeIf { it in 1..3600 }

    private sealed interface Reply {
        data class Ok(val body: String) : Reply
        data object Missing : Reply
        data class Fail(val reason: LyricsResult.Failed.Reason) : Reply
    }

    private data class Busy(val waitMs: Long)

    @Serializable
    private data class Record(
        val id: Long = 0,
        val trackName: String? = null,
        val artistName: String? = null,
        val albumName: String? = null,
        val duration: Double? = null,
        val instrumental: Boolean = false,
        val plainLyrics: String? = null,
        val syncedLyrics: String? = null,
    ) {
        fun toLyrics(): Lyrics? {
            if (instrumental) return Lyrics.Instrumental
            syncedLyrics?.let { LrcParser.parse(it) }?.takeIf { it.isNotEmpty() }?.let { return Lyrics.Synced(it) }
            val plain = plainLyrics?.lines()?.map { it.trim() }?.dropWhile { it.isEmpty() }?.dropLastWhile { it.isEmpty() }
            return plain?.takeIf { it.isNotEmpty() }?.let { Lyrics.Plain(it) }
        }

        fun toCandidate(): Candidate? {
            val lyrics = toLyrics() ?: return null
            return Candidate(id, trackName.orEmpty(), artistName.orEmpty(), albumName, duration?.let { (it * 1000).roundToLong() }, lyrics)
        }
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
        const val MAX_INLINE_WAIT_MS = 60_000L
        const val MAX_RETRY_AFTER_SECONDS = 24 * 3600L
        val MARKS = Regex("\\p{Mn}+")
    }
}
