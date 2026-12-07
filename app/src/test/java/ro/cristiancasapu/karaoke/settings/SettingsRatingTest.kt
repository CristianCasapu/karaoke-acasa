package ro.cristiancasapu.karaoke.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ro.cristiancasapu.karaoke.library.PendingWrites
import ro.cristiancasapu.karaoke.library.RatingMarks

/** The stored ratings and the queue of file writes (spec „Favorite și stele”), as Settings edits them. */
class SettingsRatingTest {
    private val none = RatingEdits.State(emptySet(), emptySet())
    private val stamp = { _: String -> 10L to 20L }

    @Test
    fun setRatingStoresAndQueues() {
        val s = RatingEdits.set(none, listOf("/m/a.mp3"), 5, stamp)
        assertEquals(mapOf("/m/a.mp3" to 5), RatingMarks.decode(s.ratings))
        assertEquals(listOf(PendingWrites.Entry("/m/a.mp3", 10, 20, 0)), PendingWrites.decode(s.pending))
    }

    @Test
    fun clearRatingQueuesRemoval() {
        val s = RatingEdits.set(RatingEdits.set(none, listOf("/m/a.mp3"), 5, stamp), listOf("/m/a.mp3"), null, stamp)
        assertTrue(RatingMarks.decode(s.ratings).isEmpty())
        assertEquals(listOf("/m/a.mp3"), PendingWrites.decode(s.pending).map { it.path })
    }

    @Test
    fun pendingFollowsRename() {
        val s = RatingEdits.remap(RatingEdits.set(none, listOf("/m/a.mp3"), 4, stamp), mapOf("/m/a.mp3" to "/m/b.mp3"))
        assertEquals(mapOf("/m/b.mp3" to 4), RatingMarks.decode(s.ratings))
        assertEquals(listOf("/m/b.mp3"), PendingWrites.decode(s.pending).map { it.path })
    }

    @Test
    fun retryCountsAndStampDoesNot() {
        var s = RatingEdits.set(none, listOf("/m/a.mp3"), 4, stamp)
        s = RatingEdits.retry(RatingEdits.retry(s, "/m/a.mp3", null), "/m/a.mp3", null)
        assertEquals(2, PendingWrites.decode(s.pending).single().attempts)
        s = RatingEdits.retry(s, "/m/a.mp3", 1L to 2L)
        val e = PendingWrites.decode(s.pending).single()
        assertEquals(listOf(2L, 1L, 2L), listOf(e.attempts.toLong(), e.size, e.modified))
    }

    /** Final review 2026-12-07: the file got 5 while the user already chose 4: the entry stays, with the new stamp. */
    @Test
    fun writtenKeepsTheEntryWhenTheRatingChangedMeanwhile() {
        var s = RatingEdits.set(none, listOf("/m/a.mp3"), 5, stamp)
        s = RatingEdits.set(s, listOf("/m/a.mp3"), 4, stamp)
        s = RatingEdits.written(s, "/m/a.mp3", 5, 11L to 21L)
        assertEquals(listOf(PendingWrites.Entry("/m/a.mp3", 11, 21, 0)), PendingWrites.decode(s.pending))
        assertEquals(mapOf("/m/a.mp3" to 4), RatingMarks.decode(s.ratings))
    }

    @Test
    fun writtenRemovesTheEntryWhenTheFileSaysWhatTheAppSays() {
        val s = RatingEdits.written(RatingEdits.set(none, listOf("/m/a.mp3"), 4, stamp), "/m/a.mp3", 4, 11L to 21L)
        assertTrue(PendingWrites.decode(s.pending).isEmpty())
        val cleared = RatingEdits.written(RatingEdits.set(none, listOf("/m/b.mp3"), null, stamp), "/m/b.mp3", null, 11L to 21L)
        assertTrue(PendingWrites.decode(cleared.pending).isEmpty())
    }

    /** Final review 2026-12-07: a song rated (or cleared) while the import read it keeps what the user chose. */
    @Test
    fun adoptSkipsSongsWaitingToBeWritten() {
        val s = RatingEdits.adopt(RatingEdits.set(none, listOf("/m/a.mp3"), null, stamp), mapOf("/m/a.mp3" to 5, "/m/b.mp3" to 4))
        assertEquals(mapOf("/m/b.mp3" to 4), RatingMarks.decode(s.ratings))
    }

    /**
     * Plan reparații B1: ratings of deleted songs are cleaned; a song on a card that is not mounted (its folder is
     * missing too) keeps its rating.
     */
    @Test
    fun pruneDropsOnlySongsWhoseFolderIsStillThere() {
        val s = RatingEdits.set(none, listOf("/m/șters.mp3", "/m/există.mp3", "/card/x.mp3"), 4, stamp)
        val after = RatingEdits.prune(s, fileExists = { it == "/m/există.mp3" }, dirExists = { it == "/m" })
        assertEquals(setOf("/m/există.mp3", "/card/x.mp3"), RatingMarks.decode(after.ratings).keys)
        assertEquals(setOf("/m/există.mp3", "/card/x.mp3"), PendingWrites.decode(after.pending).map { it.path }.toSet())
    }

    @Test
    fun pendingDoneRemoves() {
        val s = RatingEdits.done(RatingEdits.set(none, listOf("/m/a.mp3"), 4, stamp), "/m/a.mp3")
        assertTrue(PendingWrites.decode(s.pending).isEmpty())
        assertEquals(mapOf("/m/a.mp3" to 4), RatingMarks.decode(s.ratings))
    }

    @Test
    fun adoptNeverOverwritesAndDoesNotQueue() {
        val s = RatingEdits.adopt(RatingEdits.done(RatingEdits.set(none, listOf("/m/a.mp3"), 2, stamp), "/m/a.mp3"), mapOf("/m/a.mp3" to 5, "/m/b.mp3" to 4))
        assertEquals(mapOf("/m/a.mp3" to 2, "/m/b.mp3" to 4), RatingMarks.decode(s.ratings))
        assertTrue(PendingWrites.decode(s.pending).isEmpty())
    }
}
