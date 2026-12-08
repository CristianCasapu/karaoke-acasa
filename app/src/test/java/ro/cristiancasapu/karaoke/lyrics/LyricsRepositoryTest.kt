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

    private class FakeApi(var result: ApiResult) : LyricsFetcher {
        var calls = 0
        override suspend fun fetch(artist: String?, title: String, durationSec: Double?): ApiResult {
            calls++
            return result
        }
    }

    private fun song(name: String = "Orizont - Acasă.mp3") = File(tmp.root, name).apply { writeText("audio") }
    private val guess = TitleGuess("Orizont", "Acasă")
    private val synced = ApiLyrics("lrclib", true, listOf(ApiLine(1.0, 2.0, "Unu"), ApiLine(2.5, 4.0, "Doi")), "Unu\nDoi")
    private val plain = ApiLyrics("versuri_ro", false, emptyList(), "Unu\nDoi\n\nTrei", "u", diacritics_restored = true)

    @Test
    fun localLrcWinsWithoutNetwork() = runTest {
        val s = song()
        Sidecar.lrc(s).writeText("[00:01.00]Local \u015fi\n")
        Sidecar.txt(s).writeText("altceva")
        val api = FakeApi(ApiResult.NotFound)
        val r = LyricsRepository(api).load(s, guess, 200.0)
        assertEquals(LyricsSource.LOCAL_LRC, r.source)
        assertEquals("Local și", r.lyrics!!.lines.single().text)
        assertEquals(0, api.calls)
    }

    @Test
    fun localTxtIsUsedAsIs() = runTest {
        val s = song()
        Sidecar.txt(s).writeText("Unu\n\nDoi")
        val r = LyricsRepository(FakeApi(ApiResult.NotFound)).load(s, guess, null)
        assertEquals(LyricsSource.LOCAL_TXT, r.source)
        assertEquals("Unu\n\nDoi", r.lyrics!!.text)
        assertFalse(r.lyrics!!.synced)
    }

    @Test
    fun syncedFromApiIsSavedAsLrc() = runTest {
        val s = song()
        val r = LyricsRepository(FakeApi(ApiResult.Found(synced))).load(s, guess, 200.0)
        assertEquals(LyricsSource.API, r.source)
        assertTrue(r.lyrics!!.synced)
        val saved = Lrc.parse(Sidecar.lrc(s).readText())
        assertEquals(listOf(1000L, 2500L), saved.lines.map { it.timeMs })
        assertFalse(Sidecar.txt(s).exists())
    }

    @Test
    fun plainFromApiIsSavedAsTxt() = runTest {
        val s = song()
        val r = LyricsRepository(FakeApi(ApiResult.Found(plain))).load(s, guess, null)
        assertEquals("Unu\nDoi\n\nTrei", Sidecar.txt(s).readText())
        assertTrue(r.lyrics!!.diacriticsRestored)
        assertFalse(Sidecar.lrc(s).exists())
    }

    @Test
    fun notFoundAndErrorsSaveNothing() = runTest {
        for (res in listOf(ApiResult.NotFound, ApiResult.Offline, ApiResult.Unauthorized, ApiResult.Error("x"))) {
            val s = song()
            val r = LyricsRepository(FakeApi(res)).load(s, guess, null)
            assertEquals(LyricsSource.NONE, r.source)
            assertNull(r.lyrics)
            assertEquals(res, r.problem)
            assertFalse(Sidecar.lrc(s).exists() || Sidecar.txt(s).exists())
        }
    }

    @Test
    fun refreshReplacesTheOtherKind() = runTest {
        val s = song()
        Sidecar.lrc(s).writeText("[00:01.00]Vechi\n")
        val r = LyricsRepository(FakeApi(ApiResult.Found(plain))).refresh(s, guess, null)
        assertEquals(LyricsSource.API, r.source)
        assertFalse(Sidecar.lrc(s).exists())
        assertTrue(Sidecar.txt(s).exists())
    }

    /** Final review (#2): a "Caută din nou" cut by the minute keeps the lyrics the song already has. */
    @Test
    fun aCutRefreshKeepsTheLocalLyrics() = runTest {
        val s = song()
        Sidecar.lrc(s).writeText("[00:01.00]Vechi\n")
        val slow = object : LyricsFetcher {
            override suspend fun fetch(artist: String?, title: String, durationSec: Double?): ApiResult {
                kotlinx.coroutines.delay(10_000); return ApiResult.Found(plain)
            }
        }
        val r = LyricsRepository(slow).refreshWithin(SearchBudget(totalMs = 100), s, guess, null)
        assertEquals("Vechi", r.lyrics!!.lines.single().text)
        assertTrue(r.problem != null && r.problem != ApiResult.NotFound)
    }

    /** Without lyrics on disk, a cut search counts as "not found", so the next steps (versions, manual) follow. */
    @Test
    fun aCutLoadWithoutLocalLyricsIsNotFound() = runTest {
        val slow = object : LyricsFetcher {
            override suspend fun fetch(artist: String?, title: String, durationSec: Double?): ApiResult {
                kotlinx.coroutines.delay(10_000); return ApiResult.Found(plain)
            }
        }
        val r = LyricsRepository(slow).loadWithin(SearchBudget(totalMs = 100), song(), guess, null)
        assertEquals(null, r.lyrics)
        assertEquals(ApiResult.NotFound, r.problem)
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
    fun failedRefreshKeepsTheLocalLyrics() = runTest {
        val s = song()
        Sidecar.lrc(s).writeText("[00:01.00]Local\n")
        val r = LyricsRepository(FakeApi(ApiResult.Offline)).refresh(s, guess, null)
        assertEquals(LyricsSource.LOCAL_LRC, r.source)
        assertEquals("Local", r.lyrics!!.text)
        assertEquals(ApiResult.Offline, r.problem)
    }

    @Test
    fun lrcWithoutTimesIsShownAsTextAndNeverOverwritten() = runTest {
        val s = song()
        Sidecar.lrc(s).writeText("Vers unu\nVers doi\n")
        val api = FakeApi(ApiResult.Found(synced))
        val r = LyricsRepository(api).load(s, guess, null)
        assertEquals(LyricsSource.LOCAL_LRC, r.source)
        assertFalse(r.lyrics!!.synced)
        assertEquals("Vers unu\nVers doi", r.lyrics!!.text)
        assertEquals(0, api.calls)
        assertEquals("Vers unu\nVers doi\n", Sidecar.lrc(s).readText())
    }

    @Test
    fun savingEditedLrcKeepsTheTxt() = runTest {
        val s = song()
        Sidecar.txt(s).writeText("text")
        assertTrue(LyricsRepository(FakeApi(ApiResult.NotFound)).save(s, Lyrics(true, synced.lines.map { LrcLine((it.start * 1000).toLong(), it.text) }, "Unu\nDoi")))
        assertTrue(Sidecar.lrc(s).isFile && Sidecar.txt(s).isFile)
    }

    @Test
    fun unwritableFolderShowsLyricsWithoutCrashing() = runTest {
        val dir = tmp.newFolder("ro")
        val s = File(dir, "x.mp3").apply { writeText("a") }
        dir.setWritable(false)
        try {
            val r = LyricsRepository(FakeApi(ApiResult.Found(plain))).load(s, guess, null)
            assertEquals("Unu\nDoi\n\nTrei", r.lyrics!!.text)
            assertTrue(r.problem is ApiResult.Error)
            assertFalse(LyricsRepository(FakeApi(ApiResult.NotFound)).save(s, r.lyrics!!))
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
        val repo = LyricsRepository { _, _, _ -> ApiResult.NotFound }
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
        val repo = LyricsRepository { _, _, _ -> ApiResult.NotFound }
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
        val saved = LyricsRepository { _, _, _ -> ApiResult.NotFound }.choose(s, v).lyrics!!
        assertEquals(emptyList<Stanza>(), saved.stanzas)
        assertEquals("Unu\nDoi", Sidecar.txt(s).readText())
    }

    @Test
    fun aTxtWithoutLabelsIsLeftExactlyAsItWas() = runTest {
        val s = song()
        Sidecar.txt(s).writeText("Unu\n\n\n[x2]\nDoi")
        val l = LyricsRepository { _, _, _ -> ApiResult.NotFound }.readLocal(s)!!.lyrics!!
        assertEquals("Unu\n\n\n[x2]\nDoi", l.text)
        assertEquals(emptyList<Stanza>(), l.stanzas)
    }

    @Test
    fun anLrcWithAStaleTagStillShowsEveryLine() = runTest {
        val s = song()
        Sidecar.lrc(s).writeText("[strofe:v0,c7]\n[00:01.00]Unu\n[00:02.00]Doi\n")
        val l = LyricsRepository { _, _, _ -> ApiResult.NotFound }.readLocal(s)!!.lyrics!!
        assertEquals(listOf("Unu", "Doi"), l.lines.map { it.text })
        assertEquals(emptyList<Stanza>(), l.stanzas)
    }
}
