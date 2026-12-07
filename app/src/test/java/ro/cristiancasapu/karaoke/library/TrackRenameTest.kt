package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Plan reparații D1: after a manual rename the list shows at once what the next scan will show. */
class TrackRenameTest {
    @Test
    fun aTitleFromTheTagsStays() {
        val t = Track(File("/m/Artistul Unu - Melodia Unu.mp3"), "Melodia Unu", "Artistul Unu", 1, 0, tagged = true)
        val r = t.renamed(File("/m/Melodia Unu (2).mp3"))
        assertEquals("Melodia Unu", r.label)
        assertEquals(File("/m/Melodia Unu (2).mp3"), r.file)
    }

    @Test
    fun aTitleThatWasTheFileNameFollowsTheNewName() {
        val t = Track(File("/m/Artistul Unu - Melodia Unu.mp3"), "Artistul Unu - Melodia Unu", null, 1, 0)
        assertEquals("Artistul Doi - Melodia Unu", t.renamed(File("/m/Artistul Doi - Melodia Unu.mp3")).label)
    }
}
