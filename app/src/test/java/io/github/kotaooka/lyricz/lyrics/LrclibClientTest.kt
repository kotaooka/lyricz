package io.github.kotaooka.lyricz.lyrics

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LrclibClientTest {
    private lateinit var server: MockWebServer
    private val waits = mutableListOf<Long>()
    private lateinit var client: LrclibClient
    private var now = 0L

    private val query = TrackQuery(
        title = "Paper Moons Over Lisbon",
        artist = "The Harbor Lights",
        album = "Low Tide Letters",
        durationMs = 213_600,
    )

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = LrclibClient(
            baseUrl = server.url("/"),
            http = OkHttpClient(),
            userAgent = "Lyricz/1.0.0 (https://github.com/kotaooka/lyricz)",
            sleeper = { waits += it },
            jitter = { 0 },
            clock = { now },
        )
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun json(body: String, code: Int = 200) =
        MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()

    private fun record(
        synced: String? = null,
        plain: String? = null,
        instrumental: Boolean = false,
        duration: Double = 214.0,
        track: String = "Paper Moons Over Lisbon",
        artist: String = "The Harbor Lights",
    ) = """{"id":1,"name":"$track","trackName":"$track",
        "artistName":"$artist","albumName":"Low Tide Letters","duration":$duration,
        "instrumental":$instrumental,"hasWordSync":false,
        "plainLyrics":${plain?.let { "\"$it\"" } ?: "null"},
        "syncedLyrics":${synced?.let { "\"$it\"" } ?: "null"},"lyricsfile":"x"}"""

    @Test
    fun `曲名とアーティストとアルバムと秒に丸めた長さとアプリ名を付けて取りに行く`() = runTest {
        server.enqueue(json(record(synced = "[01:01.00]Paper moons over Lisbon")))
        client.fetch(query)
        val request = server.takeRequest()
        val url = request.url
        assertEquals("/api/get", url.encodedPath)
        assertEquals("Paper Moons Over Lisbon", url.queryParameter("track_name"))
        assertEquals("The Harbor Lights", url.queryParameter("artist_name"))
        assertEquals("Low Tide Letters", url.queryParameter("album_name"))
        assertEquals("214", url.queryParameter("duration"))
        assertEquals("Lyricz/1.0.0 (https://github.com/kotaooka/lyricz)", request.headers["User-Agent"])
    }

    @Test
    fun `時刻つきの歌詞があれば同期できる歌詞にする`() = runTest {
        server.enqueue(json(record(synced = "[01:01.00]Paper moons over Lisbon\\n[01:05.00]hanging on a thread of blue", plain = "x")))
        val result = client.fetch(query)
        assertEquals(
            LyricsResult.Found(
                Lyrics.Synced(listOf(LyricLine(61_000, "Paper moons over Lisbon"), LyricLine(65_000, "hanging on a thread of blue"))),
            ),
            result,
        )
    }

    @Test
    fun `時刻つきが無ければ普通の歌詞を行に分ける`() = runTest {
        server.enqueue(json(record(plain = "Paper moons over Lisbon\\nhanging on a thread of blue")))
        val result = client.fetch(query)
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("Paper moons over Lisbon", "hanging on a thread of blue"))), result)
    }

    @Test
    fun `インストゥルメンタルの曲は歌詞のない曲にする`() = runTest {
        server.enqueue(json(record(instrumental = true)))
        assertEquals(LyricsResult.Found(Lyrics.Instrumental), client.fetch(query))
    }

    @Test
    fun `見つからなければ曲名とアーティストで探し長さが2秒以内のものを使う`() = runTest {
        server.enqueue(json("""{"message":"Failed to find specified track","name":"TrackNotFound","statusCode":404}""", 404))
        server.enqueue(json("[${record(plain = "far", duration = 230.0)},${record(plain = "near", duration = 215.5)}]"))
        val result = client.fetch(query)
        server.takeRequest()
        val search = server.takeRequest().url
        assertEquals("/api/search", search.encodedPath)
        assertEquals("Paper Moons Over Lisbon", search.queryParameter("track_name"))
        assertEquals("The Harbor Lights", search.queryParameter("artist_name"))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("near"))), result)
    }

    @Test
    fun `アーティストがカタカナで見つからなければ曲名だけで探し長さの合うものを使う`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[]"))
        server.enqueue(json("[${record(plain = "far", duration = 230.0)},${record(plain = "near", duration = 213.0)}]"))
        val result = client.fetch(query.copy(artist = "ハーバー・ライツ"))
        server.takeRequest()
        assertEquals("ハーバー・ライツ", server.takeRequest().url.queryParameter("artist_name"))
        val titleOnly = server.takeRequest().url
        assertEquals("Paper Moons Over Lisbon", titleOnly.queryParameter("track_name"))
        assertEquals(null, titleOnly.queryParameter("artist_name"))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("near"))), result)
    }

    @Test
    fun `曲名だけで探したときは曲名が同じで歌のある記録のうち長さが一番近いものを使う`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[]"))
        val records = listOf(
            record(plain = "other", duration = 213.6, track = "Home"),
            record(instrumental = true, duration = 213.6),
            record(plain = "far", duration = 215.0),
            record(plain = "near", duration = 214.0, track = "paper moons over lisbon"),
        )
        server.enqueue(json(records.joinToString(",", "[", "]")))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("near"))), client.fetch(query.copy(artist = "ハーバー・ライツ")))
    }

    @Test
    fun `アーティストがラテン文字なら曲名だけでは探さない`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[]"))
        assertEquals(LyricsResult.NotFound, client.fetch(query))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `アーティストが空の曲はこれまでどおりアーティストを付けて探す`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("""[${record(plain = "x").replace("\"duration\":214.0", "\"duration\":null")}]"""))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("x"))), client.fetch(query.copy(artist = "")))
        server.takeRequest()
        assertEquals("", server.takeRequest().url.queryParameter("artist_name"))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `曲名だけで探したときは長さの分からない記録を使わない`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[]"))
        server.enqueue(json("""[${record(plain = "far", duration = 230.0).replace("\"duration\":230.0", "\"duration\":null")}]"""))
        assertEquals(LyricsResult.NotFound, client.fetch(query.copy(artist = "ハーバー・ライツ")))
    }

    @Test
    fun `探しても長さの合うものも曲名とアーティストが同じものも無ければ見つからない`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[${record(plain = "a", duration = 230.0, track = "Low Tide")},${record(plain = "b", duration = 230.0, artist = "Mara Vale")}]"))
        assertEquals(LyricsResult.NotFound, client.fetch(query))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `長さの合う版が無ければ曲名とアーティストが同じで長さの一番近い版を時刻なしで使う`() = runTest {
        server.enqueue(json("{}", 404))
        val records = listOf(
            record(instrumental = true, duration = 214.0 + 5),
            record(plain = "far", duration = 260.0, track = "Paper Moons Over Lisbon (Remastered)"),
            record(synced = "[00:01.00]Paper moons\\n[00:03.00]over Lisbon", duration = 224.0, track = "Paper Moons Over Lisbon (Live)", artist = "the harbor lights"),
        )
        server.enqueue(json(records.joinToString(",", "[", "]")))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("Paper moons", "over Lisbon")), exact = false), client.fetch(query))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `長さの違う版は曲名を直して探した結果からも選ぶ`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[]"))
        server.enqueue(json("[${record(plain = "other", duration = 240.0)}]"))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("other")), exact = false), client.fetch(query.copy(title = "Paper Moons Over Lisbon (Christmas Song)")))
    }

    @Test
    fun `長さの違う版はアーティスト名の一部が同じだけの別のアーティストを使わない`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[${record(plain = "other", duration = 240.0, artist = "Daichi Miura")},${record(plain = "duet", duration = 250.0, artist = "Mara Vale & AI")}]"))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("duet")), exact = false), client.fetch(query.copy(artist = "AI")))
    }

    @Test
    fun `長さの違う版は言語やカラオケの版を使わず曲名がそのまま同じものを先にする`() = runTest {
        server.enqueue(json("{}", 404))
        val records = listOf(
            record(plain = "japanese", duration = 230.0, track = "Paper Moons Over Lisbon (Japanese Ver.)"),
            record(plain = "karaoke", duration = 231.0, track = "Paper Moons Over Lisbon - Karaoke"),
            record(plain = "live", duration = 220.0, track = "Paper Moons Over Lisbon (Live)"),
            record(plain = "same", duration = 240.0),
        )
        server.enqueue(json(records.joinToString(",", "[", "]")))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("same")), exact = false), client.fetch(query))
    }

    @Test
    fun `長さが0なら長さの違う版を使わない`() = runTest {
        server.enqueue(json("[${record(plain = "other", duration = 240.0)}]"))
        assertEquals(LyricsResult.NotFound, client.fetch(query.copy(durationMs = 0)))
    }

    @Test
    fun `アルバムが分からないときも長さの違う版を使う`() = runTest {
        server.enqueue(json("[${record(plain = "other", duration = 240.0)}]"))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("other")), exact = false), client.fetch(query.copy(album = null)))
        assertEquals(1, server.requestCount)
    }

    private val latinLines = "[00:01.00]naengjanggoe karega isseo\\n[00:02.00]eojeboda oneul deo masisseo\\n[00:03.00]neoneun naui jeonyeogiya"
    private val hangulLines = "[00:01.00]냉장고에 카레가 있어\\n[00:02.00]어제보다 오늘 더 맛있어\\n[00:03.00]너는 나의 저녁이야"
    private val hangul = Lyrics.Synced(
        listOf(LyricLine(1_000, "냉장고에 카레가 있어"), LyricLine(2_000, "어제보다 오늘 더 맛있어"), LyricLine(3_000, "너는 나의 저녁이야")),
    )

    @Test
    fun `先にローマ字の歌詞が並んでいても同じ曲の原文の歌詞を使う`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[${record(synced = latinLines)},${record(synced = hangulLines)}]"))
        assertEquals(LyricsResult.Found(hangul), client.fetch(query))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `原文が時刻なしか長さの違うものしか無ければ時刻つきのローマ字の歌詞を使う`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[${record(synced = latinLines)},${record(plain = hangulLines)},${record(synced = hangulLines, duration = 230.0)}]"))
        val lyrics = (client.fetch(query) as LyricsResult.Found).lyrics as Lyrics.Synced
        assertEquals("naengjanggoe karega isseo", lyrics.lines.first().text)
    }

    @Test
    fun `ぴったりの記録がローマ字なら一度だけ探して原文の歌詞を使う`() = runTest {
        server.enqueue(json(record(synced = latinLines)))
        server.enqueue(json("[${record(synced = latinLines)},${record(synced = hangulLines)}]"))
        assertEquals(LyricsResult.Found(hangul), client.fetch(query))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `ぴったりの記録がローマ字で原文を探せなければその歌詞を使う`() = runTest {
        server.enqueue(json(record(synced = latinLines)))
        server.enqueue(json("{}", 500))
        val lyrics = (client.fetch(query) as LyricsResult.Found).lyrics as Lyrics.Synced
        assertEquals("naengjanggoe karega isseo", lyrics.lines.first().text)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `原文を探す通信に失敗したら確かめていない歌詞として返す`() = runTest {
        server.enqueue(json(record(synced = latinLines)))
        server.enqueue(json("{}", 500))
        assertEquals(false, (client.fetch(query) as LyricsResult.Found).checked)
        server.enqueue(json(record(synced = latinLines)))
        server.enqueue(json("[]"))
        assertEquals(true, (client.fetch(query) as LyricsResult.Found).checked)
    }

    @Test
    fun `別の曲や別のアーティストや別の言語の版には替えない`() = runTest {
        val others = listOf(
            record(synced = hangulLines, track = "Paper Moons Over Lisbon Again"),
            record(synced = hangulLines, artist = "Mara Vale"),
            record(synced = hangulLines, track = "Paper Moons Over Lisbon (Korean Ver.)"),
        )
        server.enqueue(json(record(synced = latinLines)))
        server.enqueue(json(others.joinToString(",", "[", "]")))
        val lyrics = (client.fetch(query) as LyricsResult.Found).lyrics as Lyrics.Synced
        assertEquals("naengjanggoe karega isseo", lyrics.lines.first().text)
    }

    @Test
    fun `曲名だけで探した結果は長さが違えば使わない`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[]"))
        server.enqueue(json("[${record(plain = "other", duration = 240.0)}]"))
        assertEquals(LyricsResult.NotFound, client.fetch(query.copy(artist = "ハーバー・ライツ")))
    }

    @Test
    fun `アルバムか長さが分からなければ最初から曲名とアーティストで探す`() = runTest {
        server.enqueue(json("[${record(plain = "near")}]"))
        val result = client.fetch(query.copy(album = null))
        assertEquals("/api/search", server.takeRequest().url.encodedPath)
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("near"))), result)
        server.enqueue(json("[${record(plain = "near")}]"))
        client.fetch(query.copy(durationMs = null))
        assertEquals("/api/search", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `取りに行って400が返っても探しに行く`() = runTest {
        server.enqueue(json("""{"statusCode":400}""", 400))
        server.enqueue(json("[${record(plain = "near")}]"))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("near"))), client.fetch(query))
    }

    @Test
    fun `取れた記録に歌詞が無ければ探しに行く`() = runTest {
        server.enqueue(json(record()))
        server.enqueue(json("[${record(plain = "near")}]"))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("near"))), client.fetch(query))
    }

    @Test
    fun `探した結果のうち歌詞のあるものを使う`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[${record(duration = 214.0)},${record(plain = "near", duration = 215.0)}]"))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("near"))), client.fetch(query))
    }

    @Test
    fun `混んでいると言われたらRetryAfterの秒数だけ待ってから送り直す`() = runTest {
        server.enqueue(MockResponse.Builder().code(429).addHeader("Retry-After", "2").body("{}").build())
        server.enqueue(json(record(plain = "ok")))
        val result = client.fetch(query)
        assertEquals(listOf(2_000L), waits)
        assertEquals(2, server.requestCount)
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("ok"))), result)
    }

    @Test
    fun `混んでいる応答が3回続けば混雑で失敗にする`() = runTest {
        repeat(3) { server.enqueue(MockResponse.Builder().code(503).addHeader("Retry-After", "1").body("busy").build()) }
        val result = client.fetch(query)
        assertEquals(LyricsResult.Failed(LyricsResult.Failed.Reason.Busy), result)
        assertEquals(3, server.requestCount)
        assertTrue(waits.all { it >= 1_000 })
    }

    @Test
    fun `つながらなければ通信の失敗にする`() = runTest {
        server.close()
        assertEquals(LyricsResult.Failed(LyricsResult.Failed.Reason.Network), client.fetch(query))
    }

    @Test
    fun `サーバーの不具合は再送せずサーバーの失敗にする`() = runTest {
        server.enqueue(MockResponse.Builder().code(500).body("oops").build())
        assertEquals(LyricsResult.Failed(LyricsResult.Failed.Reason.Server), client.fetch(query))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `見つからなければ曲名の注記を外して探し直す`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[]"))
        server.enqueue(json("[${record(plain = "near")}]"))
        val result = client.fetch(query.copy(title = "Paper Moons Over Lisbon - 2011 Remaster"))
        server.takeRequest()
        server.takeRequest()
        val retry = server.takeRequest().url
        assertEquals("/api/search", retry.encodedPath)
        assertEquals("Paper Moons Over Lisbon", retry.queryParameter("track_name"))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("near"))), result)
    }

    @Test
    fun `探し直しても無ければ見つからないにして注記の無い曲名では探し直さない`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[]"))
        assertEquals(LyricsResult.NotFound, client.fetch(query))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `探し直しの途中で通信が失敗したら失敗にする`() = runTest {
        server.enqueue(json("{}", 404))
        server.enqueue(json("[]"))
        server.enqueue(MockResponse.Builder().code(500).body("oops").build())
        assertEquals(LyricsResult.Failed(LyricsResult.Failed.Reason.Server), client.fetch(query.copy(artist = "The Harbor Lights, Mara Vale")))
    }

    @Test
    fun `言葉で検索すると歌詞のある候補を返す`() = runTest {
        server.enqueue(json("[${record(synced = "[01:01.00]Paper moons over Lisbon")},${record()},${record(plain = "plain", duration = 230.4)}]"))
        val result = client.search("paper moons harbor")
        val url = server.takeRequest().url
        assertEquals("/api/search", url.encodedPath)
        assertEquals("paper moons harbor", url.queryParameter("q"))
        assertEquals(
            SearchResult.Found(
                listOf(
                    Candidate(1, "Paper Moons Over Lisbon", "The Harbor Lights", "Low Tide Letters", 214_000, Lyrics.Synced(listOf(LyricLine(61_000, "Paper moons over Lisbon")))),
                    Candidate(1, "Paper Moons Over Lisbon", "The Harbor Lights", "Low Tide Letters", 230_400, Lyrics.Plain(listOf("plain"))),
                ),
            ),
            result,
        )
    }

    @Test
    fun `検索で通信に失敗したら失敗を返す`() = runTest {
        server.close()
        assertEquals(SearchResult.Failed(LyricsResult.Failed.Reason.Network), client.search("paper moons"))
    }

    @Test
    fun `RetryAfterが長ければ待たずに混雑で失敗にしその時刻までは送らない`() = runTest {
        server.enqueue(MockResponse.Builder().code(429).addHeader("Retry-After", "300").body("{}").build())
        server.enqueue(json(record(plain = "ok")))
        assertEquals(LyricsResult.Failed(LyricsResult.Failed.Reason.Busy), client.fetch(query))
        assertEquals(emptyList<Long>(), waits)
        assertEquals(SearchResult.Failed(LyricsResult.Failed.Reason.Busy), client.search("paper moons"))
        assertEquals(1, server.requestCount)
        now += 300_000
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("ok"))), client.fetch(query))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `混んでいる応答が続いて諦めた後もRetryAfterの時刻までは送らない`() = runTest {
        repeat(3) { server.enqueue(MockResponse.Builder().code(503).addHeader("Retry-After", "5").body("busy").build()) }
        client.fetch(query)
        assertEquals(LyricsResult.Failed(LyricsResult.Failed.Reason.Busy), client.fetch(query))
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `RetryAfterが日時で届いたらその日時までの秒数を使う`() = runTest {
        now = 1_000_000_000_000
        val at = java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME.format(java.time.Instant.ofEpochMilli(now + 20_000).atZone(java.time.ZoneOffset.UTC))
        server.enqueue(MockResponse.Builder().code(429).addHeader("Retry-After", at).body("{}").build())
        server.enqueue(json(record(plain = "ok")))
        client.fetch(query)
        assertEquals(listOf(20_000L), waits)
    }

    @Test
    fun `曲名とアーティストで探した結果は曲名の同じ版を先にし無ければ長さの合う版を使う`() = runTest {
        server.enqueue(json("""{"message":"Failed to find specified track","name":"TrackNotFound","statusCode":404}""", 404))
        server.enqueue(json("[${record(plain = "other", duration = 214.0, track = "Paper Moons Over Lisbon Again")},${record(plain = "same", duration = 214.5, track = "Ｐａｐｅｒ Ｍｏｏｎｓ Ｏｖｅｒ Lísbon")}]"))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("same"))), client.fetch(query))
        server.enqueue(json("""{"message":"Failed to find specified track","name":"TrackNotFound","statusCode":404}""", 404))
        server.enqueue(json("[${record(plain = "other", duration = 214.0, track = "ペーパー・ムーンズ")}]"))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("other"))), client.fetch(query))
    }

    @Test
    fun `RetryAfterがとても大きくても落ちずに混雑で失敗にする`() = runTest {
        server.enqueue(MockResponse.Builder().code(429).addHeader("Retry-After", "999999999999999999").body("{}").build())
        assertEquals(LyricsResult.Failed(LyricsResult.Failed.Reason.Busy), client.fetch(query))
        assertEquals(emptyList<Long>(), waits)
        assertEquals(LyricsResult.Failed(LyricsResult.Failed.Reason.Busy), client.fetch(query))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `曲名とアーティストで探した結果は記号や大文字小文字や版の注記の違いは同じ曲とみなす`() = runTest {
        server.enqueue(json("""{"message":"Failed to find specified track","name":"TrackNotFound","statusCode":404}""", 404))
        server.enqueue(json("[${record(plain = "same", duration = 214.0, track = "paper moons over lisbon (Remastered)")}]"))
        assertEquals(LyricsResult.Found(Lyrics.Plain(listOf("same"))), client.fetch(query))
    }
}
