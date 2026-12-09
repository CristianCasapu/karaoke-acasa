package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Owner, 2026-12-09: the scan proposes the device's Music folder whole (made if missing) and the user's own folders
 * lying right in the storage; not Download, Documents, the system folders, hidden ones or other apps' folders, and
 * never the subfolders of a proposed one.
 */
class LibraryFoldersTest {
    private fun t(path: String) = Track(File(path), null, null, 200_000, 0)
    private val s = File("/s")

    @Test
    fun proposesMusicWholeAndOwnFolders() {
        val tracks = listOf(
            "/s/Music/Lumenar/Pop/a.mp3", "/s/Music/Lumenar/Rock/b.mp3", "/s/Music/Petrecere/c.mp3",
            "/s/Karaoke/d.mp3", "/s/Download/e.mp3", "/s/WhatsApp/Media/f.mp3", "/s/.ascuns/g.mp3", "/s/h.mp3",
            "/s/Ringtones/i.mp3", "/s/Android/media/j.mp3",
        ).map(::t)
        assertEquals(
            listOf(FoundFolder(File("/s/Music"), 3), FoundFolder(File("/s/Karaoke"), 1)),
            LibraryFolders.found(tracks, listOf(s), s),
        )
    }

    @Test
    fun internalMusicIsProposedEvenEmpty() {
        assertEquals(listOf(FoundFolder(File("/s/Music"), 0)), LibraryFolders.found(emptyList(), listOf(s), s))
    }

    @Test
    fun cardMusicOnlyWithSongs() {
        val card = File("/card")
        val found = LibraryFolders.found(listOf(t("/card/Melodii/x.mp3")), listOf(s, card), s)
        assertTrue(FoundFolder(File("/card/Melodii"), 1) in found)
        assertFalse(found.any { it.dir == File("/card/Music") })
    }

    @Test
    fun theNamesAreComparedWithoutCaseAndBiggerFoldersComeFirst() {
        val tracks = listOf("/s/DOWNLOAD/a.mp3", "/s/Mici/b.mp3", "/s/Mari/c.mp3", "/s/Mari/d.mp3").map(::t)
        assertEquals(
            listOf(File("/s/Music"), File("/s/Mari"), File("/s/Mici")),
            LibraryFolders.found(tracks, listOf(s), s).map { it.dir },
        )
    }

    /** Review 2026-12-09: the folder keeps its case on disk, or the library would match none of its songs. */
    @Test
    fun aMusicFolderInCapitalsKeepsItsName() {
        assertEquals(listOf(FoundFolder(File("/s/MUSIC"), 1)), LibraryFolders.found(listOf(t("/s/MUSIC/a.mp3")), listOf(s), s))
    }

    /** Review 2026-12-09: before Android 11 only the device's storage is known; a card's folders still count. */
    @Test
    fun aCardNotListedIsFoundFromTheSongs() {
        val found = LibraryFolders.found(listOf(t("/storage/1A2B-3C4D/Melodii/x.mp3")), listOf(File("/storage/emulated/0")), File("/storage/emulated/0"))
        assertTrue(FoundFolder(File("/storage/1A2B-3C4D/Melodii"), 1) in found)
    }

    /** Review 2026-12-09: "Am găsit muzică" only when a proposed folder really has songs. */
    @Test
    fun onlyEmptyFoldersMeanNoMusicFound() {
        assertFalse(LibraryFolders.anyMusic(listOf(FoundFolder(File("/s/Music"), 0))))
        assertTrue(LibraryFolders.anyMusic(listOf(FoundFolder(File("/s/Music"), 0), FoundFolder(File("/s/Karaoke"), 2))))
    }
}
