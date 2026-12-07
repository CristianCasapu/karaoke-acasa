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
        val a = song(src, "Orizont - Acasă.mp3")
        val dest = File(src, "Orizont").apply { mkdirs() }
        val r = FileOps.move(listOf(a), dest)
        assertEquals(MoveResult.Done(listOf(File(dest, a.name))), r)
        assertTrue(File(dest, "Orizont - Acasă.lrc").isFile)
        assertFalse(a.exists())
        assertEquals("audio-Orizont - Acasă.mp3", File(dest, a.name).readText())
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
        val old = File(d, "Lumenar - Zefirul (negativ).m4a").apply { writeText("audio") }
        val lyrics = File(d, "Lumenar - Zefirul (negativ).lrc").apply { writeText("[00:01]a") }
        val cover = File(d, ".Lumenar - Zefirul (negativ).jpg").apply { writeText("img") }
        val r = FileOps.toMp4(old)
        assertEquals(FileOpResult.Ok(File(d, "Lumenar - Zefirul (negativ).mp4")), r)
        assertFalse(old.exists())
        assertEquals("audio", File(d, "Lumenar - Zefirul (negativ).mp4").readText())
        assertTrue(lyrics.isFile && cover.isFile)
        // only the app's own negatives are touched, and nothing is overwritten
        assertEquals(null, FileOps.legacyNegativeTarget(File(d, "Lumenar - Zefirul.m4a")))
        val again = File(d, "Lumenar - Zefirul (negativ).m4a").apply { writeText("x") }
        assertEquals(FileOpResult.Exists, FileOps.toMp4(again))
        assertTrue(again.exists())
    }

    /**
     * Plan reparații C1: moving to another volume removes the source only when the copy is identical byte for byte;
     * a copy of the same size with other bytes leaves the source in place and the bad copy is removed.
     */
    @Test
    fun aCopyWithOtherBytesKeepsTheSource() {
        val src = tmp.newFolder("A"); val dst = tmp.newFolder("B")
        val a = File(src, "Melodia Unu.mp3").apply { writeText("audio-bun") }
        val to = File(dst, a.name)
        val r = runCatching { FileOps.copyThenRemove(a, to) { f, t -> t.writeText("audio-rău") } }
        assertTrue(r.isFailure)
        assertEquals("audio-bun", a.readText())
        assertFalse(to.exists())
    }

    @Test
    fun anIdenticalCopyRemovesTheSource() {
        val src = tmp.newFolder("A"); val dst = tmp.newFolder("B")
        val a = File(src, "Melodia Unu.mp3").apply { writeBytes(ByteArray(300_000) { (it % 251).toByte() }) }
        val bytes = a.readBytes()
        val to = File(dst, a.name)
        FileOps.copyThenRemove(a, to) { f, t -> f.copyTo(t) }
        assertFalse(a.exists())
        assertTrue(bytes.contentEquals(to.readBytes()))
    }

    /** Final review (#10): a copy cut halfway (card full) leaves nothing in the destination, the source untouched. */
    @Test
    fun aCopyCutHalfwayLeavesNothingBehind() {
        val src = tmp.newFolder("A"); val dst = tmp.newFolder("B")
        val a = File(src, "Melodia Unu.mp3").apply { writeText("audio-bun") }
        val to = File(dst, a.name)
        val r = runCatching { FileOps.copyThenRemove(a, to) { _, t -> t.writeText("aud"); throw java.io.IOException("disc plin") } }
        assertTrue(r.isFailure)
        assertEquals("audio-bun", a.readText())
        assertEquals(emptyList<String>(), dst.list()!!.toList())
    }
}
