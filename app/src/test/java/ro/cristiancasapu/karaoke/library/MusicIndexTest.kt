package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Bug 2026-12-07: songs copied to the tablet are not in MediaStore yet; choosing their folder indexes them. */
class MusicIndexTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun picksMp3AndMp4InTheFolderAndItsSubfolders() {
        val root = tmp.newFolder("Muzica")
        val sub = java.io.File(root, "Petrecere").apply { mkdirs() }
        listOf("Artistul unu - Melodia unu.mp3", "Artistul doi - Melodia doi.MP4", "ton.m4a", "coperta.jpg").forEach { java.io.File(root, it).writeText("x") }
        java.io.File(sub, "Artistul trei - Melodia trei.mp3").writeText("x")
        val got = MusicIndex.files(root).map { it.relativeTo(root).path }.sorted()
        assertEquals(listOf("Artistul doi - Melodia doi.MP4", "Artistul unu - Melodia unu.mp3", "Petrecere/Artistul trei - Melodia trei.mp3"), got)
    }

    /** Library test 2026-12-07: songs in Android's trash (".trashed-<time>-<name>") were indexed and searched as "trashed". */
    @Test
    fun songsInTheTrashAreNotIndexed() {
        val root = tmp.newFolder("Muzica")
        listOf("Artistul unu - Melodia unu.mp3", ".trashed-1767225600-Artistul doi - Melodia doi.mp3").forEach { java.io.File(root, it).writeText("x") }
        assertEquals(listOf("Artistul unu - Melodia unu.mp3"), MusicIndex.files(root).map { it.name })
    }

    @Test
    fun aMissingFolderGivesNothing() {
        assertEquals(emptyList<java.io.File>(), MusicIndex.files(java.io.File(tmp.root, "nu-exista")))
    }
}
