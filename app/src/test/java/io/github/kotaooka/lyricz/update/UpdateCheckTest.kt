package io.github.kotaooka.lyricz.update

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UpdateCheckTest {
    private lateinit var server: MockWebServer
    private lateinit var client: ReleaseClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = ReleaseClient(server.url("/repos/kotaooka/lyricz/releases/latest"), OkHttpClient(), "Lyricz/1.1.0 (https://github.com/kotaooka/lyricz)")
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun json(body: String, code: Int = 200) =
        MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()

    @Test
    fun `新しい版は番号を数として比べる`() {
        assertTrue(Versions.isNewer("v1.10.0", "1.9.3"))
        assertTrue(Versions.isNewer("v1.1.1", "1.1.0"))
        assertTrue(Versions.isNewer("v2.0.0", "1.12.5"))
    }

    @Test
    fun `同じ版や古い版は新しくない`() {
        assertFalse(Versions.isNewer("v1.1.0", "1.1.0"))
        assertFalse(Versions.isNewer("v1.0.9", "1.1.0"))
    }

    @Test
    fun `番号の形でなければ新しくない`() {
        assertFalse(Versions.isNewer("nightly", "1.1.0"))
    }

    @Test
    fun `最新のリリースの版とページを読む`() = runTest {
        server.enqueue(json("""{"tag_name":"v1.2.0","html_url":"https://github.com/kotaooka/lyricz/releases/tag/v1.2.0","draft":false,"prerelease":false}"""))
        assertEquals(LatestRelease("1.2.0", "https://github.com/kotaooka/lyricz/releases/tag/v1.2.0"), client.latest())
        val request = server.takeRequest()
        assertEquals("Lyricz/1.1.0 (https://github.com/kotaooka/lyricz)", request.headers["User-Agent"])
        assertEquals("application/vnd.github+json", request.headers["Accept"])
    }

    @Test
    fun `取れなければ何も返さない`() = runTest {
        server.enqueue(json("""{"message":"Not Found"}""", code = 404))
        assertNull(client.latest())
    }

    @Test
    fun `自動の確認は前の確認から1日たってから`() {
        val day = 24 * 60 * 60 * 1000L
        assertTrue(UpdatePolicy.shouldAutoCheck(enabled = true, lastCheckedMs = 0, nowMs = day))
        assertFalse(UpdatePolicy.shouldAutoCheck(enabled = true, lastCheckedMs = 1, nowMs = day))
        assertFalse(UpdatePolicy.shouldAutoCheck(enabled = false, lastCheckedMs = 0, nowMs = day * 3))
    }

    @Test
    fun `時計が戻っていたら確かめる`() {
        assertTrue(UpdatePolicy.shouldAutoCheck(enabled = true, lastCheckedMs = 5_000, nowMs = 1_000))
    }

    @Test
    fun `試しの版の後ろの注記は比べずに同じ番号のリリースを新しいとする`() {
        assertTrue(Versions.isNewer("v1.7.0", "1.7.0-beta.1"))
        assertTrue(Versions.isNewer("v1.7.1", "1.7.0-beta.1"))
        assertFalse(Versions.isNewer("v1.6.0", "1.7.0-beta.1"))
        assertFalse(Versions.isNewer("v1.7.0-beta.2", "1.7.0"))
    }
}
