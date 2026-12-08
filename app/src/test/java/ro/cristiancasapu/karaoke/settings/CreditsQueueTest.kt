package ro.cristiancasapu.karaoke.settings

import org.junit.Assert.assertEquals
import org.junit.Test
import ro.cristiancasapu.karaoke.library.PendingWrites

/** #54: the songs whose credits wait to be written into the file, kept like the queue of the stars. */
class CreditsQueueTest {
    private fun decode(s: Set<String>) = PendingWrites.decode(s).sortedBy { it.path }

    @Test
    fun aSongIsQueuedWithItsStamp() {
        val q = CreditsQueue.add(emptySet(), "/m/a.mp3", 10L to 20L)
        assertEquals(listOf(PendingWrites.Entry("/m/a.mp3", 10, 20, 0)), decode(q))
    }

    @Test
    fun queuedAgainStartsOver() {
        var q = CreditsQueue.add(emptySet(), "/m/a.mp3", 10L to 20L)
        q = CreditsQueue.retry(q, "/m/a.mp3", null)
        q = CreditsQueue.add(q, "/m/a.mp3", 11L to 21L)
        assertEquals(listOf(PendingWrites.Entry("/m/a.mp3", 11, 21, 0)), decode(q))
    }

    @Test
    fun retryCountsAFailureOrRenewsTheStamp() {
        var q = CreditsQueue.add(emptySet(), "/m/a.mp3", 10L to 20L)
        q = CreditsQueue.retry(q, "/m/a.mp3", null)
        assertEquals(1, decode(q).single().attempts)
        q = CreditsQueue.retry(q, "/m/a.mp3", 30L to 40L)
        assertEquals(PendingWrites.Entry("/m/a.mp3", 30, 40, 1), decode(q).single())
        assertEquals(q, CreditsQueue.retry(q, "/m/altul.mp3", null))
    }

    @Test
    fun doneAndRemap() {
        var q = CreditsQueue.add(CreditsQueue.add(emptySet(), "/m/a.mp3", 1L to 2L), "/m/b.mp3", 3L to 4L)
        q = CreditsQueue.remap(q, mapOf("/m/a.mp3" to "/m/Pop/a.mp3"))
        assertEquals(listOf("/m/Pop/a.mp3", "/m/b.mp3"), decode(q).map { it.path })
        q = CreditsQueue.done(q, "/m/b.mp3")
        assertEquals(listOf(PendingWrites.Entry("/m/Pop/a.mp3", 1, 2, 0)), decode(q))
    }
}
