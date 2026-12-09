package ro.cristiancasapu.karaoke.player

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayModeTest {
    @Test
    fun eachModeTellsThePlayerWhatToDoAtTheEndOfASong() {
        assertEquals(PlayMode.Plan(Player.REPEAT_MODE_OFF, shuffle = false, onlyCurrent = false), PlayMode.NEXT.plan())
        assertEquals(PlayMode.Plan(Player.REPEAT_MODE_ONE, shuffle = false, onlyCurrent = false), PlayMode.REPEAT_ONE.plan())
        assertEquals(PlayMode.Plan(Player.REPEAT_MODE_ALL, shuffle = true, onlyCurrent = false), PlayMode.SHUFFLE.plan())
        assertEquals(PlayMode.Plan(Player.REPEAT_MODE_OFF, shuffle = false, onlyCurrent = true), PlayMode.CURRENT_ONLY.plan())
    }

    @Test
    fun everyModeQueuesTheWholeFolder() {
        // Owner, 2026-12-09: "next" and "previous" stay active in "Doar asta" too; the end is the follower's.
        val q = listOf("a", "b", "c")
        for (m in PlayMode.entries) assertEquals(m.name, q to 1, m.queue(q, 1))
    }

    @Test
    fun unknownStoredValuesFallBackToNext() {
        assertEquals(PlayMode.NEXT, PlayMode.parse(null))
        assertEquals(PlayMode.NEXT, PlayMode.parse("ALTCEVA"))
        assertEquals(PlayMode.SHUFFLE, PlayMode.parse("SHUFFLE"))
    }

    /** The player's "La finalul piesei" button goes round the modes, one per tap (owner, 2026-12-09). */
    @Test
    fun theButtonGoesRoundTheModes() {
        assertEquals(PlayMode.REPEAT_ONE, PlayMode.NEXT.following())
        assertEquals(PlayMode.SHUFFLE, PlayMode.REPEAT_ONE.following())
        assertEquals(PlayMode.CURRENT_ONLY, PlayMode.SHUFFLE.following())
        assertEquals(PlayMode.NEXT, PlayMode.CURRENT_ONLY.following())
    }
}
