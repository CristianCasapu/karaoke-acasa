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

    private val one = """[{"id":"1","artist":"Orizont","title":"Acasă","same_artist":true,"preview":"Ești","extra":1,""" +
        """"lyrics":{"source":"versuri_ro","synced":false,"lines":[],"text":"Ești\nTu","url":"u","diacritics_restored":true,"extra":1}}]"""

    @Test
    fun versionsSendTokenAndQuery() = runTest {
        server.enqueue(MockResponse().setBody(one))
        val r = api.versions("Orizont", "Acasă", 214.5)
        val req = server.takeRequest()
        assertEquals("Bearer tok", req.getHeader("Authorization"))
        assertEquals("/api/v1/lyrics/versions?title=Acas%C4%83&artist=Orizont&duration=214.5", req.path)
        r as VersionsResult.Found
        assertEquals("Ești\nTu", r.versions.single().lyrics.text)
        assertTrue(r.versions.single().lyrics.diacritics_restored)
    }

    /**
     * Final review 2026-12-07 (#1): when the minute runs out the request is really cancelled; a blocked socket read
     * does not keep the search waiting for the server (a thread interrupt does not unblock it).
     */
    @Test
    fun aCutRequestStopsAtOnce() = kotlinx.coroutines.runBlocking {
        val slow = LyricsApi(server.url("/").toString().trimEnd('/'), "tok", OkHttpClient.Builder().readTimeout(30, TimeUnit.SECONDS).build())
        server.enqueue(MockResponse().setResponseCode(404).setHeadersDelay(4, TimeUnit.SECONDS))
        val start = System.nanoTime()
        val r = kotlinx.coroutines.withTimeoutOrNull(300) { slow.versions("Artistul", "Melodia", null) }
        val ms = (System.nanoTime() - start) / 1_000_000
        assertEquals(null, r)
        assertTrue("waited $ms ms", ms < 3_000)
    }

    /** Plan reparații A1: the raw file name goes along (ringtone-api 0.7.2 reads it at the AI step; 0.7.1 ignores it). */
    @Test
    fun rawTitleIsSentAndCapped() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(404))
        api.versions("Artistul", "Melodia", null, "Artistul - Melodia (negativ)")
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
        server.enqueue(MockResponse().setBody("[]"))
        assertEquals(VersionsResult.NotFound, api.versions(null, "x", null))
        assertEquals(VersionsResult.Failed(ApiResult.Unauthorized), api.versions(null, "x", null))
        assertTrue((api.versions(null, "x", null) as VersionsResult.Failed).problem is ApiResult.Error)
        assertEquals(VersionsResult.NotFound, api.versions(null, "x", null))
    }

    @Test
    fun timeoutAndBadJsonDoNotThrow() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        assertEquals(VersionsResult.Failed(ApiResult.Offline), api.versions(null, "x", null))
        server.enqueue(MockResponse().setBody("<html>"))
        assertTrue((api.versions(null, "x", null) as VersionsResult.Failed).problem is ApiResult.Error)
    }

    @Test
    fun unreachableServerIsOffline() = runTest {
        val dead = LyricsApi("http://127.0.0.1:1", "tok", client)
        assertEquals(VersionsResult.Failed(ApiResult.Offline), dead.versions(null, "x", null))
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

    /** Peer note 2026-12-09: 403 is a real key without the right; a premium key like that is not good, nor saved. */
    @Test
    fun aKeyWithoutTheRightIsNotGood() = runTest {
        server.enqueue(MockResponse().setBody("""{"status":"ok","version":"0.14.0"}"""))
        server.enqueue(MockResponse().setResponseCode(403))
        assertEquals(ConnCheck.BadToken, api.check())
    }

    /** Peer note 2026-12-09: a limit (429) or a server error says nothing about the key: neither good nor bad. */
    @Test
    fun aLimitOrServerErrorJudgesNothing() = runTest {
        for (code in listOf(429, 500, 503)) {
            server.enqueue(MockResponse().setBody("""{"status":"ok","version":"0.14.0"}"""))
            server.enqueue(MockResponse().setResponseCode(code))
            assertEquals("$code", ConnCheck.Offline, api.check())
        }
    }

    @Test
    fun versionsByTitleAndTheAiReading() = runTest {
        server.enqueue(MockResponse().setBody(
            """[{"id":"1","artist":"Lumenar","title":"Zefirul","same_artist":true,"preview":"Dacă zefirul","extra":1,
              "lyrics":{"source":"lrclib","synced":true,"lines":[{"start":1.0,"end":2.0,"text":"Dacă zefirul"}],"text":"Dacă zefirul"}}]"""
        ))
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"error":{"code":"LYRICS_NOT_FOUND"}}"""))
        server.enqueue(MockResponse().setBody("""{"artist":"Costel Vlăsceanu","title":"Hora din Vale","source":"ai","provider":"deepseek","model":"deepseek-flash"}"""))
        server.enqueue(MockResponse().setResponseCode(503))
        val found = api.versions(null, "Zefirul", null) as VersionsResult.Found
        assertEquals("/api/v1/lyrics/versions?title=Zefirul", server.takeRequest().path)
        assertEquals("Lumenar", found.versions.single().artist)
        assertTrue(found.versions.single().lyrics.synced)
        assertEquals(VersionsResult.NotFound, api.versions("A", "B", 10.0))
        assertEquals("/api/v1/lyrics/versions?title=B&artist=A&duration=10.0", server.takeRequest().path)
        assertEquals(ApiGuess("Costel Vlăsceanu", "Hora din Vale", "deepseek", "deepseek-flash"), api.parse("Costel Vlăsceanu Hora din Vale (Backing Track)"))
        assertTrue(server.takeRequest().path!!.startsWith("/api/v1/parse?name=Costel%20Vl%C4%83sceanu"))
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

    // ---- #54: ringtone-api 0.9.0 ----

    private fun version(id: Int, extraVersion: String = "", extraLyrics: String = "") =
        """{"id":"$id","artist":"Orizont","title":"Acasă","same_artist":true,"preview":"Ești"$extraVersion,""" +
            """"lyrics":{"source":"genius","synced":false,"lines":[],"text":"Ești\nTu","url":null$extraLyrics}}"""

    @Test
    fun versionsSendLyricistAndLanguage() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        api.versions("Orizont", "Acasă", 214.5, "Orizont - Acasa (karaoke)", "Ion Pop, Ana Pop")
        val req = server.takeRequest()
        assertTrue(req.path, req.path!!.contains("lyricist=Ion%20Pop%2C%20Ana%20Pop"))
        assertEquals("ro", req.getHeader("Accept-Language"))
    }

    @Test
    fun aBlankLyricistIsNotSentAndALongOneIsCut() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        api.versions(null, "Acasă", null, null, "  ")
        assertTrue(!server.takeRequest().path!!.contains("lyricist"))
        server.enqueue(MockResponse().setResponseCode(404))
        api.versions(null, "Acasă", null, null, "n".repeat(300))
        assertEquals("n".repeat(200), server.takeRequest().requestUrl!!.queryParameter("lyricist"))
    }

    @Test
    fun newFieldsAreRead() = runTest {
        val lyrics = ""","stanzas":[{"kind":"verse","label":"Strofa 1","lines":["Ești","Tu"],"line_ids":[]}],""" +
            """"structure_source":"none","lyricist":["Ion Pop"],"composer":["Ana Pop"],"credits_source":"page",""" +
            """"album":"Drum","year":1999,"language":"ro""""
        server.enqueue(MockResponse().setBody("[" + version(1, ""","match":"artist_title"""", lyrics) + "]"))
        val found = api.versions("Orizont", "Acasă", null) as VersionsResult.Found
        assertTrue(found.versions[0].sureMatch)
        assertTrue(found.versions[0].lyrics.stanzas != null)
        assertTrue(found.versions[0].lyrics.lyricist != null)
        assertEquals("Ești\nTu", found.versions[0].lyrics.text)
    }

    @Test
    fun aBadlyShapedNewFieldKeepsTheLyrics() = runTest {
        val lyrics = ""","stanzas":"x","year":"1999","lyricist":"Ion Pop","composer":{"a":1},"credits_source":5,"album":["x"]"""
        server.enqueue(MockResponse().setBody("[" + version(1, ""","match":7""", lyrics) + "]"))
        val found = api.versions("Orizont", "Acasă", null) as VersionsResult.Found
        assertEquals("Ești\nTu", found.versions[0].lyrics.text)
        assertTrue(!found.versions[0].sureMatch)
    }

    @Test
    fun anOldServerAnswerStillReads() = runTest {
        server.enqueue(MockResponse().setBody("[" + version(1) + "]"))
        val found = api.versions("Orizont", "Acasă", null) as VersionsResult.Found
        assertEquals(1, found.versions.size)
        assertTrue(!found.versions[0].sureMatch)
        assertEquals(null, found.versions[0].lyrics.stanzas)
    }

    @Test
    fun onlyTheArtistTitleMatchIsSure() = runTest {
        server.enqueue(MockResponse().setBody("[" + listOf("title_only", "canonical", "ai", "artist_title").mapIndexed { i, m ->
            version(i, ""","match":"$m"""")
        }.joinToString(",") + "]"))
        val found = api.versions("Orizont", "Acasă", null) as VersionsResult.Found
        assertEquals(listOf(false, false, false, true), found.versions.map { it.sureMatch })
    }

    @Test
    fun atMostTwelveVersions() = runTest {
        server.enqueue(MockResponse().setBody("[" + (1..15).joinToString(",") { version(it) } + "]"))
        val found = api.versions(null, "Acasă", null) as VersionsResult.Found
        assertEquals((1..12).map { it.toString() }, found.versions.map { it.id })
    }

    /** Review finding 12: the window keys its cards by id; the same id twice must not reach it (it would crash). */
    @Test
    fun versionsWithTheSameIdAreGivenOnce() = runTest {
        server.enqueue(MockResponse().setBody(
            """[{"id":"7","title":"Acasă","lyrics":{"source":"lrclib","synced":false,"text":"Unu"}},""" +
                """{"id":"7","title":"Acasă","lyrics":{"source":"genius","synced":false,"text":"Doi"}},""" +
                """{"id":"8","title":"Acasă","lyrics":{"source":"genius","synced":false,"text":"Trei"}}]""",
        ))
        val r = api.versions("Orizont", "Acasă", 200.0, null) as VersionsResult.Found
        assertEquals(listOf("7", "8"), r.versions.map { it.id })
        assertEquals("Unu", r.versions.first().lyrics.text)
    }

    /** #57, ringtone-api 0.10.0: every version carries the `ref` of its text; one corrected by the owner, `revised_at`. */
    @Test
    fun versionsCarryTheirRefAndRevision() = runTest {
        server.enqueue(MockResponse().setBody(
            """[{"id":"1","lyrics":{"source":"user","synced":false,"text":"Unu\nDoi","url":null,"ref":"9f2c41d07a3b5e68","revised_at":"2026-12-09T10:00:00Z"}},""" +
                """{"id":"2","lyrics":{"source":"genius","synced":false,"text":"Trei"}}]""",
        ))
        val v = (api.versions("Orizont", "Acasă", null) as VersionsResult.Found).versions
        assertEquals("9f2c41d07a3b5e68", v[0].lyrics.ref)
        assertEquals("2026-12-09T10:00:00Z", v[0].lyrics.revised_at)
        assertEquals(null, v[1].lyrics.ref)
        assertEquals(null, v[1].lyrics.revised_at)
    }

    /** Audit 2026-12-09: "X & Y" must reach the server whole; an "&" let through would cut the artist in two. */
    @Test
    fun anAmpersandInANameIsEncoded() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        api.versions("Orizont & Zefir", "Tu & eu", 200.0, "Orizont & Zefir - Tu & eu")
        assertEquals(
            "/api/v1/lyrics/versions?title=Tu%20%26%20eu&artist=Orizont%20%26%20Zefir&duration=200.0&raw_title=Orizont%20%26%20Zefir%20-%20Tu%20%26%20eu",
            server.takeRequest().path,
        )
    }

    /** Audit: the server's limits (title and artist 200, duration 3600) are kept, so a long name is not a 422. */
    @Test
    fun theServersLimitsAreKept() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        api.versions("a".repeat(250), "t".repeat(250), 4000.0)
        val url = server.takeRequest().requestUrl!!
        assertEquals(200, url.queryParameter("title")!!.length)
        assertEquals(200, url.queryParameter("artist")!!.length)
        assertEquals(null, url.queryParameter("duration"))
    }

    /** Audit: a busy or refusing server is not "nothing found". */
    @Test
    fun busyAndForbiddenAreToldApart() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "30"))
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(403))
        assertEquals(VersionsResult.Failed(ApiResult.Busy(30)), api.versions("A", "T", null))
        assertEquals(VersionsResult.Failed(ApiResult.Busy(null)), api.versions("A", "T", null))
        assertEquals(VersionsResult.Failed(ApiResult.Forbidden), api.versions("A", "T", null))
    }
}
