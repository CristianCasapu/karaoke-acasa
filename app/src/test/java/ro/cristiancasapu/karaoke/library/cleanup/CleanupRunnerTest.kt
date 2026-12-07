package ro.cristiancasapu.karaoke.library.cleanup

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ro.cristiancasapu.karaoke.library.Identity
import ro.cristiancasapu.karaoke.library.Kind
import ro.cristiancasapu.karaoke.library.Source
import ro.cristiancasapu.karaoke.library.tags.Field
import ro.cristiancasapu.karaoke.library.tags.TagFile
import ro.cristiancasapu.karaoke.library.tags.Tags
import ro.cristiancasapu.karaoke.meta.ApiMeta
import ro.cristiancasapu.karaoke.meta.MetaStore
import java.io.File

class CleanupRunnerTest {
    @get:Rule val tmp = TemporaryFolder()
    private val music by lazy { tmp.newFolder("music") }
    private val journal by lazy { CleanupJournal(tmp.newFolder("journal")) }
    private val store by lazy { MetaStore(File(tmp.root, "meta.json")) }
    private val moves = mutableMapOf<File, File>()
    private val scanned = mutableListOf<String>()
    private val runner by lazy {
        CleanupRunner(journal, store, { _, _ -> false }, { m -> moves += m }, { scanned += it })
    }

    private fun song(name: String): File {
        val f = File(music, name)
        javaClass.getResourceAsStream("/tags/sine.mp3")!!.use { i -> f.outputStream().use { i.copyTo(it) } }
        return f
    }

    private fun item(f: File, artist: String, title: String, kind: Kind = Kind.SONG, unsure: Boolean = false, meta: ApiMeta? = null) =
        PlanItem(f, Identity(artist, title, if (meta != null) Source.PROVIDER else Source.AI), kind, unsure, null, meta)

    @Test
    fun renamesWithCompanionsAndWritesTags() = runTest {
        val f = song("track 01.mp3")
        File(music, "track 01.lrc").writeText("[00:01.00]vers")
        val r = runner.run("b1", listOf(item(f, "Cargo", "Ploaia", meta = ApiMeta("Ploaia", "Cargo", "Album", 1995, null, "itunes"))), manual = true) { _, _, _ -> }
        val to = File(music, "Cargo - Ploaia - melodie.mp3")
        assertTrue(to.isFile && !f.exists())
        assertTrue(File(music, "Cargo - Ploaia - melodie.lrc").isFile)
        assertEquals(to, moves[f])
        val t = TagFile.read(to)!!
        assertEquals(listOf("Cargo", "Ploaia", "Album", 1995), listOf(t.artist, t.title, t.album, t.year))
        assertEquals("Album", store.get(to.path)!!.album)
        assertEquals(1, r.renamed)
        assertTrue(scanned.containsAll(listOf(f.path, to.path)))
    }

    @Test
    fun sameTargetInOneBatchGetsSuffix() = runTest {
        val a = song("a.mp3")
        val b = song("b.mp3")
        runner.run("b2", listOf(item(a, "Cargo", "Ploaia"), item(b, "Cargo", "Ploaia")), manual = true) { _, _, _ -> }
        assertTrue(File(music, "Cargo - Ploaia - melodie.mp3").isFile)
        assertTrue(File(music, "Cargo - Ploaia - melodie (2).mp3").isFile)
    }

    @Test
    fun missingFileIsSkippedNotFatal() = runTest {
        val b = song("b.mp3")
        val r = runner.run("b3", listOf(item(File(music, "lipsa.mp3"), "X", "Y"), item(b, "Cargo", "Ploaia")), manual = true) { _, _, _ -> }
        assertEquals(1, r.renamed)
        assertEquals(1, r.unchanged)
    }

    @Test
    fun tagFailureStillRenames() = runTest {
        val f = File(music, "stricat.mp3").apply { writeText("nu e audio") }
        val r = runner.run("b4", listOf(item(f, "Cargo", "Ploaia")), manual = true) { _, _, _ -> }
        assertTrue(File(music, "Cargo - Ploaia - melodie.mp3").isFile)
        assertEquals(1, r.tagFailures)
        assertEquals(1, r.renamed)
    }

    @Test
    fun resumeSkipsDoneItems() = runTest {
        val files = (1..5).map { song("s$it.mp3") }
        journal.begin("b5", manual = true)
        files.take(3).forEachIndexed { n, f -> journal.record("b5", JournalStep(n, f.path, f.path, JournalStep.DONE)) }
        val r = runner.run("b5", files.mapIndexed { n, f -> item(f, "Artist", "Titlu $n") }, manual = true) { _, _, _ -> }
        assertEquals(2, r.renamed)
        assertTrue(files.take(3).all { it.exists() })
        assertNull(journal.pending())
    }

    @Test
    fun undoRestoresNamesAndTags() = runTest {
        val f = song("vechi.mp3")
        TagFile.write(f, Tags("Vechi", "Titlu vechi", null, null, null), setOf(Field.ARTIST, Field.TITLE))
        runner.run("b6", listOf(item(f, "Cargo", "Ploaia", meta = ApiMeta("Ploaia", "Cargo", "Album", 1995, null, "itunes"))), manual = true) { _, _, _ -> }
        assertFalse(f.exists())
        moves.clear()
        assertEquals(1, journal.undo("b6", store) { m -> moves += m })
        assertTrue(f.isFile)
        assertFalse(File(music, "Cargo - Ploaia - melodie.mp3").exists())
        val t = TagFile.read(f)!!
        assertEquals(listOf("Vechi", "Titlu vechi", null, null), listOf(t.artist, t.title, t.album, t.year))
        assertEquals(f, moves[File(music, "Cargo - Ploaia - melodie.mp3")])
        assertTrue(journal.list().none { it.id == "b6" })
    }
}
