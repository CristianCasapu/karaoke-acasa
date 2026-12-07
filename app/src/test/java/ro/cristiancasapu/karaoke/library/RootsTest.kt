package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class RootsTest {
    private fun t(p: String) = Track(File(p), null, null, 1000, 0)

    @Test
    fun nestedRootsAreDroppedAndOrderKept() {
        assertEquals(
            listOf(File("/s/Music"), File("/s/Download")),
            Roots.normalize(listOf("/s/Music", "/s/Music/Pop", "/s/Download", "/s/Music")),
        )
        assertEquals(listOf(File("/s/Music"), File("/s/Musicale")), Roots.normalize(listOf("/s/Music", "/s/Musicale")))
    }

    @Test
    fun withinKeepsOnlyTheChosenFoldersAndNothingWhenNoneIsChosen() {
        // The owner's report: 240 files "to organize" came from the whole phone (camera, WhatsApp), not the chosen folder.
        val tracks = listOf(t("/s/Music/a.mp3"), t("/s/Music/x/b.mp3"), t("/s/DCIM/Camera/v.mp4"), t("/s/Musicale/c.mp3"))
        assertEquals(listOf("/s/Music/a.mp3", "/s/Music/x/b.mp3"), Roots.within(listOf(File("/s/Music")), tracks).map { it.file.path })
        assertEquals(emptyList<Track>(), Roots.within(emptyList(), tracks))
    }

    @Test
    fun homeListsEachRootWithItsSongs() {
        val tracks = listOf(t("/s/Music/a.mp3"), t("/s/Music/x/b.mp3"), t("/s/Download/c.mp3"), t("/s/Other/d.mp3"))
        val home = Roots.home(listOf(File("/s/Music"), File("/s/Download")), tracks)
        assertEquals(listOf("Music" to 2, "Download" to 1), home.map { it.label to it.trackCount })
    }

    @Test
    fun searchOnHomeLooksInEveryRootOnlyOnce() {
        val tracks = listOf(t("/s/Music/Sanda.mp3"), t("/s/Download/Sanda live.mp3"), t("/s/Other/Sanda 2.mp3"))
        val hits = Roots.search(listOf(File("/s/Music"), File("/s/Download")), tracks, Sort.AZ, "sanda")
        assertEquals(listOf("Sanda", "Sanda live"), hits.map { it.label })
    }

    @Test
    fun upFromARootGoesHome() {
        val roots = listOf(File("/s/Music"), File("/s/Download"))
        assertEquals(Roots.HOME, Roots.up(File("/s/Music"), roots))
        assertEquals(File("/s/Music"), Roots.up(File("/s/Music/Pop"), roots))
        assertEquals(File("/s/Music"), Roots.up(File("/s/Music/Pop"), listOf(File("/s/Music"))))
    }
}
