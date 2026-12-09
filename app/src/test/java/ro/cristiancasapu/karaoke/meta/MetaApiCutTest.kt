package ro.cristiancasapu.karaoke.meta

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

/** Audit 2026-12-09: the song's details get a few seconds only; a slow answer must not eat the lyrics' minute. */
class MetaApiCutTest {
    private val server = MockWebServer().apply { start() }
    @After fun stop() = server.shutdown()

    @Test
    fun aCutRequestStopsAtOnce() = kotlinx.coroutines.runBlocking {
        val api = MetaApi(server.url("/").toString().trimEnd('/'), "tok", OkHttpClient.Builder().readTimeout(30, TimeUnit.SECONDS).build())
        server.enqueue(MockResponse().setResponseCode(404).setHeadersDelay(4, TimeUnit.SECONDS))
        val start = System.nanoTime()
        val r = kotlinx.coroutines.withTimeoutOrNull(300) { api.fetch("Orizont", "Acasă", null) }
        val ms = (System.nanoTime() - start) / 1_000_000
        assertEquals(null, r)
        assertTrue("took $ms ms", ms < 1500)
    }

    @Test
    fun anAmpersandInANameIsEncoded() = kotlinx.coroutines.runBlocking {
        val api = MetaApi(server.url("/").toString().trimEnd('/'), "tok", OkHttpClient())
        server.enqueue(MockResponse().setResponseCode(404))
        api.fetch("Orizont & Zefir", "Tu & eu", null)
        assertEquals("/api/v1/meta?title=Tu%20%26%20eu&artist=Orizont%20%26%20Zefir", server.takeRequest().path)
    }
}
