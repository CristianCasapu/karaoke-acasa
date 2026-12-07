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
        val r = api.fetch("Orizont", "Acasă", 214.5)
        val req = server.takeRequest()
        assertEquals("Bearer tok", req.getHeader("Authorization"))
        assertEquals("/api/v1/lyrics?title=Acas%C4%83&artist=Orizont&duration=214.5", req.path)
        r as ApiResult.Found
        assertEquals("Ești\nTu", r.lyrics.text)
        assertTrue(r.lyrics.diacritics_restored)
    }

    /** Plan reparații A1: the raw file name goes along (ringtone-api 0.7.2 reads it at the AI step; 0.7.1 ignores it). */
    @Test
    fun rawTitleIsSentAndCapped() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(404))
        api.fetch("Artistul", "Melodia", null, "Artistul - Melodia (negativ)")
        assertTrue(server.takeRequest().path!!.endsWith("&raw_title=Artistul%20-%20Melodia%20%28negativ%29"))
        api.versions(null, "Melodia", null, "x".repeat(400))
        val q = server.takeRequest().requestUrl!!
        assertEquals(300, q.queryParameter("raw_title")!!.length)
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

    @Test
    fun versionsByTitleAndTheAiReading() = runTest {
        server.enqueue(MockResponse().setBody(
            """[{"id":"1","artist":"Lumenar","title":"Zefirul","same_artist":true,"preview":"Dacă zefirul","extra":1,
              "lyrics":{"source":"lrclib","synced":true,"lines":[{"start":1.0,"end":2.0,"text":"Dacă zefirul"}],"text":"Dacă zefirul"}}]"""
        ))
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"error":{"code":"LYRICS_NOT_FOUND"}}"""))
        server.enqueue(MockResponse().setBody("""{"artist":"Constantin Enache","title":"Hora ca la Craiova","source":"ai","provider":"deepseek","model":"deepseek-flash"}"""))
        server.enqueue(MockResponse().setResponseCode(503))
        val found = api.versions(null, "Zefirul", null) as VersionsResult.Found
        assertEquals("/api/v1/lyrics/versions?title=Zefirul", server.takeRequest().path)
        assertEquals("Lumenar", found.versions.single().artist)
        assertTrue(found.versions.single().lyrics.synced)
        assertEquals(VersionsResult.NotFound, api.versions("A", "B", 10.0))
        assertEquals("/api/v1/lyrics/versions?title=B&artist=A&duration=10.0", server.takeRequest().path)
        assertEquals(ApiGuess("Constantin Enache", "Hora ca la Craiova", "deepseek", "deepseek-flash"), api.parse("Constantin Enache Hora ca la Craiova (Backing Track)"))
        assertTrue(server.takeRequest().path!!.startsWith("/api/v1/parse?name=Constantin%20Enache"))
        assertEquals(null, api.parse("YouTube"))
    }

    @Test
    fun parseBatchSendsJsonAndReadsStatuses() = runTest {
        server.enqueue(MockResponse().setBody(
            """{"items":[{"name":"a b","status":"ok","artist":"A","title":"B","provider":"deepseek","model":"m"},{"name":"x","status":"unreadable"}]}"""
        ))
        val r = api.parseBatch(listOf("a b", "x")) as BatchResult.Items
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/api/v1/parse/batch", req.path)
        assertEquals("Bearer tok", req.getHeader("Authorization"))
        assertEquals("""{"names":["a b","x"]}""", req.body.readUtf8())
        assertEquals(listOf("ok", "unreadable"), r.items.map { it.status })
        assertEquals("A" to "B", r.items[0].artist to r.items[0].title)
    }

    @Test
    fun parseBatch503IsUnavailable() = runTest {
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"error":{"code":"AI_UNAVAILABLE"}}"""))
        assertEquals(BatchResult.Unavailable, api.parseBatch(listOf("x")))
        server.enqueue(MockResponse().setResponseCode(401))
        assertEquals(BatchResult.Failed(ApiResult.Unauthorized), api.parseBatch(listOf("x")))
    }
}
