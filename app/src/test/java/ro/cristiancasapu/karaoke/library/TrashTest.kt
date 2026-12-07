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
}
