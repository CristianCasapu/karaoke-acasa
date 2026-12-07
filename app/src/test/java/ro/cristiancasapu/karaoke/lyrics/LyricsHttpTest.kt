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
}
