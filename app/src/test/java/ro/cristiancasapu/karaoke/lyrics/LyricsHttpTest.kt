package ro.cristiancasapu.karaoke.lyrics

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Owner 2026-12-07: the lyrics search (artist + title, title only, Brave, AI) takes up to a minute; the server stops at 55 s.
 * The app must wait longer than the server, or it shows an error where the server would still answer.
 */
class LyricsHttpTest {
    @Test
    fun waitsLongerThanTheServersSearch() {
        val c = LyricsHttp.client()
        assertTrue("read ${c.readTimeoutMillis} ms", c.readTimeoutMillis >= 65_000)
        assertTrue("connect ${c.connectTimeoutMillis} ms", c.connectTimeoutMillis in 1..10_000)
    }

    /** Audit 2026-12-09: every request to the server names the install; nothing is told to anybody else. */
    @Test
    fun requestsToTheServerNameTheInstall() {
        val server = okhttp3.mockwebserver.MockWebServer().apply { start() }
        try {
            LyricsHttp.installId = { "0f8fad5b-d9cb-469f-a165-70867728950e" }
            val c = LyricsHttp.client()
            repeat(2) { server.enqueue(okhttp3.mockwebserver.MockResponse()) }
            c.newCall(okhttp3.Request.Builder().url(server.url("/api/v1/meta")).header("Authorization", "Bearer tok").build()).execute().close()
            c.newCall(okhttp3.Request.Builder().url(server.url("/cover.jpg")).build()).execute().close()
            org.junit.Assert.assertEquals("0f8fad5b-d9cb-469f-a165-70867728950e", server.takeRequest().getHeader("X-Install-Id"))
            org.junit.Assert.assertEquals(null, server.takeRequest().getHeader("X-Install-Id"))
        } finally {
            LyricsHttp.installId = { null }
            server.shutdown()
        }
    }
}
