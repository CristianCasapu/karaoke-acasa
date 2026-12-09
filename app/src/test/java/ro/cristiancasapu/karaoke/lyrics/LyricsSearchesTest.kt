package ro.cristiancasapu.karaoke.lyrics

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ro.cristiancasapu.karaoke.progress.ServerActivity
import java.util.concurrent.TimeUnit

/**
 * #58 (owner, 2026-12-09): the lyrics search tells what it is doing. `POST /lyrics/searches`, then
 * `GET /lyrics/searches/{id}` every second; a server without the route is asked the old way, so the lyrics
 * never depend on the new form.
 */
class LyricsSearchesTest {
    private val server = MockWebServer().apply { start() }
    private val client = OkHttpClient.Builder().readTimeout(2, TimeUnit.SECONDS).build()
    private fun api() = LyricsApi(server.url("/").toString().trimEnd('/'), "tok", client, pause = {})
    private val seen = mutableListOf<ServerActivity>()

    @After fun stop() = server.shutdown()

    private val versions = """[{"id":"1","artist":"Orizont","title":"Acasă","lyrics":{"source":"lrclib","synced":false,"text":"Unu\nDoi","ref":"aaaa"},"timing_fits":false}]"""
    private fun state(status: String, activity: String = "null", versions: String = "null", error: String = "null") =
        MockResponse().setBody("""{"id":"s1","status":"$status","activity":$activity,"versions":$versions,"error":$error}""")

    private suspend fun search(a: LyricsApi = api()) = a.versionsStepped("Orizont & Zefir", "Acasă", 214.5, "Orizont - Acasa", "Ion") { seen += it }

    @Test
    fun theSearchIsFollowedStepByStep() = runBlocking {
        server.enqueue(state("running", """{"stage":"meta","step":1,"steps":6,"progress":5,"eta_seconds":20}""").setResponseCode(202))
        server.enqueue(state("running", """{"stage":"artist_title","detail":"diacritics","step":3,"steps":6,"progress":40,"eta_seconds":12,"found":1}"""))
        server.enqueue(state("done", """{"stage":"done","progress":100}""", versions))
        val r = search() as VersionsResult.Found
        assertEquals("Unu\nDoi", r.versions.single().lyrics.text)
        assertEquals(false, r.versions.single().timingFits)
        assertEquals(listOf("meta", "artist_title", "done"), seen.map { it.stage })
        assertEquals(1, seen[1].found)
        val post = server.takeRequest()
        assertEquals("POST", post.method)
        assertEquals("/api/v1/lyrics/searches", post.path)
        assertEquals("Bearer tok", post.getHeader("Authorization"))
        val body = Json.parseToJsonElement(post.body.readUtf8()).jsonObject
        assertEquals("Orizont & Zefir", body["artist"]!!.jsonPrimitive.content)
        assertEquals("Acasă", body["title"]!!.jsonPrimitive.content)
        assertEquals(214.5, body["duration"]!!.jsonPrimitive.content.toDouble(), 0.001)
        assertEquals("Orizont - Acasa", body["raw_title"]!!.jsonPrimitive.content)
        assertEquals("Ion", body["lyricist"]!!.jsonPrimitive.content)
        assertEquals("/api/v1/lyrics/searches/s1", server.takeRequest().path)
        assertEquals("GET", server.takeRequest().method)
    }

