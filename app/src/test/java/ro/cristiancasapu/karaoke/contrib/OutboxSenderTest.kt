package ro.cristiancasapu.karaoke.contrib

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ro.cristiancasapu.karaoke.lyrics.LyricsOrigins
import java.io.File

/** #57: emptying the queue; what leaves, what waits and what is given up. */
class OutboxSenderTest {
    @get:Rule val tmp = TemporaryFolder()
    private val box by lazy { Outbox(File(tmp.root, "coada.json")) }
    private val origins by lazy { LyricsOrigins(File(tmp.root, "origini.json")) }
    private val a = "/m/Orizont - Norii tăi.mp3"
    private val b = "/m/Zefir - Drumul.mp3"
    private val text = "Unu\nDoi\n\nTrei\nPatru"
    private val texts = HashMap<String, String>()
    private val day = 24 * 3600 * 1000L

    private class Fake(var answers: MutableList<Sent>) : ContribSender {
        val calls = ArrayList<String>()
        override suspend fun contribute(artist: String?, title: String, durationSec: Double?, rawTitle: String?, text: String): Sent {
            calls += "c|$artist|$title|$durationSec|$rawTitle|$text"; return answers.removeAt(0)
        }
        override suspend fun report(artist: String?, title: String, source: String?, ref: String?, reason: String): Sent {
            calls += "r|$artist|$title|$source|$ref|$reason"; return answers.removeAt(0)
        }
    }

    private fun written(path: String, at: Long = 0) {
        origins.written(path, text); texts[path] = text
        box.add(Entry.contribution(path, "Orizont", "Norii tăi", 201.0, "Orizont - Norii tăi", at))
    }
    private suspend fun run(api: Fake, now: Long = 1000) = OutboxSender.run(box, origins, api, { texts[it] }, now)

    @Test
    fun aWrittenTextGoesUpAsItIsOnDiskNow() = runTest {
        written(a)
        // He changed his text after it was queued: the edit is what leaves.
        texts[a] = "Alt\nText\nDe\nAcum"; origins.written(a, texts[a]!!)
        val api = Fake(mutableListOf(Sent.Ok("aaaa")))
        assertEquals(Outcome(false, null), run(api))
        assertEquals(listOf("c|Orizont|Norii tăi|201.0|Orizont - Norii tăi|Alt\nText\nDe\nAcum"), api.calls)
        assertTrue(box.all().isEmpty())
        assertEquals("aaaa", origins.get(a)!!.sentRef)
    }

    /** The one thing that must never happen: a text that is not the user's own going up as his. */
    @Test
    fun lyricsThatAreNoLongerHisNeverLeave() = runTest {
        written(a)
        origins.saved(a, "genius", "bbbb")
        written(b)
        origins.removed(listOf(b))
        val api = Fake(mutableListOf())
        assertEquals(Outcome(false, null), run(api))
        assertTrue(api.calls.isEmpty())
        assertTrue(box.all().isEmpty())
    }

    @Test
    fun aTextTooShortOrGoneIsNotSent() = runTest {
        written(a); texts[a] = "Unu\nDoi"; origins.written(a, "Unu\nDoi")
        written(b); texts.remove(b)
        val api = Fake(mutableListOf())
        run(api)
        assertTrue(api.calls.isEmpty())
        assertTrue(box.all().isEmpty())
    }

    @Test
    fun aRefusalIsNotTriedAgain() = runTest {
        written(a)
        val api = Fake(mutableListOf(Sent.Drop))
        assertEquals(Outcome(false, null), run(api))
        assertTrue(box.all().isEmpty())
        assertNull(origins.get(a)!!.sentRef)
    }

    /** 403: this entry is given up and the run ends; what is left is not thrown at a server that refuses. */
    @Test
    fun blockedStopsTheRun() = runTest {
        written(a); written(b, at = 1)
        val api = Fake(mutableListOf(Sent.Blocked))
        // The caller is told, so nothing more is thrown at the server until the app starts again.
        assertEquals(Outcome(false, null, blocked = true), run(api))
        assertEquals(1, api.calls.size)
        assertEquals(listOf(b), box.all().map { it.path })
    }

    @Test
    fun laterKeepsEverythingAndAsksForAnotherRun() = runTest {
        written(a); written(b, at = 1)
        val api = Fake(mutableListOf(Sent.Later(120)))
        assertEquals(Outcome(true, 120), run(api))
        assertEquals(1, api.calls.size)
        assertEquals(2, box.all().size)
    }

    /** No end to the waiting would be a failure of its own: after 14 days the entry is given up. */
    @Test
    fun waitingHasAnEnd() = runTest {
        written(a, at = 0)
        val api = Fake(mutableListOf(Sent.Later(null)))
        assertEquals(Outcome(true, null), run(api, now = 13 * day))
        assertEquals(1, box.all().size)
        assertEquals(Outcome(false, null), run(api, now = 14 * day + 1))
        assertTrue(box.all().isEmpty())
        assertEquals(1, api.calls.size)
    }

    @Test
    fun aGarbledAnswerIsTriedFiveTimes() = runTest {
        written(a); written(b, at = 1)
        // Each run tries a (garbled) and goes on to b.
        assertEquals(Outcome(true, null), run(Fake(mutableListOf(Sent.Garbled, Sent.Ok("bb")))))
        assertEquals(listOf(a), box.all().map { it.path })
        repeat(3) { assertEquals(Outcome(true, null), run(Fake(mutableListOf(Sent.Garbled)))) }
        assertEquals(4, box.all().single().tries)
        assertEquals(Outcome(false, null), run(Fake(mutableListOf(Sent.Garbled))))
        assertTrue(box.all().isEmpty())
    }

    /** A report carries what was on screen at the tap, even when the song has other lyrics by now. */
    @Test
    fun aReportGoesWithTheVersionOfTheTap() = runTest {
        origins.saved(a, "genius", "aaaa")
        box.add(Entry.report(a, "Orizont", "Norii tăi", "genius", "aaaa", "wrong_text", 0))
        origins.saved(a, "lrclib", "bbbb")
        val api = Fake(mutableListOf(Sent.Ok(null)))
        assertEquals(Outcome(false, null), run(api))
        assertEquals(listOf("r|Orizont|Norii tăi|genius|aaaa|wrong_text"), api.calls)
        assertTrue(box.all().isEmpty())
    }

    /** Review 2026-12-09: another text in the file's place (lyrics that came with a negative) is not his to send. */
    @Test
    fun aTextPutInItsPlaceNeverLeaves() = runTest {
        written(a)
        texts[a] = "Versuri\nDe la\nO sursă\nOarecare"
        val api = Fake(mutableListOf())
        assertEquals(Outcome(false, null), run(api))
        assertTrue(api.calls.isEmpty())
        assertTrue(box.all().isEmpty())
    }

    /** Review 2026-12-09: entries grow old even when the sending itself cannot run. */
    @Test
    fun oldEntriesCanBeClearedWithoutSending() = runTest {
        written(a, at = 0); written(b, at = 10 * day)
        OutboxSender.expire(box, now = 15 * day)
        assertEquals(listOf(b), box.all().map { it.path })
    }
}
