package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class LibraryTest {
    private val vol = File("/storage/emulated/0")
    private fun t(path: String, title: String? = null, artist: String? = null, date: Long = 0) =
        Track(File(vol, path), title, artist, 180_000, date)

    @Test
    fun rootIsTheDeepestFolderWithMostMusic() {
        val a = (1..10).map { t("Music/A/$it.mp3") } + (1..10).map { t("Music/B/$it.mp3") } + t("Download/x.mp3")
        assertEquals(File(vol, "Music"), MusicRoot.guess(a, setOf(vol)))
        val b = (1..9).map { t("Music/Pop/$it.mp3") } + t("Download/x.mp3")
        assertEquals(File(vol, "Music/Pop"), MusicRoot.guess(b, setOf(vol)))
    }

    @Test
    fun spreadMusicPicksTheBiggestTopFolder() {
        val c = (1..6).map { t("Music/x/$it.mp3") } + (1..4).map { t("Download/$it.mp3") }
        assertEquals(File(vol, "Music"), MusicRoot.guess(c, setOf(vol)))
        assertEquals(null, MusicRoot.guess(emptyList(), setOf(vol)))
    }

    private val lib = listOf(
        t("Music/Tudor.mp3", title = "Tudor", date = 3),
        t("Music/s.mp3", title = "Ștefan", date = 1),
        t("Music/z.mp3", title = "Sorin", date = 2),
        t("Music/Holograf/Acasa.mp3", title = "Acasă", artist = "Holograf", date = 9),
        t("Music/Iris/De vei pleca.mp3", title = null, artist = "Iris", date = 5),
    )

    @Test
    fun foldersFirstThenTracksSortedWithRomanianLetters() {
        val items = FolderTree(lib).list(File(vol, "Music"), Sort.AZ)
        assertEquals(listOf("Holograf", "Iris", "Sorin", "Ștefan", "Tudor"), items.map { it.label })
        assertEquals(listOf(true, true, false, false, false), items.map { it is Entry.Folder })
        assertEquals(1, (items[0] as Entry.Folder).trackCount)
    }

    @Test
    fun sortByDateAndReverse() {
        val tree = FolderTree(lib)
        val music = File(vol, "Music")
        assertEquals(listOf("Holograf", "Iris", "Tudor", "Sorin", "Ștefan"), tree.list(music, Sort.NEWEST).map { it.label })
        assertEquals(listOf("Iris", "Holograf", "Ștefan", "Sorin", "Tudor"), tree.list(music, Sort.OLDEST).map { it.label })
        assertEquals(listOf("Iris", "Holograf", "Tudor", "Ștefan", "Sorin"), tree.list(music, Sort.ZA).map { it.label })
    }

    @Test
    fun searchIgnoresDiacriticsAndCaseAndLooksInSubfolders() {
        val hits = FolderTree(lib).list(File(vol, "Music"), Sort.AZ, query = "acasa")
        assertEquals(listOf("Acasă"), hits.map { it.label })
        assertEquals(listOf("De vei pleca"), FolderTree(lib).list(File(vol, "Music"), Sort.AZ, query = "IRIS").map { it.label })
        assertEquals(listOf("Ștefan"), FolderTree(lib).list(File(vol, "Music"), Sort.AZ, query = "stef").map { it.label })
    }
}
