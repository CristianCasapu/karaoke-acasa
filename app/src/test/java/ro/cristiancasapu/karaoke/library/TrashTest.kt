package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Plan #44/#45 Task 1: what goes to Android's trash and what to the app's "Coș" folder. */
class TrashTest {
    @get:Rule val tmp = TemporaryFolder()
    private val f = File("/s/Muzică/Pop/Melodia unu.mp3")

    @Test
    fun onAndroid11FilesKnownToMediaStoreGoToTheSystemTrash() {
        assertEquals(Trash.Split(listOf(f to 7L), emptyList()), Trash.split(listOf(f), 30) { 7L })
    }

    @Test
    fun beforeAndroid11EverythingGoesToTheFolder() {
        assertEquals(Trash.Split(emptyList(), listOf(f)), Trash.split(listOf(f), 29) { 7L })
    }

    @Test
    fun unknownToMediaStoreGoesToTheFolder() {
        assertEquals(Trash.Split(emptyList(), listOf(f)), Trash.split(listOf(f), 34) { null })
    }

    @Test
    fun theFolderIsInTheMusicRoot() {
        assertEquals(File("/s/Muzică/Coș"), Trash.folderFor(f, listOf(File("/s/Muzică"))))
        assertEquals(File("/s/Altundeva/Coș"), Trash.folderFor(File("/s/Altundeva/a.mp3"), listOf(File("/s/Muzică"))))
    }

    @Test
    fun aNameAlreadyInTheFolderGoesToADatedSubfolder() {
        val root = tmp.newFolder("Muzică")
        val old = File(root, "Coș/Melodia unu.mp3").apply { parentFile!!.mkdirs(); writeText("vechi") }
        val song = File(root, "Pop/Melodia unu.mp3").apply { parentFile!!.mkdirs(); writeText("nou") }
        val r = Trash.toFolder(listOf(song), listOf(root)) { "2026-12-07 10.00.00" }
        assertTrue(r.toString(), r is MoveResult.Done)
        assertEquals("vechi", old.readText())
        assertEquals("nou", File(root, "Coș/2026-12-07 10.00.00/Melodia unu.mp3").readText())
        assertTrue(!song.exists())
    }

    /** Review I4: the stars and marks follow the song into the "Coș" folder. */
    @Test
    fun destinationsFollowTheSongs() {
        val root = tmp.newFolder("Muzică")
        val song = File(root, "Pop/Melodia unu.mp3").apply { parentFile!!.mkdirs(); writeText("a") }
        val r = Trash.toFolder(listOf(song), listOf(root)) { "x" } as MoveResult.Done
        assertEquals(mapOf(song to File(root, "Coș/Melodia unu.mp3")), Trash.destinations(listOf(song), r.moved, listOf(root)))
    }

    /** Review I4: Android renames a trashed song to ".trashed-<time>-<name>"; its stars are kept for a restore. */
    @Test
    fun aSongInTheSystemTrashIsStillThere() {
        val dir = tmp.newFolder("Pop")
        val song = File(dir, "Melodia unu.mp3")
        assertTrue(!Trash.inSystemTrash(song))
        File(dir, ".trashed-1765000000-Melodia unu.mp3").writeText("a")
        assertTrue(Trash.inSystemTrash(song))
        assertTrue(!Trash.inSystemTrash(File(dir, "unu.mp3")))
    }

    /** Spec: the "Coș" folder is left out of "Muzică favorită". */
    @Test
    fun theBinIsNotAmongFavorites() {
        val kept = Track(File("/s/Muzică/Pop/Melodia unu.mp3"), "Melodia unu", null, 1, 0)
        val binned = Track(File("/s/Muzică/Coș/Melodia doi.mp3"), "Melodia doi", null, 1, 0)
        assertEquals(listOf(kept), Favorites.of(listOf(kept, binned), mapOf(kept.file.path to 5, binned.file.path to 5)))
    }

    /** Review I2: after a failure, the songs that did leave are known (they leave the list). */
    @Test
    fun theSongsThatLeftAreKnown() {
        val dir = tmp.newFolder("Pop")
        val here = File(dir, "a.mp3").apply { writeText("a") }
        val gone = File(dir, "b.mp3")
        assertEquals(listOf(gone), Trash.left(listOf(here, gone)))
    }

    /** Review I1/M1: a second delete waits for the first (Android's question included); a double tap does nothing. */
    @Test
    fun oneDeleteAtATime() {
        val gate = Trash.Gate()
        assertTrue(gate.tryStart())
        assertTrue(!gate.tryStart())
        gate.done()
        assertTrue(gate.tryStart())
    }
}

