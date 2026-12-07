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
