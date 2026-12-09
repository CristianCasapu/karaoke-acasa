package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/** Owner, 2026-12-09: the library reopens where it was; a folder gone or no longer in the library is not reopened. */
class LastDirTest {
    private val music = File("/s/Music")
    private val roots = listOf(music, File("/s/Karaoke"))
    private fun on(vararg dirs: String): (File) -> Boolean = { it.path in dirs }

    @Test
    fun keepsAnExistingFolderOfTheLibrary() {
        assertEquals(File("/s/Music/Lumenar/Pop"), LastDir.resolve("/s/Music/Lumenar/Pop", roots, on("/s/Music", "/s/Music/Lumenar", "/s/Music/Lumenar/Pop")))
        assertEquals(music, LastDir.resolve("/s/Music", roots, on("/s/Music")))
    }

    @Test
    fun climbsToTheNearestExistingParent() {
        assertEquals(File("/s/Music/Lumenar"), LastDir.resolve("/s/Music/Lumenar/Pop", roots, on("/s/Music", "/s/Music/Lumenar")))
    }

    @Test
    fun outsideTheLibraryGivesNothing() {
        assertNull(LastDir.resolve("/s/Petrecere/Vara", roots, on("/s/Petrecere", "/s/Petrecere/Vara")))
        assertNull(LastDir.resolve("/s/Music/Lumenar", roots, on()))
        assertNull(LastDir.resolve(null, roots, on("/s/Music")))
        assertNull(LastDir.resolve("", roots, on("/s/Music")))
    }

    @Test
    fun favoritesStay() {
        assertEquals(Roots.FAVORITES, LastDir.resolve(Roots.FAVORITES.path, roots, on()))
    }

    @Test
    fun theLibraryStartIsNotSavedAsAFolder() {
        assertNull(LastDir.toSave(Roots.HOME))
        assertEquals("/s/Music/Lumenar", LastDir.toSave(File("/s/Music/Lumenar")))
        assertEquals(Roots.FAVORITES.path, LastDir.toSave(Roots.FAVORITES))
    }
}
