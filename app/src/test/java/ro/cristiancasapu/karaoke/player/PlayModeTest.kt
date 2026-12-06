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
    fun onlyTheCurrentSongIsQueuedInCurrentOnlyMode() {
        val q = listOf("a", "b", "c")
        assertEquals(listOf("b") to 0, PlayMode.CURRENT_ONLY.queue(q, 1))
        assertEquals(q to 1, PlayMode.NEXT.queue(q, 1))
    }

    @Test
    fun unknownStoredValuesFallBackToNext() {
        assertEquals(PlayMode.NEXT, PlayMode.parse(null))
        assertEquals(PlayMode.NEXT, PlayMode.parse("ALTCEVA"))
        assertEquals(PlayMode.SHUFFLE, PlayMode.parse("SHUFFLE"))
    }
}
