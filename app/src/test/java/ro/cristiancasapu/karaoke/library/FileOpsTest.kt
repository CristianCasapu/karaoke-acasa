package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileOpsTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun song(dir: File, name: String, withLyrics: Boolean = true): File {
        dir.mkdirs()
        val f = File(dir, name).apply { writeText("audio-$name") }
        if (withLyrics) File(dir, f.nameWithoutExtension + ".lrc").writeText("[00:01.00]vers")
        return f
    }

    @Test
    fun moveTakesLyricsAlong() {
        val src = tmp.newFolder("Music")
        val a = song(src, "Holograf - Acasă.mp3")
        val dest = File(src, "Holograf").apply { mkdirs() }
        val r = FileOps.move(listOf(a), dest)
        assertEquals(MoveResult.Done(listOf(File(dest, a.name))), r)
        assertTrue(File(dest, "Holograf - Acasă.lrc").isFile)
        assertFalse(a.exists())
        assertEquals("audio-Holograf - Acasă.mp3", File(dest, a.name).readText())
    }

    @Test
    fun conflictMovesNothing() {
        val src = tmp.newFolder("Music")
        val a = song(src, "a.mp3")
        val b = song(src, "b.mp3")
        val dest = File(src, "D")
        song(dest, "b.mp3", withLyrics = false)
        val r = FileOps.move(listOf(a, b), dest)
        assertEquals(MoveResult.Conflict(listOf("b.mp3")), r)
        assertTrue(a.exists() && b.exists())
        assertFalse(File(dest, "a.mp3").exists())
        assertEquals("audio-b.mp3", File(dest, "b.mp3").readText())
    }

    @Test
    fun renameKeepsExtensionAndLyrics() {
        val dir = tmp.newFolder("Music")
        val a = song(dir, "01 piesa.mp3")
        File(dir, "01 piesa.txt").writeText("text")
        val r = FileOps.rename(a, "Iris - De vei pleca")
        assertEquals(FileOpResult.Ok(File(dir, "Iris - De vei pleca.mp3")), r)
        assertTrue(File(dir, "Iris - De vei pleca.lrc").isFile && File(dir, "Iris - De vei pleca.txt").isFile)
        assertFalse(File(dir, "01 piesa.lrc").exists())
    }

    @Test
    fun invalidNamesAreRefused() {
        val dir = tmp.newFolder("Music")
        val a = song(dir, "x.mp3")
        for (bad in listOf("", "  ", "a/b", ".", "..")) {
            assertEquals(FileOpResult.InvalidName, FileOps.rename(a, bad))
            assertEquals(FileOpResult.InvalidName, FileOps.createFolder(dir, bad))
        }
        assertTrue(a.exists())
    }

    @Test
    fun createFolderAndExisting() {
        val dir = tmp.newFolder("Music")
        assertEquals(FileOpResult.Ok(File(dir, "Populară")), FileOps.createFolder(dir, " Populară "))
        assertTrue(File(dir, "Populară").isDirectory)
        assertEquals(FileOpResult.Exists, FileOps.createFolder(dir, "Populară"))
        song(dir, "y.mp3")
        assertEquals(FileOpResult.Exists, FileOps.rename(File(dir, "x.mp3").apply { writeText("a") }, "y"))
    }

    @Test
    fun twoSongsWithTheSameNameInOneMoveIsAConflict() {
        val a = song(tmp.newFolder("Populara"), "Sanda.mp3")
        val b = song(tmp.newFolder("Veche"), "Sanda.mp3")
        val dest = tmp.newFolder("Favorite")
        assertEquals(MoveResult.Conflict(listOf("Sanda.mp3", "Sanda.lrc")), FileOps.move(listOf(a, b), dest))
        assertTrue(a.exists() && b.exists())
        assertEquals(0, dest.list()!!.size)
    }

    @Test
    fun oldNegativesBecomeMp4AndKeepTheirLyricsAndCover() {
        val d = tmp.newFolder("Negative")
        val old = File(d, "Cargo - Ploaia (negativ).m4a").apply { writeText("audio") }
        val lyrics = File(d, "Cargo - Ploaia (negativ).lrc").apply { writeText("[00:01]a") }
        val cover = File(d, ".Cargo - Ploaia (negativ).jpg").apply { writeText("img") }
        val r = FileOps.toMp4(old)
        assertEquals(FileOpResult.Ok(File(d, "Cargo - Ploaia (negativ).mp4")), r)
        assertFalse(old.exists())
        assertEquals("audio", File(d, "Cargo - Ploaia (negativ).mp4").readText())
        assertTrue(lyrics.isFile && cover.isFile)
        // only the app's own negatives are touched, and nothing is overwritten
        assertEquals(null, FileOps.legacyNegativeTarget(File(d, "Cargo - Ploaia.m4a")))
        val again = File(d, "Cargo - Ploaia (negativ).m4a").apply { writeText("x") }
        assertEquals(FileOpResult.Exists, FileOps.toMp4(again))
        assertTrue(again.exists())
    }
}
