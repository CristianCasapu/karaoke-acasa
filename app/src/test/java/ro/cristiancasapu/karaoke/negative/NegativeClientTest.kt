package ro.cristiancasapu.karaoke.negative

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ro.cristiancasapu.karaoke.lyrics.Lrc
import java.io.File

class NegativeClientTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = MockWebServer().apply { start() }
    private val neg = NegativeClient(server.url("/").toString().trimEnd('/'), "tok", OkHttpClient(), pause = {})
    private val link = "https://music.youtube.com/watch?v=abcdefghijk&si=x"

    @After fun stop() = server.shutdown()

    private fun job(status: String, extra: String = "") =
        MockResponse().setBody("""{"id":"j1","status":"$status","progress":50,"meta":{"title":"Zefirul","artist":"Lumenar"}$extra}""")

    private val lyrics = ""","lyrics":{"source":"lrclib","synced":true,"lines":[{"start":1.0,"end":2.0,"text":"Unu"},{"start":3.5,"end":4.0,"text":"Doi"}],"text":"Unu\nDoi"}"""

    @Test
    fun fullFlowSavesTheNegativeWithLyricsNextToIt() = runTest {
        server.enqueue(job("queued").setResponseCode(202))
        server.enqueue(job("downloading"))
        server.enqueue(job("done", lyrics))
        server.enqueue(job("done", lyrics + ""","instrumental":{"status":"queued","progress":0}""").setResponseCode(202))
        server.enqueue(job("done", lyrics + ""","instrumental":{"status":"separating","progress":40}"""))
        server.enqueue(job("done", lyrics + ""","instrumental":{"status":"done","progress":100}"""))
        server.enqueue(
            MockResponse().setBody("AUDIO")
                .setHeader("Content-Disposition", "attachment; filename*=UTF-8''Lumenar%20-%20Zefirul%20%28negativ%29.m4a"),
        )
        server.enqueue(MockResponse().setBody("ORIGINAL"))
        val stages = mutableListOf<NegStage>()
        val r = neg.create(link, tmp.root) { stages += it }
        r as NegStage.Done
        assertEquals("Lumenar - Zefirul (negativ).m4a", r.file.name)
        assertEquals("AUDIO", r.file.readText())
        val lrc = File(tmp.root, "Lumenar - Zefirul (negativ).lrc")
        assertEquals(listOf(1000L, 3500L), Lrc.parse(lrc.readText()).lines.map { it.timeMs })
        assertTrue(NegStage.Separating(40) in stages)
        assertTrue(stages.first() is NegStage.Downloading)
        val first = server.takeRequest()
        assertEquals("POST", first.method)
        assertEquals("/api/v1/jobs", first.path)
        assertEquals("""{"query":"$link"}""", first.body.readUtf8())
        assertEquals("Bearer tok", first.getHeader("Authorization"))
    }

    @Test
    fun failedJobReportsTheServerMessage() = runTest {
        server.enqueue(job("queued").setResponseCode(202))
        server.enqueue(MockResponse().setBody("""{"id":"j1","status":"failed","error":{"code":"DOWNLOAD_FAILED","message":"Nu am putut descărca."}}"""))
        val r = neg.create(link, tmp.root) {}
        assertEquals(NegStage.Failed(NegError.SERVER, "Nu am putut descărca."), r)
        assertEquals(0, tmp.root.list()!!.size)
    }

    @Test
    fun linkThatIsNotYouTubeIsRefusedWithoutAnyRequest() = runTest {
        assertEquals(NegError.BAD_LINK, (neg.create("https://vimeo.com/1", tmp.root) {} as NegStage.Failed).error)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun interruptedDownloadLeavesNoFile() = runTest {
        server.enqueue(job("done").setResponseCode(200))
        server.enqueue(job("done", ""","instrumental":{"status":"done","progress":100}""").setResponseCode(200))
        server.enqueue(MockResponse().setBody("A".repeat(100_000)).setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY))
        val r = neg.create(link, tmp.root) {}
        assertEquals(NegError.OFFLINE, (r as NegStage.Failed).error)
        assertEquals(0, tmp.root.list()!!.size)
    }

    @Test
    fun unauthorizedIsReported() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        assertEquals(NegError.UNAUTHORIZED, (neg.create(link, tmp.root) {} as NegStage.Failed).error)
    }

    @Test
    fun linkIsFoundInSharedText() {
        assertEquals("https://youtu.be/abcdefghijk?si=1", Links.youtube("Uite: Lumenar https://youtu.be/abcdefghijk?si=1 !"))
        assertEquals("https://music.youtube.com/watch?v=abc", Links.youtube("https://music.youtube.com/watch?v=abc"))
        assertEquals("https://www.youtube.com/shorts/abc", Links.youtube("x https://www.youtube.com/shorts/abc"))
        assertNull(Links.youtube("https://vimeo.com/1"))
    }

    /** #42 (owner, 2026-12-07): the song with the voice comes too, hidden next to its negative, for the player's switch. */
    @Test
    fun theOriginalIsSavedHiddenNextToTheNegative() = runTest {
        server.enqueue(job("done"))
        server.enqueue(job("done", ""","instrumental":{"status":"done","progress":100}"""))
        server.enqueue(MockResponse().setBody("NEG").setHeader("Content-Disposition", "attachment; filename*=UTF-8''Lumenar%20-%20Zefirul%20%28negativ%29.mp3"))
        server.enqueue(MockResponse().setBody("ORIGINAL"))
        val r = neg.create(link, tmp.root) {} as NegStage.Done
        val original = Originals.of(r.file)
        assertEquals(File(File(tmp.root, ".originale"), "Lumenar - Zefirul (negativ).mp4"), original)
        assertEquals("ORIGINAL", original.readText())
        assertTrue(File(original.parentFile, ".nomedia").isFile)
        repeat(3) { server.takeRequest() }
        assertEquals("/api/v1/jobs/j1/audio", server.takeRequest().path)
    }

    @Test
    fun aFailedOriginalStillKeepsTheNegative() = runTest {
        server.enqueue(job("done"))
        server.enqueue(job("done", ""","instrumental":{"status":"done","progress":100}"""))
        server.enqueue(MockResponse().setBody("NEG").setHeader("Content-Disposition", "attachment; filename*=UTF-8''Lumenar%20-%20Zefirul%20%28negativ%29.mp3"))
        server.enqueue(MockResponse().setResponseCode(500))
        val r = neg.create(link, tmp.root) {} as NegStage.Done
        assertEquals("NEG", r.file.readText())
        assertTrue(!Originals.of(r.file).exists())
    }

    /** Review 2026-12-09 (#57): lyrics that come with a negative are a server version too; their origin is told. */
    @Test
    fun theLyricsOfANegativeTellWhereTheyComeFrom() = runTest {
        val told = mutableListOf<String>()
        val client = NegativeClient(server.url("/").toString().trimEnd('/'), "tok", OkHttpClient(), pause = {}) { f, source, ref -> told += "${f.name}|$source|$ref" }
        val l = ""","lyrics":{"source":"lrclib","ref":"9f2c41d07a3b5e68","synced":false,"lines":[],"text":"Unu\nDoi"}"""
        server.enqueue(job("done", l).setResponseCode(202))
        server.enqueue(job("done", l + ""","instrumental":{"status":"done","progress":100}"""))
        server.enqueue(MockResponse().setBody("AUDIO").setHeader("Content-Disposition", "attachment; filename*=UTF-8''Lumenar%20-%20Zefirul%20%28negativ%29.mp3"))
        server.enqueue(MockResponse().setBody("ORIGINAL"))
        client.create(link, tmp.root) {}
        assertEquals(listOf("Lumenar - Zefirul (negativ).mp3|lrclib|9f2c41d07a3b5e68"), told)
    }

    /** Audit 2026-12-09: the files are on the device, so the job is given back to the server. */
    @Test
    fun theJobIsDeletedAfterTheFilesAreSaved() = runTest {
        server.enqueue(job("done").setResponseCode(202))
        server.enqueue(job("done", ""","instrumental":{"status":"done","progress":100}"""))
        server.enqueue(MockResponse().setBody("AUDIO"))
        server.enqueue(MockResponse().setBody("ORIGINAL"))
        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(neg.create(link, tmp.root) {} is NegStage.Done)
        repeat(4) { server.takeRequest() }
        val last = server.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS)!!
        assertEquals("DELETE", last.method)
        assertEquals("/api/v1/jobs/j1", last.path)
    }

    /** #58: what the server says it is doing goes with every stage, for the job and for the negative. */
    @Test
    fun theServersActivityGoesWithEachStage() = runTest {
        server.enqueue(job("queued", ""","activity":{"stage":"queued","queue_position":2,"progress":0}""").setResponseCode(202))
        server.enqueue(job("downloading", ""","activity":{"stage":"download","detail":"audio","progress":30,"eta_seconds":12}"""))
        server.enqueue(job("done", lyrics))
        server.enqueue(job("done", lyrics + ""","instrumental":{"status":"queued","progress":0,"activity":{"stage":"upload","progress":5,"eta_seconds":90}}""").setResponseCode(202))
        server.enqueue(job("done", lyrics + ""","instrumental":{"status":"done","progress":100}"""))
        server.enqueue(MockResponse().setBody("AUDIO").setHeader("Content-Disposition", "attachment; filename=\"n.m4a\""))
        server.enqueue(MockResponse().setBody("ORIGINAL"))
        val stages = mutableListOf<NegStage>()
        neg.create(link, tmp.root) { stages += it }
        val down = stages.filterIsInstance<NegStage.Downloading>()
        assertEquals(listOf("queued", "download"), down.map { it.activity?.stage })
        assertEquals(2, down[0].activity?.queuePosition)
        assertEquals(12.0, down[1].activity!!.etaSec!!, 0.01)
        assertEquals("upload", stages.filterIsInstance<NegStage.Separating>().single().activity?.stage)
    }
}
