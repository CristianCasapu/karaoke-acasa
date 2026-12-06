package ro.cristiancasapu.karaoke.player

import org.junit.Assert.assertEquals
import org.junit.Test
import ro.cristiancasapu.karaoke.lyrics.LrcLine

class CurrentLineTest {
    private val lines = listOf(LrcLine(1_000, "a"), LrcLine(5_000, "b"), LrcLine(5_000, "b2"), LrcLine(9_000, "c"))

    @Test
    fun indexOfTheLineBeingSung() {
        assertEquals(-1, CurrentLine.index(lines, 0))
        assertEquals(0, CurrentLine.index(lines, 1_000))
        assertEquals(0, CurrentLine.index(lines, 4_999))
        assertEquals(2, CurrentLine.index(lines, 5_000))
        assertEquals(3, CurrentLine.index(lines, 60_000))
        assertEquals(-1, CurrentLine.index(emptyList(), 3_000))
    }
}
