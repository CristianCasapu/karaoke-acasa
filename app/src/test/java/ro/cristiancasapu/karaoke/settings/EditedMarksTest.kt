package ro.cristiancasapu.karaoke.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class EditedMarksTest {
    @Test
    fun marksFollowMovedAndRenamedSongs() {
        val marks = setOf("/m/Sanda.mp3", "/m/Alta.mp3")
        assertEquals(
            setOf("/m/Favorite/Sanda.mp3", "/m/Alta.mp3"),
            EditedMarks.remap(marks, mapOf("/m/Sanda.mp3" to "/m/Favorite/Sanda.mp3", "/m/Nemarcat.mp3" to "/m/x.mp3")),
        )
    }
}
