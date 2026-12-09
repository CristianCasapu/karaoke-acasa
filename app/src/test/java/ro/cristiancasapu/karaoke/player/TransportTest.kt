package ro.cristiancasapu.karaoke.player

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Owner, 2026-12-09: "De la început", "Piesa anterioară" and "Piesa următoare" are always there, go round at the
 * ends of the folder, and follow "Redare automată": on, the song plays; off, it is loaded and waits for Play.
 */
class TransportTest {
    private class Fake(n: Int, var at: Int, nextAt: Int?, previousAt: Int?) : Transport.Queue {
        val calls = mutableListOf<String>()
        override val count = n
        override val nextIndex = nextAt
        override val previousIndex = previousAt
        override fun goTo(index: Int) { calls += "goTo $index"; at = index }
        override fun toStart() { calls += "toStart" }
        override fun play() { calls += "play" }
        override fun pause() { calls += "pause" }
    }

    private var auto = false
    private val t = Transport { auto }

    @Test
    fun nextAndPreviousFollowTheQueue() {
        val q = Fake(5, 2, nextAt = 3, previousAt = 1)
        t.next(q)
        t.previous(q)
        assertEquals(listOf("goTo 3", "pause", "goTo 1", "pause"), q.calls)
    }

    /** The player gives no next song at the end of the folder (or no previous at its start): round to the other end. */
    @Test
    fun atTheEndsTheFolderGoesRound() {
        val q = Fake(5, 4, nextAt = null, previousAt = 3)
        t.next(q)
        assertEquals("goTo 0", q.calls.first())
        val p = Fake(5, 0, nextAt = 1, previousAt = null)
        t.previous(p)
        assertEquals("goTo 4", p.calls.first())
    }

    /** A queue of one song (a song from a link, a search with one result): both start it again. */
    @Test
    fun oneSongStartsAgain() {
        val q = Fake(1, 0, nextAt = null, previousAt = null)
        t.next(q)
        t.previous(q)
        assertEquals(listOf("goTo 0", "pause", "goTo 0", "pause"), q.calls)
    }

    @Test
    fun withAutoPlayTheSongPlays() {
        auto = true
        val q = Fake(3, 1, nextAt = 2, previousAt = 0)
        t.next(q)
        t.restart(q)
        assertEquals(listOf("goTo 2", "play", "toStart", "play"), q.calls)
    }

    @Test
    fun fromTheStartWaitsForPlayWithoutAutoPlay() {
        val q = Fake(3, 1, nextAt = 2, previousAt = 0)
        t.restart(q)
        assertEquals(listOf("toStart", "pause"), q.calls)
    }

    @Test
    fun nothingQueuedNothingDone() {
        val q = Fake(0, -1, nextAt = null, previousAt = null)
        t.next(q); t.previous(q); t.restart(q)
        assertEquals(emptyList<String>(), q.calls)
    }
}
