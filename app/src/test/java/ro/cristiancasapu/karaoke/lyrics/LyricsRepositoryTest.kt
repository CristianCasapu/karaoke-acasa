package ro.cristiancasapu.karaoke.lyrics

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class LyricsRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun song(name: String = "Orizont - Acasă.mp3") = File(tmp.root, name).apply { writeText("audio") }
    private val synced = ApiLyrics("lrclib", true, listOf(ApiLine(1.0, 2.0, "Unu"), ApiLine(2.5, 4.0, "Doi")), "Unu\nDoi")
    private val plain = ApiLyrics("versuri_ro", false, emptyList(), "Unu\nDoi\n\nTrei", "u", diacritics_restored = true)
    private val repo = LyricsRepository()

    @Test
    fun localLrcWinsOverTheTxt() = runTest {
        val s = song()
        Sidecar.lrc(s).writeText("[00:01.00]Local \u015fi\n")
        Sidecar.txt(s).writeText("altceva")
        val r = repo.readLocal(s)!!
        assertEquals(LyricsSource.LOCAL_LRC, r.source)
        assertEquals("Local și", r.lyrics!!.lines.single().text)
    }

    @Test
    fun localTxtIsUsedAsIs() = runTest {
        val s = song()
        Sidecar.txt(s).writeText("Unu\n\nDoi")
        val r = repo.readLocal(s)!!
        assertEquals(LyricsSource.LOCAL_TXT, r.source)
        assertEquals("Unu\n\nDoi", r.lyrics!!.text)
        assertFalse(r.lyrics!!.synced)
    }

    @Test
    fun aSongWithoutLyricsFilesReadsNothing() = runTest {
        assertNull(repo.readLocal(song()))
    }

    @Test
    fun aSyncedVersionIsSavedAsLrc() = runTest {
        val s = song()
        val r = repo.choose(s, synced)
        assertEquals(LyricsSource.API, r.source)
        assertTrue(r.lyrics!!.synced)
        val saved = Lrc.parse(Sidecar.lrc(s).readText())
        assertEquals(listOf(1000L, 2500L), saved.lines.map { it.timeMs })
        assertFalse(Sidecar.txt(s).exists())
    }

    @Test
    fun aPlainVersionIsSavedAsTxt() = runTest {
        val s = song()
        val r = repo.choose(s, plain)
        assertEquals("Unu\nDoi\n\nTrei", Sidecar.txt(s).readText())
        assertTrue(r.lyrics!!.diacriticsRestored)
        assertFalse(Sidecar.lrc(s).exists())
    }

    @Test
    fun aVersionWithoutTextSavesNothing() = runTest {
        val s = song()
        val r = repo.choose(s, ApiLyrics("versuri_ro", false, text = " \n"))
        assertNull(r.lyrics)
        assertFalse(Sidecar.lrc(s).exists() || Sidecar.txt(s).exists())
    }

    @Test
    fun theChosenVersionReplacesTheOtherKind() = runTest {
        val s = song()
        Sidecar.lrc(s).writeText("[00:01.00]Vechi\n")
        val r = repo.choose(s, plain)
        assertEquals(LyricsSource.API, r.source)
        assertFalse(Sidecar.lrc(s).exists())
        assertTrue(Sidecar.txt(s).exists())
    }

    @Test
    fun failedWriteKeepsTheOldFileAndNoTemp() {
        val target = File(tmp.root, "x.txt").apply { writeText("vechi") }
        try {
            AtomicText.write(target) { out -> out.write("nou-parțial"); throw IOException("disc plin") }
        } catch (_: IOException) {
        }
        assertEquals("vechi", target.readText())
        assertEquals(listOf("x.txt"), tmp.root.list()!!.sorted())
    }

    @Test
    fun lrcWithoutTimesIsShownAsTextAndLeftAlone() = runTest {
        val s = song()
        Sidecar.lrc(s).writeText("Vers unu\nVers doi\n")
        val r = repo.readLocal(s)!!
        assertEquals(LyricsSource.LOCAL_LRC, r.source)
        assertFalse(r.lyrics!!.synced)
        assertEquals("Vers unu\nVers doi", r.lyrics!!.text)
        assertEquals("Vers unu\nVers doi\n", Sidecar.lrc(s).readText())
    }

    @Test
    fun savingEditedLrcKeepsTheTxt() = runTest {
        val s = song()
        Sidecar.txt(s).writeText("text")
        assertTrue(repo.save(s, Lyrics(true, synced.lines.map { LrcLine((it.start * 1000).toLong(), it.text) }, "Unu\nDoi")))
        assertTrue(Sidecar.lrc(s).isFile && Sidecar.txt(s).isFile)
    }

    @Test
    fun unwritableFolderShowsLyricsWithoutCrashing() = runTest {
        val dir = tmp.newFolder("ro")
        val s = File(dir, "x.mp3").apply { writeText("a") }
        dir.setWritable(false)
        try {
            val r = repo.choose(s, plain)
            assertEquals("Unu\nDoi\n\nTrei", r.lyrics!!.text)
            assertTrue(r.problem is ApiResult.Error)
            assertFalse(repo.save(s, r.lyrics!!))
        } finally {
            dir.setWritable(true)
        }
    }

    // ---- #54: stanzas ----

    private fun stanzasJson(vararg s: String) = kotlinx.serialization.json.Json.parseToJsonElement("[" + s.joinToString(",") + "]")

    @Test
    fun aChosenPlainVersionWithStanzasIsSavedAndReadBack() = runTest {
        val s = song()
        val v = ApiLyrics("genius", false, emptyList(), "Unu\nDoi\n\nTrei", stanzas = stanzasJson(
            """{"kind":"verse","lines":["Unu","Doi"],"line_ids":[]}""", """{"kind":"chorus","lines":["Trei"],"line_ids":[]}""",
        ))
        val saved = repo.choose(s, v).lyrics!!
        assertEquals(listOf(Stanza(StanzaKind.VERSE, 0, 2), Stanza(StanzaKind.CHORUS, 2, 1)), saved.stanzas)
        assertEquals("Unu\nDoi\n\n[Refren]\nTrei", Sidecar.txt(s).readText())
        val back = repo.readLocal(s)!!.lyrics!!
        assertEquals("Unu\nDoi\n\nTrei", back.text)
        assertEquals(saved.stanzas, back.stanzas)
    }

    @Test
    fun aChosenSyncedVersionWithStanzasIsSavedAndReadBack() = runTest {
        val s = song()
        val v = ApiLyrics("lrclib", true, listOf(ApiLine(1.0, 2.0, "Unu"), ApiLine(2.5, 4.0, "Doi")), "Unu\nDoi", stanzas = stanzasJson(
            """{"kind":"verse","lines":["Unu"],"line_ids":[0]}""", """{"kind":"chorus","lines":["Doi"],"line_ids":[1]}""",
        ))
        repo.choose(s, v)
        assertTrue(Sidecar.lrc(s).readText().startsWith("[strofe:v0,c1]\n"))
        val back = repo.readLocal(s)!!.lyrics!!
        assertEquals(listOf(Stanza(StanzaKind.VERSE, 0, 1), Stanza(StanzaKind.CHORUS, 1, 1)), back.stanzas)
        assertEquals(listOf("Unu", "Doi"), back.lines.map { it.text })
    }

    @Test
    fun aVersionWithABrokenStructureIsSavedWithoutIt() = runTest {
        val s = song()
        val v = ApiLyrics("genius", false, emptyList(), "Unu\nDoi", stanzas = stanzasJson("""{"kind":"chorus","lines":["Altceva"],"line_ids":[]}"""))
        val saved = LyricsRepository().choose(s, v).lyrics!!
        assertEquals(emptyList<Stanza>(), saved.stanzas)
        assertEquals("Unu\nDoi", Sidecar.txt(s).readText())
    }

    @Test
    fun aTxtWithoutLabelsIsLeftExactlyAsItWas() = runTest {
        val s = song()
        Sidecar.txt(s).writeText("Unu\n\n\n[x2]\nDoi")
        val l = LyricsRepository().readLocal(s)!!.lyrics!!
        assertEquals("Unu\n\n\n[x2]\nDoi", l.text)
        assertEquals(emptyList<Stanza>(), l.stanzas)
    }

    @Test
    fun anLrcWithAStaleTagStillShowsEveryLine() = runTest {
        val s = song()
        Sidecar.lrc(s).writeText("[strofe:v0,c7]\n[00:01.00]Unu\n[00:02.00]Doi\n")
        val l = LyricsRepository().readLocal(s)!!.lyrics!!
        assertEquals(listOf("Unu", "Doi"), l.lines.map { it.text })
        assertEquals(emptyList<Stanza>(), l.stanzas)
    }

    /**
     * Review finding 7: an older server sends the labels inside the text and no structure. The version is read the
     * way the file will be read back: the label rows are the structure, not verses, at once and not only after the
     * song is opened again.
     */
    @Test
    fun labelsInsideAServerTextBecomeTheStructure() {
        val l = LyricsRepository().toLyrics(ApiLyrics("versuri_org", false, text = "Unu\nDoi\n\n[Refren]\nTrei\nPatru"))!!
        assertEquals("Unu\nDoi\n\nTrei\nPatru", l.text)
        assertEquals(listOf(false, true), l.stanzas.map { it.kind == StanzaKind.CHORUS })
        // A bracketed row that is no label stays a verse, as in the owner's own files.
        assertEquals("Unu\n[x2]\nDoi", LyricsRepository().toLyrics(ApiLyrics("versuri_org", false, text = "Unu\n[x2]\nDoi"))!!.text)
    }

    // ---- "Scrie versurile" (owner, 2026-12-08): lyrics written by hand for a song that had none ----

    private val mine = Lyrics(false, emptyList(), "Scris\nde mână")

    @Test
    fun writtenLyricsAreSavedAsTxt() = runTest {
        val s = song()
        assertEquals(NewSave.SAVED, repo.saveNew(s, mine, replace = false))
        assertTrue(Sidecar.txt(s).isFile)
        assertEquals("Scris\nde mână", repo.readLocal(s)!!.lyrics!!.text)
    }

    /** Review 2026-12-08: a search that ended while the owner typed left a `.lrc`; his `.txt` was written beside it and never shown again. */
    @Test
    fun writtenLyricsDoNotGoUnderTheOnesFoundMeanwhile() = runTest {
        val s = song()
        Sidecar.lrc(s).writeText("[00:01.00]Găsit\n")
        assertEquals(NewSave.FOUND, repo.saveNew(s, mine, replace = false))
        assertFalse(Sidecar.txt(s).exists())
        assertEquals("Găsit", repo.readLocal(s)!!.lyrics!!.lines.single().text)
        // The owner keeps his: they are the song's lyrics from now on.
        assertEquals(NewSave.SAVED, repo.saveNew(s, mine, replace = true))
        assertFalse(Sidecar.lrc(s).exists())
        assertEquals("Scris\nde mână", repo.readLocal(s)!!.lyrics!!.text)
    }

    @Test
    fun aTextFoundMeanwhileIsNotOverwrittenWithoutAsking() = runTest {
        val s = song()
        Sidecar.txt(s).writeText("Găsit")
        assertEquals(NewSave.FOUND, repo.saveNew(s, mine, replace = false))
        assertEquals("Găsit", Sidecar.txt(s).readText())
    }

    /** An empty `.lrc` next to the song is not lyrics: the written text must be what the song shows. */
    @Test
    fun anEmptyLrcDoesNotSwallowTheWrittenText() = runTest {
        val s = song()
        Sidecar.lrc(s).writeText("")
        assertEquals(NewSave.SAVED, repo.saveNew(s, mine, replace = false))
        assertEquals("Scris\nde mână", repo.readLocal(s)!!.lyrics!!.text)
    }

    @Test
    fun aTextThatCannotBeWrittenSaysSo() = runTest {
        val gone = File(File(tmp.root, "dosar care nu este"), "Orizont - Acasă.mp3")
        assertEquals(NewSave.FAILED, repo.saveNew(gone, mine, replace = false))
    }
}
