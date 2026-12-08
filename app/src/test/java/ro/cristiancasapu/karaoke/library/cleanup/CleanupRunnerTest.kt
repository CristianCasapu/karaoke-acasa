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
import kotlinx.coroutines.CancellationException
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
        val r = runner.run("b1", listOf(item(f, "Lumenar", "Zefirul", meta = ApiMeta("Zefirul", "Lumenar", "Album", 1995, null, "itunes"))), manual = true) { _, _, _ -> }
        val to = File(music, "Lumenar - Zefirul - melodie.mp3")
        assertTrue(to.isFile && !f.exists())
        assertTrue(File(music, "Lumenar - Zefirul - melodie.lrc").isFile)
        assertEquals(to, moves[f])
        val t = TagFile.read(to)!!
        assertEquals(listOf("Lumenar", "Zefirul", "Album", 1995), listOf(t.artist, t.title, t.album, t.year))
        assertEquals("Album", store.get(to.path)!!.album)
        assertEquals(1, r.renamed)
        assertTrue(scanned.containsAll(listOf(f.path, to.path)))
    }

    @Test
    fun sameTargetInOneBatchGetsSuffix() = runTest {
        val a = song("a.mp3")
        val b = song("b.mp3")
        runner.run("b2", listOf(item(a, "Lumenar", "Zefirul"), item(b, "Lumenar", "Zefirul")), manual = true) { _, _, _ -> }
        assertTrue(File(music, "Lumenar - Zefirul - melodie.mp3").isFile)
        assertTrue(File(music, "Lumenar - Zefirul - melodie (2).mp3").isFile)
    }

    @Test
    fun missingFileIsSkippedNotFatal() = runTest {
        val b = song("b.mp3")
        val r = runner.run("b3", listOf(item(File(music, "lipsa.mp3"), "X", "Y"), item(b, "Lumenar", "Zefirul")), manual = true) { _, _, _ -> }
        assertEquals(1, r.renamed)
        assertEquals(1, r.unchanged)
    }

    @Test
    fun tagFailureStillRenames() = runTest {
        val f = File(music, "stricat.mp3").apply { writeText("nu e audio") }
        val r = runner.run("b4", listOf(item(f, "Lumenar", "Zefirul")), manual = true) { _, _, _ -> }
        assertTrue(File(music, "Lumenar - Zefirul - melodie.mp3").isFile)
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
        runner.run("b6", listOf(item(f, "Lumenar", "Zefirul", meta = ApiMeta("Zefirul", "Lumenar", "Album", 1995, null, "itunes"))), manual = true) { _, _, _ -> }
        assertFalse(f.exists())
        moves.clear()
        assertEquals(1, journal.undo("b6", store) { m -> moves += m }.restored)
        assertTrue(f.isFile)
        assertFalse(File(music, "Lumenar - Zefirul - melodie.mp3").exists())
        val t = TagFile.read(f)!!
        assertEquals(listOf("Vechi", "Titlu vechi", null, null), listOf(t.artist, t.title, t.album, t.year))
        assertEquals(f, moves[File(music, "Lumenar - Zefirul - melodie.mp3")])
        assertTrue(journal.list().none { it.id == "b6" })
    }

    /** Emulator test 2026-12-07: the files "Anulează" rewrote leave Android's index; they are reported to be indexed again. */
    @Test
    fun undoReportsTheFilesItWrote() = runTest {
        val f = song("vechi.mp3"); val g = song("altul.mp3")
        TagFile.write(f, Tags("Vechi", "Titlu vechi", null, null, null), setOf(Field.ARTIST, Field.TITLE))
        runner.run("b7", listOf(
            item(f, "Lumenar", "Zefirul", meta = ApiMeta("Zefirul", "Lumenar", "Album", 1995, null, "itunes")),
            item(g, "Artist", "Titlu"),
        ), manual = true) { _, _, _ -> }
        val u = journal.undo("b7", store) {}
        assertEquals(setOf(f, g), u.touched.toSet())
    }

    private fun stopAt(at: Int): (Int, Int, String) -> Unit = { n, _, _ -> if (n == at) throw CancellationException("Oprește") }

    @Test
    fun resumedReportCountsTheFilesDoneBeforeTheStop() = runTest {
        val files = (1..5).map { song("s$it.mp3") }
        val items = files.mapIndexed { n, f -> item(f, "Artist", "Titlu $n") }
        runCatching { runner.run("r1", items, manual = true, progress = stopAt(3)) }
        val r = runner.run("r1", items, manual = true) { _, _, _ -> }
        assertEquals(5, r.renamed)
        assertEquals(5, r.lines.size)
    }

    @Test
    fun replanThatDropsAFileOverwritesNoOtherStep() = runTest {
        val files = (1..3).map { song("s$it.mp3") }
        runCatching { runner.run("r2", files.mapIndexed { n, f -> item(f, "Artist", "Titlu $n") }, manual = true, progress = stopAt(2)) }
        // On resume the plan no longer has the first file (it already looks right).
        val renamedFirst = File(music, "Artist - Titlu 0 - melodie.mp3")
        runner.run("r2", listOf(item(files[1], "Artist", "Titlu 1"), item(files[2], "Artist", "Titlu 2")), manual = true) { _, _, _ -> }
        assertEquals(3, journal.steps("r2").map { it.from }.toSet().size)
        assertEquals(3, journal.undo("r2", store) {}.restored)
        assertTrue(files.all { it.isFile })
        assertFalse(renamedFirst.exists())
    }

    @Test
    fun killBetweenRenameAndJournalIsStillUndoable() = runTest {
        val f = song("vechi.mp3")
        val target = File(music, "Lumenar - Zefirul - melodie.mp3")
        journal.begin("r3", manual = true)
        journal.record("r3", JournalStep(0, f.path, target.path, JournalStep.PLANNED))
        f.renameTo(target) // the process died right after the rename
        assertEquals(1, journal.undo("r3", store) {}.restored)
        assertTrue(f.isFile && !target.exists())
    }

    @Test
    fun resumeAfterAKillFinishesTheRenamedFile() = runTest {
        val f = song("vechi.mp3")
        val target = File(music, "Lumenar - Zefirul - melodie.mp3")
        journal.begin("r4", manual = true)
        journal.record("r4", JournalStep(0, f.path, target.path, JournalStep.PLANNED))
        f.renameTo(target)
        val r = runner.run("r4", listOf(item(f, "Lumenar", "Zefirul", meta = ApiMeta("Zefirul", "Lumenar", "Album", 1995, null, "itunes"))), manual = true) { _, _, _ -> }
        assertEquals(1, r.renamed)
        assertNull(r.lines.single().error)
        assertEquals("Album", TagFile.read(target)!!.album)
        assertEquals("Album", store.get(target.path)!!.album)
    }

    @Test
    fun undoForgetsTheMetadataTheCleanupWrote() = runTest {
        val f = song("vechi.mp3")
        runner.run("r5", listOf(item(f, "Lumenar", "Zefirul", meta = ApiMeta("Zefirul", "Lumenar", "Album", 1995, null, "itunes"))), manual = true) { _, _, _ -> }
        journal.undo("r5", store) {}
        assertNull(store.get(f.path))
        assertNull(store.get(File(music, "Lumenar - Zefirul - melodie.mp3").path))
    }

    @Test
    fun undoKeepsWhatItCouldNotRestore() = runTest {
        val f = song("vechi.mp3")
        runner.run("r6", listOf(item(f, "Lumenar", "Zefirul")), manual = true) { _, _, _ -> }
        song("vechi.mp3") // a new file took the old name: the renamed one cannot go back
        val u = journal.undo("r6", store) {}
        assertEquals(0, u.restored)
        assertEquals(1, u.failed)
        assertTrue(journal.list().any { it.id == "r6" })
    }

    @Test
    fun secondCleanupLeavesSuffixedDuplicatesAlone() = runTest {
        val a = song("a.mp3")
        val b = song("b.mp3")
        runner.run("r7", listOf(item(a, "Lumenar", "Zefirul"), item(b, "Lumenar", "Zefirul")), manual = true) { _, _, _ -> }
        val one = File(music, "Lumenar - Zefirul - melodie.mp3")
        val two = File(music, "Lumenar - Zefirul - melodie (2).mp3")
        val r = runner.run("r8", listOf(item(one, "Lumenar", "Zefirul"), item(two, "Lumenar", "Zefirul")), manual = true) { _, _, _ -> }
        assertTrue(one.isFile && two.isFile)
        assertEquals(0, r.renamed)
    }

    @Test
    fun oneFileThatThrowsDoesNotStopTheBatch() = runTest {
        val a = song("a.mp3")
        val b = song("b.mp3")
        var first = true
        val r = CleanupRunner(journal, store, { _, _ -> false }, {}, {
            if (first) { first = false; throw NoClassDefFoundError("java/awt/Image") }
        }).run("r9", listOf(item(a, "Lumenar", "Zefirul"), item(b, "Orizont", "Norii tai")), manual = true) { _, _, _ -> }
        assertTrue(File(music, "Orizont - Norii tai - melodie.mp3").isFile)
        assertEquals(1, r.lines.count { it.error != null })
        assertNull(journal.pending())
    }

    @Test
    fun unconfirmedIdentityOnlyFillsEmptyTags() = runTest {
        val f = song("vechi.mp3")
        TagFile.write(f, Tags("Vechi", null, null, null, null), setOf(Field.ARTIST))
        runner.run("r10", listOf(item(f, "Lumenar", "Zefirul")), manual = true) { _, _, _ -> }
        val t = TagFile.read(File(music, "Lumenar - Zefirul - melodie.mp3"))!!
        assertEquals("Vechi", t.artist)
        assertEquals("Zefirul", t.title)
    }

    @Test
    fun reasonsAreCodesNotText() = runTest {
        val r = runner.run("r11", listOf(item(File(music, "lipsa.mp3"), "X", "Y")), manual = true) { _, _, _ -> }
        assertEquals(Reasons.MISSING, r.lines.single().reason)
    }

    @Test
    fun stoppedBatchCanBeClosedAndUndone() = runTest {
        val files = (1..3).map { song("s$it.mp3") }
        runCatching { runner.run("r12", files.mapIndexed { n, f -> item(f, "Artist", "Titlu $n") }, manual = true, progress = stopAt(2)) }
        val partial = runner.partial!!
        assertEquals(2, partial.renamed)
        journal.done("r12")
        assertNull(journal.pending())
        assertEquals(2, journal.list().single { it.id == "r12" }.files)
    }

    @Test
    fun unsureLinesKeepThePathAndTheChoices() = runTest {
        val f = song("zdob alt cantec.mp3")
        val choices = listOf(Identity("Zdob", "Alt cantec", Source.RULES), Identity("Altcineva", "Altceva", Source.AI))
        val r = runner.run("c1", listOf(PlanItem(f, choices[0], Kind.SONG, true, null, null, choices)), manual = true) { _, _, _ -> }
        val l = r.lines.single()
        assertEquals(File(music, "Zdob - Alt cantec - melodie.mp3").path, l.path)
        assertEquals(listOf(Choice("Zdob", "Alt cantec", "RULES"), Choice("Altcineva", "Altceva", "AI")), l.choices)
    }

    @Test
    fun theOwnersChoiceRenamesWritesTagsAndIsTrusted() = runTest {
        val f = song("Zdob - Alt cantec - melodie.mp3")
        val r = Report(1, 1, 0, 0, listOf(ReportLine("zdob alt cantec.mp3", f.name, LineStatus.UNSURE, null, "RULES", path = f.path,
            choices = listOf(Choice("Zdob", "Alt cantec", "RULES"), Choice("Altcineva", "Altceva", "AI")))))
        val (file, after) = OwnerChoice.apply(r, 0, "Altcineva", "Altceva", Kind.SONG, store) { m -> moves += m }!!
        assertEquals(File(music, "Altcineva - Altceva - melodie.mp3"), file)
        assertTrue(file.isFile && !f.exists())
        assertEquals(file, moves[f])
        val t = TagFile.read(file)!!
        assertEquals("Altcineva" to "Altceva", t.artist to t.title)
        assertEquals(ro.cristiancasapu.karaoke.meta.Origin.OWNER, store.get(file.path)!!.origin)
        val l = after.lines.single()
        assertEquals(LineStatus.RENAMED, l.status)
        assertEquals(file.name, l.to)
        assertEquals(file.path, l.path)
        assertEquals("APP", l.source)
        assertTrue(l.choices.isEmpty())
        assertEquals(0, after.unsure)
    }

    @Test
    fun choosingTheNameItAlreadyHasOnlyConfirmsIt() = runTest {
        val f = song("Zdob - Alt cantec - melodie.mp3")
        val r = Report(1, 1, 0, 0, listOf(ReportLine("x.mp3", f.name, LineStatus.UNSURE, null, "RULES", path = f.path)))
        val (file, _) = OwnerChoice.apply(r, 0, "Zdob", "Alt cantec", Kind.SONG, store) {}!!
        assertEquals(f, file)
        assertEquals(ro.cristiancasapu.karaoke.meta.Origin.OWNER, store.get(f.path)!!.origin)
    }

    @Test
    fun aChoiceForAFileThatIsGoneChangesNothing() = runTest {
        val r = Report(1, 1, 0, 0, listOf(ReportLine("x.mp3", "y.mp3", LineStatus.UNSURE, null, "AI", path = File(music, "y.mp3").path)))
        assertNull(OwnerChoice.apply(r, 0, "A", "B", Kind.SONG, store) {})
    }

    /** Review, minor 5: organising a song that keeps its name keeps what the app knows about who wrote it. */
    @Test
    fun aSongThatKeepsItsNameKeepsItsCredits() = runTest {
        val f = song("zefirul lumenar.mp3")
        store.put(f.path, ro.cristiancasapu.karaoke.meta.SongInfo(
            title = "Zefirul", artist = "Lumenar", album = "Album", year = 1995, origin = ro.cristiancasapu.karaoke.meta.Origin.PROVIDER,
            lyricist = listOf("Ion Pop"), lyricistSource = "page", composer = listOf("Ana Pop"), composerSource = "page", originalArtist = "Primii", creditsAsked = 2,
        ))
        runner.run("k1", listOf(item(f, "Lumenar", "Zefirul")), manual = true) { _, _, _ -> }
        val info = store.get(File(music, "Lumenar - Zefirul - melodie.mp3").path)!!
        assertEquals(listOf("Ion Pop") to "page", info.lyricist to info.lyricistSource)
        assertEquals(listOf("Ana Pop") to "Primii", info.composer to info.originalArtist)
        assertEquals(2, info.creditsAsked)
        assertEquals("Album" to 1995, info.album to info.year)
    }

    @Test
    fun aSongThatGetsAnotherNameLosesTheOldCredits() = runTest {
        val f = song("ceva.mp3")
        store.put(f.path, ro.cristiancasapu.karaoke.meta.SongInfo(
            title = "Altceva", artist = "Altcineva", origin = ro.cristiancasapu.karaoke.meta.Origin.AI,
            lyricist = listOf("Ion Pop"), lyricistSource = "page", creditsAsked = 2,
        ))
        runner.run("k2", listOf(item(f, "Lumenar", "Zefirul")), manual = true) { _, _, _ -> }
        val info = store.get(File(music, "Lumenar - Zefirul - melodie.mp3").path)!!
        assertEquals(emptyList<String>(), info.lyricist)
        assertEquals(0, info.creditsAsked)
    }

    @Test
    fun theOwnersChoiceOfTheSameNameKeepsTheCredits() = runTest {
        val f = song("Zdob - Alt cantec - melodie.mp3")
        store.put(f.path, ro.cristiancasapu.karaoke.meta.SongInfo(title = "Alt cantec", artist = "Zdob", lyricist = listOf("Ion Pop"), lyricistSource = "page", creditsAsked = 2))
        val r = Report(1, 1, 0, 0, listOf(ReportLine("x.mp3", f.name, LineStatus.UNSURE, null, "RULES", path = f.path)))
        OwnerChoice.apply(r, 0, "Zdob", "Alt cantec", Kind.SONG, store) {}!!
        val info = store.get(f.path)!!
        assertEquals(ro.cristiancasapu.karaoke.meta.Origin.OWNER, info.origin)
        assertEquals(listOf("Ion Pop"), info.lyricist)
    }
}
