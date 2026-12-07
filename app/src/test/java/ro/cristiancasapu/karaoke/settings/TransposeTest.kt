package ro.cristiancasapu.karaoke.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/** Plan #41 Task 1: steps −4…+4, a general one in Settings, a song's own one first (owner, 2026-12-07). */
class TransposeTest {
    @Test
    fun pitchOfStepsIsTwelfthRoot() {
        assertEquals(1f, Transpose.pitch(0))
        assertEquals(Transpose.pitch(4), Transpose.pitch(12))
        assertEquals(0.8909f, Transpose.pitch(-2), 0.0001f)
    }

    @Test
    fun generalAppliesWithoutOwnStep() {
        assertEquals(-2, Transpose.effective("/a.mp3", emptyMap(), -2))
        assertEquals(1, Transpose.effective("/a.mp3", mapOf("/a.mp3" to 1), -2))
    }

    @Test
    fun nullPathUsesGeneral() {
        assertEquals(0, Transpose.effective(null, mapOf("/a.mp3" to 3), 0))
    }

    @Test
    fun encodeDecodeRemapRoundTrip() {
        val m = mapOf("/s/a\tb.mp3" to -3, "/a.mp3" to 2)
        assertEquals(m, Transpose.decode(Transpose.encode(m)))
        assertEquals(mapOf("/b.mp3" to 2), Transpose.decode(Transpose.remap(Transpose.encode(mapOf("/a.mp3" to 2)), mapOf("/a.mp3" to "/b.mp3"))))
    }

    @Test
    fun decodeSkipsBadLines() {
        assertEquals(mapOf("/b.mp3" to 4), Transpose.decode(setOf("/a.mp3\tx", "/b.mp3\t9")))
    }

    /** Task 2: the next song in the queue gets its own step (or the general one) with no tap. */
    @Test
    fun effectiveFollowsTheSong() {
        val own = mapOf("/a.mp3" to 3)
        assertEquals(3, Transpose.effective("/a.mp3", own, -1))
        assertEquals(-1, Transpose.effective("/b.mp3", own, -1))
    }

    /** #41 review: two quick taps on "+" are two steps, each from what is stored, not from the screen's value. */
    @Test
    fun stepsAddUpFromWhatIsStored() {
        var own = emptyMap<String, Int>()
        repeat(2) { own = Transpose.shift(own, 0, "/m/a.mp3", +1) }
        assertEquals(mapOf("/m/a.mp3" to 2), own)
        assertEquals(emptyMap<String, Int>(), Transpose.shift(mapOf("/m/a.mp3" to 1), 0, "/m/a.mp3", -1))
        assertEquals(mapOf("/m/a.mp3" to 4), Transpose.shift(mapOf("/m/a.mp3" to 4), 0, "/m/a.mp3", +1))
    }

    /** #41 review: a song set the same as the new general step needs no setting of its own. */
    @Test
    fun aNewGeneralStepDropsTheSongsThatMatchIt() {
        assertEquals(mapOf("/m/b.mp3" to -1), Transpose.withGeneral(mapOf("/m/a.mp3" to 2, "/m/b.mp3" to -1), 2))
    }
}
