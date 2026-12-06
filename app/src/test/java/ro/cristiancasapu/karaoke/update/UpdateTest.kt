package ro.cristiancasapu.karaoke.update

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UpdateTest {
    private val server = MockWebServer().apply { start() }
    private val checker = UpdateChecker(OkHttpClient(), server.url("/").toString().trimEnd('/'), "CristianCasapu/karaoke-acasa")

    @After fun stop() = server.shutdown()

    @Test
    fun versionComparison() {
        assertTrue(Version.isNewer("v0.2.0", "0.1.0"))
        assertTrue(Version.isNewer("0.1.10", "0.1.9"))
        assertTrue(Version.isNewer("1.0.0", "0.9.9"))
        assertFalse(Version.isNewer("v0.1.0", "0.1.0"))
        assertFalse(Version.isNewer("0.0.9", "0.1.0"))
        assertTrue(Version.isNewer("0.1.0", "0.1.0-dev"))
        assertTrue(Version.isNewer("0.0.1", "0.0.0-dev"))
        assertFalse(Version.isNewer("ultima", "0.1.0"))
        assertFalse(Version.isNewer("", "0.1.0"))
    }

    @Test
    fun latestReleaseWithApk() = runTest {
        server.enqueue(MockResponse().setBody(
            """{"tag_name":"v0.2.0","body":"note","assets":[{"name":"x.txt","browser_download_url":"u1","size":1},""" +
                """{"name":"karaoke-acasa-0.2.0.apk","browser_download_url":"https://h/a.apk","size":1234}]}"""
        ))
        assertEquals(Release("0.2.0", "https://h/a.apk", 1234, "note"), checker.latest())
        assertEquals("/repos/CristianCasapu/karaoke-acasa/releases/latest", server.takeRequest().path)
    }

    @Test
    fun noApkOrErrorsGiveNull() = runTest {
        server.enqueue(MockResponse().setBody("""{"tag_name":"v0.2.0","assets":[]}"""))
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(403))
        server.enqueue(MockResponse().setBody("nu e json"))
        repeat(4) { assertNull(checker.latest()) }
        assertNull(UpdateChecker(OkHttpClient(), "http://127.0.0.1:1", "a/b").latest())
    }

    @Test
    fun checkOnEveryOpeningButNotMoreThanEveryTenMinutes() {
        val m = 60_000L
        assertTrue(UpdatePolicy.due(now = 100 * m, last = 0))
        assertFalse(UpdatePolicy.due(now = 100 * m, last = 95 * m))
        assertTrue(UpdatePolicy.due(now = 105 * m, last = 95 * m))
        assertTrue(UpdatePolicy.due(now = 1 * m, last = 95 * m))
    }

    @Test
    fun downloadChecksTheSize() = runTest {
        val dir = File(System.getProperty("java.io.tmpdir"), "upd-" + System.nanoTime()).apply { mkdirs() }
        server.enqueue(MockResponse().setBody("12345"))
        server.enqueue(MockResponse().setBody("123"))
        val ok = Downloader(OkHttpClient()).fetch(server.url("/a.apk").toString(), 5, File(dir, "a.apk")) {}
        assertEquals("12345", ok!!.readText())
        assertNull(Downloader(OkHttpClient()).fetch(server.url("/a.apk").toString(), 5, File(dir, "b.apk")) {})
        assertFalse(File(dir, "b.apk").exists())
        dir.deleteRecursively()
    }
}
