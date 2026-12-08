package ro.cristiancasapu.karaoke.contrib

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.concurrent.TimeUnit

/** #57: the two calls of ringtone-api 0.10.0, on the form the server session gave (2026-12-09). */
class ContribApiTest {
    private val server = MockWebServer().apply { start() }
    private val client = OkHttpClient.Builder().readTimeout(1, TimeUnit.SECONDS).build()
    private val api = ContribApi(server.url("/").toString().trimEnd('/'), "tok", "0f8fad5b-d9cb-469f-a165-70867728950e", client)

    @After fun stop() = server.shutdown()

    private suspend fun contribute() = api.contribute("Orizont", "Norii tăi", 201.5, "Orizont - Norii tăi", "Unu\nDoi\n\nTrei\nPatru")

    @Test
    fun aContributionGoesWithTheInstallAndItsText() = runTest {
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"id":7,"status":"stored","ref":"9f2c41d07a3b5e68"}"""))
        assertEquals(Sent.Ok("9f2c41d07a3b5e68"), contribute())
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/api/v1/lyrics/contributions", req.path)
        assertEquals("Bearer tok", req.getHeader("Authorization"))
        assertEquals("0f8fad5b-d9cb-469f-a165-70867728950e", req.getHeader("X-Install-Id"))
        val body = Json.parseToJsonElement(req.body.readUtf8()).jsonObject
        assertEquals("Orizont", body["artist"]!!.jsonPrimitive.content)
        assertEquals("Norii tăi", body["title"]!!.jsonPrimitive.content)
        assertEquals(201.5, body["duration"]!!.jsonPrimitive.content.toDouble(), 0.001)
        assertEquals("Orizont - Norii tăi", body["raw_title"]!!.jsonPrimitive.content)
        assertEquals("Unu\nDoi\n\nTrei\nPatru", body["text"]!!.jsonPrimitive.content)
        assertFalse("lines" in body)
    }

    @Test
    fun notNeededIsAnAnswerToo() = runTest {
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"id":null,"status":"not_needed","ref":null}"""))
        assertEquals(Sent.Ok(null), contribute())
    }

    @Test
    fun theServersRefusalsAreToldApart() = runTest {
        server.enqueue(MockResponse().setResponseCode(422).setBody("""{"error":{"code":"VALIDATION"}}"""))
        server.enqueue(MockResponse().setResponseCode(403))
        server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "120"))
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(405))
        server.enqueue(MockResponse().setResponseCode(401))
        assertEquals(Sent.Drop, contribute())
        assertEquals(Sent.Blocked, contribute())
        assertEquals(Sent.Later(120), contribute())
        // A server without the routes yet, or without its database: the entry waits.
        assertEquals(Sent.Later(null), contribute())
        assertEquals(Sent.Later(null), contribute())
        assertEquals(Sent.Later(null), contribute())
        assertEquals(Sent.Later(null), contribute())
    }

    @Test
    fun anAnswerThatCannotBeReadIsGarbled() = runTest {
        server.enqueue(MockResponse().setResponseCode(201).setBody("<html>"))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"id":1}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""[1,2]"""))
        assertEquals(Sent.Garbled, contribute())
        assertEquals(Sent.Garbled, contribute())
        assertEquals(Sent.Garbled, contribute())
    }

    @Test
    fun noNetworkMeansLater() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertEquals(Sent.Later(null), contribute())
        assertEquals(Sent.Later(null), ContribApi("nu e adresă", "tok", "x", client).report(null, "T", null, null, "wrong_text"))
    }

    /** Lyrics saved before the server gave refs: the report says so with nulls, it invents nothing. */
    @Test
    fun aReportOfOldLyricsSendsNulls() = runTest {
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"status":"duplicate"}"""))
        assertEquals(Sent.Ok(null), api.report(null, "Norii tăi", null, null, "wrong_song"))
        val req = server.takeRequest()
        assertEquals("/api/v1/lyrics/reports", req.path)
        assertEquals("0f8fad5b-d9cb-469f-a165-70867728950e", req.getHeader("X-Install-Id"))
        val body = Json.parseToJsonElement(req.body.readUtf8()).jsonObject
        assertEquals(JsonNull, body["artist"])
        assertEquals(JsonNull, body["source"])
        assertEquals(JsonNull, body["ref"])
        assertEquals(JsonNull, body["note"])
        assertEquals("wrong_song", body["reason"]!!.jsonPrimitive.content)
    }

    @Test
    fun aReportNamesTheVersion() = runTest {
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"status":"stored"}"""))
        api.report("Orizont", "Norii tăi", "genius", "aaaa", "bad_timing")
        val body = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals("genius", body["source"]!!.jsonPrimitive.content)
        assertEquals("aaaa", body["ref"]!!.jsonPrimitive.content)
    }
}
