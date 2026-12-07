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

    // ---- „Muzică favorită” (spec 2026-12-07) ----

    @Test
    fun favoritesFirstWhenAny() {
        val home = Roots.home(listOf(File("/s/Music"), File("/s/Download")), listOf(t("/s/Music/a.mp3")), favorites = 2)
        assertEquals(Entry.Folder(Roots.FAVORITES, 2, 0, 0), home.first())
        assertEquals(3, home.size)
    }

    @Test
    fun noFavoritesRowWhenEmpty() {
        val home = Roots.home(listOf(File("/s/Music")), listOf(t("/s/Music/a.mp3")), favorites = 0)
        assertEquals(listOf(File("/s/Music")), home.map { it.dir })
    }

    @Test
    fun favoritesRowAlsoTopsEachMusicFolderButNotSubfolders() {
        val roots = listOf(File("/s/Music"))
        val listed = listOf<Entry>(Entry.Folder(File("/s/Music/Pop"), 1, 0, 0))
        assertEquals(Roots.FAVORITES, (Roots.withFavorites(File("/s/Music"), roots, listed, 3).first() as Entry.Folder).dir)
        assertEquals(listed, Roots.withFavorites(File("/s/Music/Pop"), roots, listed, 3))
        assertEquals(listed, Roots.withFavorites(File("/s/Music"), roots, listed, 0))
    }

    @Test
    fun upFromFavoritesIsWhereTheRowWas() {
        assertEquals(Roots.HOME, Roots.up(Roots.FAVORITES, listOf(File("/s/Music"), File("/s/Download"))))
        assertEquals(File("/s/Music"), Roots.up(Roots.FAVORITES, listOf(File("/s/Music"))))
    }

    /** Final review (#14): a path inside a chosen folder is allowed; with no folder chosen yet, everything is. */
    @Test
    fun rootsAllowOnlyPathsInside() {
        val roots = listOf(java.io.File("/s/Muzică"))
        org.junit.Assert.assertTrue(Roots.allows(roots, "/s/Muzică/Pop/a.mp3"))
        org.junit.Assert.assertFalse(Roots.allows(roots, "/s/Muzică veche/a.mp3"))
        org.junit.Assert.assertTrue(Roots.allows(emptyList(), "/oriunde/a.mp3"))
    }
}
