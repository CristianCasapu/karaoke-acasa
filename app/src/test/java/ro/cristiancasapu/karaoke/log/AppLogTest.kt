package ro.cristiancasapu.karaoke.log

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppLogTest {
    @get:Rule val tmp = TemporaryFolder()
    private val sent = mutableListOf<List<LogEvent>>()
    private var accept = true

    @Before fun start() = AppLog.init(tmp.root, autoFlush = false) { events -> sent += events; accept }

    @After fun stop() = AppLog.reset()

    private fun file() = tmp.root.resolve("log/events.jsonl")

    @Test
    fun logIsCappedAt5MB() {
        assertEquals(5L * 1024 * 1024, AppLog.MAX_BYTES)
        AppLog.maxBytes = 20_000
        repeat(400) { AppLog.i("test", "eveniment numărul $it " + "x".repeat(80)) }
        assertTrue(file().length() <= 20_000)
        val lines = file().readLines()
        assertTrue(lines.last().contains("numărul 399"))
        assertFalse(lines.first().contains("numărul 0 "))
    }

    @Test
    fun flushDeletesOnlyWhatWasAccepted() = runTest {
        repeat(3) { AppLog.i("test", "e$it") }
        accept = false
        AppLog.flush()
        assertEquals(3, file().readLines().size)
        accept = true
        AppLog.flush()
        assertEquals(0, file().readLines().count { it.isNotBlank() })
        assertEquals(listOf("e0", "e1", "e2"), sent.last().map { it.msg })
    }

    @Test
    fun flushSendsAtMost500PerBatch() = runTest {
        repeat(1200) { AppLog.d("test", "e$it") }
        AppLog.flush()
        assertEquals(listOf(500, 500, 200), sent.map { it.size })
    }

    @Test
    fun secretsNeverWritten() {
        AppLog.w("api", "cerere", mapOf("token" to "abc123", "nested" to mapOf("Authorization" to "Bearer zz", "ok" to 1), "lyrics" to "vers", "kind" to "Zefirul"))
        val text = file().readText()
        assertFalse(text.contains("abc123"))
        assertFalse(text.contains("Bearer zz"))
        assertFalse(text.contains("vers\""))
        assertTrue(text.contains("Zefirul"))
        assertTrue(text.contains("\"ok\":1"))
    }

    /** Owner 2026-12-07: telemetry carries counts, never the names or paths of the songs. */
    @Test
    fun songNamesNeverWritten() {
        AppLog.i("cleanup", "RENAMED", mapOf("from" to "/m/Artistul Unu - Melodia Unu.mp3", "to" to "Melodia Doi.mp3", "files" to 3))
        AppLog.i("lyrics", "gata", mapOf("label" to "Caut versurile · Melodia Trei", "result" to "Melodia Patru", "ok" to true))
        AppLog.i("meta", "cerere", mapOf("path" to "/m/x", "name" to "Melodia Cinci", "title" to "Melodia Șase", "artist" to "Artistul Șapte", "query" to "Melodia Opt"))
        val text = file().readText()
        assertFalse(text, text.contains("Melodia"))
        assertFalse(text, text.contains("Artistul"))
        assertFalse(text, text.contains("/m/"))
        assertTrue(text.contains("\"files\":3"))
        assertTrue(text.contains("\"ok\":true"))
    }

    /** Final review 2026-12-07: exception texts carry file names („există deja: Melodia Unu.mp3”); only the class goes out. */
    @Test
    fun errorsCarryOnlyTheExceptionClass() {
        AppLog.e("move", "eroare", mapOf("error" to java.io.IOException("există deja: Melodia Unu.mp3").toString(), "ms" to 5))
        AppLog.e("move", "eroare", mapOf("error" to java.io.FileNotFoundException("/m/Melodia Doi.mp3 (No such file)")))
        val text = file().readText()
        assertFalse(text, text.contains("Melodia"))
        assertFalse(text, text.contains("/m/"))
        assertTrue(text, text.contains("IOException"))
        assertTrue(text, text.contains("FileNotFoundException"))
        assertTrue(text.contains("\"ms\":5"))
    }

    /** A crash's stack keeps classes and lines, without the messages that may name a song. */
    @Test
    fun crashStackHasNoMessages() {
        AppLog.crashHandler()
        val boom = IllegalStateException("nu pot citi /m/Melodia Trei.mp3", java.io.IOException("Melodia Patru.mp3"))
        runCatching { Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), boom) }
        val text = file().readText()
        assertFalse(text, text.contains("Melodia"))
        assertTrue(text, text.contains("IllegalStateException"))
        assertTrue(text, text.contains("AppLogTest"))
    }

    @Test
    fun crashIsLoggedAndSentNextStart() = runTest {
        var previous: Throwable? = null
        Thread.setDefaultUncaughtExceptionHandler { _, e -> previous = e }
        AppLog.crashHandler()
        val boom = IllegalStateException("bum")
        Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), boom)
        assertEquals(boom, previous)
        AppLog.reset()
        AppLog.init(tmp.root, autoFlush = false) { events -> sent += events; true }
        AppLog.flush()
        val crash = sent.flatten().single { it.cat == "crash" }
        assertEquals("error", crash.level)
        assertTrue(crash.msg, crash.msg.contains("IllegalStateException"))
        assertTrue("the message may name a song: only the class goes out", !crash.msg.contains("bum"))
    }

    @Test
    fun telemetryApiPostsDeviceAndEvents() = runTest {
        val server = MockWebServer().apply { start() }
        try {
            server.enqueue(MockResponse().setResponseCode(204))
            server.enqueue(MockResponse().setResponseCode(500))
            val api = TelemetryApi(server.url("/").toString().trimEnd('/'), "tok", OkHttpClient())
            val ev = listOf(LogEvent("2026-12-07T08:00:00Z", "info", "t", "m"))
            assertTrue(api.send(Device("Pixel", "14", "0.6.0", "id1"), ev))
            val req = server.takeRequest()
            assertEquals("/api/v1/telemetry", req.path)
            assertEquals("Bearer tok", req.getHeader("Authorization"))
            assertTrue(req.body.readUtf8().contains("\"install_id\":\"id1\""))
            assertFalse(api.send(Device("Pixel", "14", "0.6.0", "id1"), ev))
        } finally {
            server.shutdown()
        }
    }
}
