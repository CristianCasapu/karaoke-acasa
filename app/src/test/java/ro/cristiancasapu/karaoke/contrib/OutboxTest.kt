package ro.cristiancasapu.karaoke.contrib

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** #57: what waits to go to the server; never the lyrics themselves. */
class OutboxTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun box() = Outbox(File(tmp.root, "trimiteri/coada.json"))
    private val a = "/storage/emulated/0/Music/Orizont - Norii tăi.mp3"
    private fun contribution(path: String = a, at: Long = 10) = Entry.contribution(path, "Orizont", "Norii tăi", 201.0, "Orizont - Norii tăi", at)
    private fun report(path: String = a, at: Long = 10) = Entry.report(path, "Orizont", "Norii tăi", "genius", "aaaa", "wrong_text", at)

    @Test
    fun entriesSurviveARestartInOrder() {
        box().add(contribution()); box().add(report(at = 11))
        assertEquals(listOf(contribution(), report(at = 11)), box().all())
    }

    /** A second save of the same song is one thing to send, not two. */
    @Test
    fun oneEntryOfAKindForASong() {
        val b = box()
        b.add(contribution(at = 10)); b.add(report()); b.add(contribution(at = 99))
        assertEquals(listOf(report(), contribution(at = 99)), b.all())
    }

    @Test
    fun removeAndBump() {
        val b = box()
        b.add(contribution()); b.add(report())
        b.bump(report())
        assertEquals(1, b.all().single { it.kind == Entry.REPORT }.tries)
        b.remove(contribution())
        assertEquals(listOf(Entry.REPORT), b.all().map { it.kind })
    }

    @Test
    fun theQueueIsCappedDroppingTheOldest() {
        val b = box()
        for (i in 1..60) b.add(contribution("/m/$i.mp3", i.toLong()))
        assertEquals(Outbox.MAX, b.all().size)
        assertEquals("/m/11.mp3", b.all().first().path)
    }

    @Test
    fun entriesFollowMoves() {
        val b = box()
        b.add(contribution()); b.add(report("/m/x.mp3"))
        b.moved(mapOf(a to "/m/nou.mp3"))
        assertEquals(listOf("/m/nou.mp3", "/m/x.mp3"), b.all().map { it.path })
    }

    /** Review 2026-12-09: a report of one version does not take the place of a report of another. */
    @Test
    fun reportsOfTwoVersionsBothWait() {
        val b = box()
        b.add(report()); b.add(report().copy(ref = "bbbb", reason = "wrong_song")); b.add(report().copy(reason = "incomplete"))
        assertEquals(listOf("bbbb" to "wrong_song", "aaaa" to "incomplete"), b.all().map { it.ref to it.reason })
    }

    @Test
    fun aBrokenFileIsAnEmptyQueue() {
        File(tmp.root, "trimiteri").mkdirs()
        File(tmp.root, "trimiteri/coada.json").writeText("[{")
        assertTrue(box().all().isEmpty())
    }

    @Test
    fun onlyFourRealVersesAreWorthSending() {
        assertTrue(ContribRules.sendable("Unu\nDoi\n\nTrei\nPatru"))
        assertFalse(ContribRules.sendable("Unu\nDoi\n\nTrei"))
        // Label rows are not verses, however they are written.
        assertFalse(ContribRules.sendable("[Refren]\nUnu\nDoi\n\nStrofa 1\nTrei\nVerse 2:"))
        assertTrue(ContribRules.sendable("[Refren]\nUnu\nDoi\n\nStrofa 1\nTrei\nPatru"))
        assertFalse(ContribRules.sendable("a\n".repeat(10_001)))
        assertFalse(ContribRules.sendable("   \n\n"))
    }
}
