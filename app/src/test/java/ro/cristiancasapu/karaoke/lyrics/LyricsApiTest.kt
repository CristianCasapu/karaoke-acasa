package ro.cristiancasapu.karaoke.lyrics

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class LyricsApiTest {
    private val server = MockWebServer().apply { start() }
    private val client = OkHttpClient.Builder().readTimeout(1, TimeUnit.SECONDS).build()
    private val api = LyricsApi(server.url("/").toString().trimEnd('/'), "tok", client)

    @After fun stop() = server.shutdown()

    @Test
    fun foundSendsTokenAndQuery() = runTest {
        server.enqueue(MockResponse().setBody(
            """{"source":"versuri_ro","synced":false,"lines":[],"text":"Ești\nTu","url":"u","diacritics_restored":true,"extra":1}"""
        ))
        val r = api.fetch("Holograf", "Acasă", 214.5)
        val req = server.takeRequest()
        assertEquals("Bearer tok", req.getHeader("Authorization"))
        assertEquals("/api/v1/lyrics?title=Acas%C4%83&artist=Holograf&duration=214.5", req.path)
        r as ApiResult.Found
        assertEquals("Ești\nTu", r.lyrics.text)
        assertTrue(r.lyrics.diacritics_restored)
    }

    @Test
    fun statusCodesMapToResults() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"error":{"code":"LYRICS_NOT_FOUND"}}"""))
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(500))
        assertEquals(ApiResult.NotFound, api.fetch(null, "x", null))
        assertEquals(ApiResult.Unauthorized, api.fetch(null, "x", null))
        assertTrue(api.fetch(null, "x", null) is ApiResult.Error)
    }

    @Test
    fun timeoutAndBadJsonDoNotThrow() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        assertEquals(ApiResult.Offline, api.fetch(null, "x", null))
        server.enqueue(MockResponse().setBody("<html>"))
        assertTrue(api.fetch(null, "x", null) is ApiResult.Error)
    }

    @Test
    fun unreachableServerIsOffline() = runTest {
        val dead = LyricsApi("http://127.0.0.1:1", "tok", client)
        assertEquals(ApiResult.Offline, dead.fetch(null, "x", null))
    }

    @Test
    fun connectionCheck() = runTest {
        server.enqueue(MockResponse().setBody("""{"status":"ok","version":"0.3.0"}"""))
        server.enqueue(MockResponse().setResponseCode(404))
        assertEquals(ConnCheck.Ok("0.3.0"), api.check())
        assertEquals("/api/v1/health", server.takeRequest().path)
        val auth = server.takeRequest()
        assertTrue(auth.path!!.startsWith("/api/v1/jobs/"))
        assertEquals("Bearer tok", auth.getHeader("Authorization"))
        server.enqueue(MockResponse().setBody("""{"status":"ok","version":"0.3.0"}"""))
        server.enqueue(MockResponse().setResponseCode(401))
        assertEquals(ConnCheck.BadToken, api.check())
        assertEquals(ConnCheck.Offline, LyricsApi("http://127.0.0.1:1", "tok", client).check())
    }
}