    /** The server of today: no such route. The old request is made, and the new one is not tried again. */
    @Test
    fun aServerWithoutTheRouteIsAskedTheOldWay() = runBlocking {
        val a = api()
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"detail":"Not Found"}"""))
        server.enqueue(MockResponse().setBody(versions))
        server.enqueue(MockResponse().setBody(versions))
        assertTrue(search(a) is VersionsResult.Found)
        assertTrue(search(a) is VersionsResult.Found)
        assertEquals("POST", server.takeRequest().method)
        repeat(2) { assertTrue(server.takeRequest().path!!.startsWith("/api/v1/lyrics/versions?title=Acas%C4%83&artist=Orizont%20%26%20Zefir")) }
        assertEquals(3, server.requestCount)
        assertTrue(seen.isEmpty())
    }

    @Test
    fun methodNotAllowedIsAnOldServerToo() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(405))
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"error":{"code":"LYRICS_NOT_FOUND"}}"""))
        assertEquals(VersionsResult.NotFound, search())
    }

    @Test
    fun nothingFoundIsNotAnError() = runBlocking {
        server.enqueue(state("running").setResponseCode(202))
        server.enqueue(state("failed", error = """{"code":"LYRICS_NOT_FOUND","message":"x"}"""))
        assertEquals(VersionsResult.NotFound, search())
        server.enqueue(state("done", versions = "[]").setResponseCode(202))
        assertEquals(VersionsResult.NotFound, search())
    }

    /**
     * Review of #58: the new form never loses lyrics the old route would give. Refused at the start (the server
     * takes four searches at a time), lost by a restart, or broken on the server: the old request is made.
     */
    @Test
    fun whenTheSteppedSearchCannotGoOnTheOldRouteIsAsked() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "5"))
        server.enqueue(MockResponse().setBody(versions))
        assertTrue(search() is VersionsResult.Found)
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "20"))
        assertEquals(VersionsResult.Failed(ApiResult.Busy(20)), search())
        server.enqueue(state("running").setResponseCode(202))
        server.enqueue(state("failed", error = """{"code":"INTERNAL","message":"x"}"""))
        server.enqueue(MockResponse().setBody(versions))
        assertTrue(search() is VersionsResult.Found)
        server.enqueue(state("running").setResponseCode(202))
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setBody(versions))
        assertTrue(search() is VersionsResult.Found)
        // The route is still there: the next search is stepped again.
        server.enqueue(state("done", versions = versions).setResponseCode(202))
        assertTrue(search() is VersionsResult.Found)
        repeat(10) { server.takeRequest() }
        assertEquals("POST", server.takeRequest().method)
    }

    @Test
    fun aKeyThatIsRefusedIsNotTriedTwice() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401))
        assertEquals(VersionsResult.Failed(ApiResult.Unauthorized), search())
        server.enqueue(MockResponse().setResponseCode(403))
        assertEquals(VersionsResult.Failed(ApiResult.Forbidden), search())
        assertEquals(2, server.requestCount)
    }

    /** One version the app cannot read does not take the others with it. */
    @Test
    fun aBadVersionDoesNotLoseTheOthers() = runBlocking {
        val mixed = """[{"id":"0","lyrics":7}, 5, ${versions.trim('[', ']')}]"""
        server.enqueue(state("done", versions = mixed).setResponseCode(202))
        assertEquals("Unu\nDoi", (search() as VersionsResult.Found).versions.single().lyrics.text)
    }

    /** Near its end the search is asked more often, so the answer is not left waiting for the next second. */
    @Test
    fun nearTheEndTheServerIsAskedSooner() = runBlocking {
        val pauses = mutableListOf<Long>()
        val a = LyricsApi(server.url("/").toString().trimEnd('/'), "tok", client, pause = { pauses += it })
        server.enqueue(state("running", """{"stage":"artist_title","progress":10,"eta_seconds":20}""").setResponseCode(202))
        server.enqueue(state("running", """{"stage":"credits","progress":95,"eta_seconds":1}"""))
        server.enqueue(state("done", versions = versions))
        assertTrue(a.versionsStepped("A", "T", null, null, null) {} is VersionsResult.Found)
        assertEquals(listOf(1000L, 300L), pauses)
    }

    /** One answer that cannot be read does not end the search: the next one may be fine. */
    @Test
    fun aBadAnswerInTheMiddleIsAskedAgain() = runBlocking {
        server.enqueue(state("running").setResponseCode(202))
        server.enqueue(MockResponse().setBody("<html>"))
        server.enqueue(MockResponse().setResponseCode(502))
        server.enqueue(state("done", versions = versions))
        assertTrue(search() is VersionsResult.Found)
    }

    /** Leaving the song stops the search on the server too. */
    @Test
    fun aSearchThatIsLeftIsDeleted() = runBlocking {
        val slow = LyricsApi(server.url("/").toString().trimEnd('/'), "tok", client, pause = { kotlinx.coroutines.delay(it) })
        server.enqueue(state("running").setResponseCode(202))
        repeat(5) { server.enqueue(state("running")) }
        server.enqueue(MockResponse().setResponseCode(204))
        val r = kotlinx.coroutines.withTimeoutOrNull(300) { slow.versionsStepped("A", "T", null, null, null) {} }
        assertEquals(null, r)
        var last = server.takeRequest(2, TimeUnit.SECONDS)
        while (last != null && last.method != "DELETE") last = server.takeRequest(2, TimeUnit.SECONDS)
        assertEquals("/api/v1/lyrics/searches/s1", last!!.path)
    }

    /** A search that never ends on the server ends here: the owner's minute. */
    @Test
    fun theSearchHasAnEnd() = runBlocking {
        var clock = 0L
        val a = LyricsApi(server.url("/").toString().trimEnd('/'), "tok", client, pause = { clock += it }, now = { clock })
        server.enqueue(state("running").setResponseCode(202))
        repeat(200) { server.enqueue(state("running")) }
        val r = a.versionsStepped("A", "T", null, null, null) {}
        assertTrue((r as VersionsResult.Failed).problem is ApiResult.Error)
        assertTrue("asked ${server.requestCount} times", server.requestCount in 30..90)
    }


    /** `GET /activity/stats`: how long each step usually takes on the server, for the estimate before its first answer. */
    @Test
    fun theServersStatisticsAreRead() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"stages":[
            {"kind":"search","stage":"artist_title","machine":null,"per_minute":false,"samples":20,"share":1.0,"p50_seconds":3.0,"p90_seconds":6.0},
            {"kind":"search","stage":"title_only","machine":null,"per_minute":false,"samples":9,"share":0.5,"p50_seconds":4.0,"p90_seconds":8.0},
            {"kind":"instrumental","stage":"separating","machine":null,"per_minute":true,"samples":12,"share":1.0,"p50_seconds":20.0,"p90_seconds":30.0},
            {"kind":"instrumental","stage":"separating","machine":"windows","per_minute":true,"samples":12,"share":1.0,"p50_seconds":90.0,"p90_seconds":99.0},
            {"kind":"instrumental","stage":"encode","machine":null,"per_minute":false,"samples":0,"share":1.0,"p50_seconds":5.0,"p90_seconds":6.0},
            {"kind":"job","stage":"x","share":"mult","p50_seconds":null}, 7, {"kind":"job"}
        ], "nou": 1}"""))
        val st = api().activityStats()!!
        assertEquals("/api/v1/activity/stats", server.takeRequest().path)
        // The sum of what each step usually takes, weighed by how often the work goes through it.
        assertEquals(5.0, st.typical("search", minutes = 3.0)!!, 0.01)
        // Per minute of music where the server says so; the rows of one machine are left out when there is a general one.
        assertEquals(65.0, st.typical("instrumental", minutes = 3.0)!!, 0.01)
        assertEquals(null, st.typical("job", minutes = 3.0))
        assertEquals(null, st.typical("transcription", minutes = 3.0))
        // A server without the route, or an answer that cannot be read: no statistics, never an error.
        server.enqueue(MockResponse().setResponseCode(404))
        assertEquals(null, api().activityStats())
        server.enqueue(MockResponse().setBody("<html>"))
        assertEquals(null, api().activityStats())
    }
}
