package ro.cristiancasapu.karaoke.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/** #54, D-0009: the songs whose lyrics wait for the owner's choice ("alege versurile"), by path. */
class ChooseMarksTest {
    @Test
    fun aSongIsMarkedAndUnmarked() {
        val one = ChooseMarks.set(emptySet(), "/m/a.mp3", true)
        assertEquals(setOf("/m/a.mp3"), one)
        assertEquals(one, ChooseMarks.set(one, "/m/a.mp3", true))
        assertEquals(emptySet<String>(), ChooseMarks.set(one, "/m/a.mp3", false))
        assertEquals(one, ChooseMarks.set(one, "/m/altul.mp3", false))
    }

    @Test
    fun chooseMarksFollowAMove() {
        val marks = setOf("/m/a.mp3", "/m/b.mp3")
        assertEquals(setOf("/m/Pop/a.mp3", "/m/b.mp3"), ChooseMarks.remap(marks, mapOf("/m/a.mp3" to "/m/Pop/a.mp3", "/m/x.mp3" to "/m/y.mp3")))
    }

    @Test
    fun deletedSongsLoseTheMark() {
        assertEquals(setOf("/m/b.mp3"), ChooseMarks.without(setOf("/m/a.mp3", "/m/b.mp3"), listOf("/m/a.mp3", "/m/z.mp3")))
    }
}
