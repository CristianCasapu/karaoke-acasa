package ro.cristiancasapu.karaoke.lyrics

import org.junit.Assert.assertNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** #54: one request for the versions, then: saved, offered in the window, nothing new, or not found. */
class LyricsSearchTest {
    @get:Rule val tmp = TemporaryFolder()

    private class Fake(var result: VersionsResult, val slowMs: Long = 0) : LyricsVersions {
        val asked = mutableListOf<List<String?>>()
        override suspend fun versions(artist: String?, title: String, durationSec: Double?, rawTitle: String?, lyricist: String?): VersionsResult {
            asked += listOf(artist, title, durationSec?.toString(), rawTitle, lyricist)
            if (slowMs > 0) delay(slowMs)
            return result
        }
    }

    private fun song() = File(tmp.root, "Orizont - Acasa dorului (negativ).mp3").apply { writeText("audio") }
    private val guess = TitleGuess("Orizont", "Acasă dorului")

    private fun version(id: String, text: String?, match: String? = null, synced: Boolean = false) = ApiVersion(
        id, "Altcineva", "Acasă dorului",
        lyrics = if (synced) ApiLyrics("lrclib", true, text.orEmpty().split("\n").mapIndexed { i, t -> ApiLine(i.toDouble(), i + 1.0, t) }, text)
        else ApiLyrics("versuri_org", false, text = text),
        match = match?.let { JsonPrimitive(it) },
    )

    private fun found(vararg v: ApiVersion) = VersionsResult.Found(v.toList())

    private suspend fun find(api: Fake, audio: File, attended: Boolean, lyricist: String? = null, budget: SearchBudget = SearchBudget()) =
        LyricsSearch.find(api, LyricsRepository(), audio, guess, 214.0, lyricist, budget, attended)

    @Test
    fun oneVersionIsSavedWhenTheSongHasNone(): Unit = runBlocking {
        val s = song()
        val r = find(Fake(found(version("1", "Unu\nDoi"))), s, attended = true) as SearchResult.Saved
        assertEquals("1", r.version.id)
        assertEquals("Unu\nDoi", r.loaded.lyrics!!.text)
        assertEquals("Unu\nDoi", Sidecar.txt(s).readText())
    }

    @Test
    fun severalVersionsAreOffered(): Unit = runBlocking {
        val s = song()
        // even a sure first version is not chosen for someone who is there to choose
        val r = find(Fake(found(version("1", "Unu", "artist_title"), version("2", "Doi"))), s, attended = true) as SearchResult.Choose
        assertEquals(listOf("1", "2"), r.versions.map { it.id })
        assertFalse(Sidecar.txt(s).exists())
    }

    @Test
    fun aloneOnlyASureFirstVersionIsSaved(): Unit = runBlocking {
        val s = song()
        val r = find(Fake(found(version("1", "Unu", "artist_title"), version("2", "Doi", "title_only"))), s, attended = false) as SearchResult.Saved
        assertEquals("1", r.version.id)
        assertEquals("Unu", Sidecar.txt(s).readText())
    }

    @Test
    fun aloneAnUnsureListIsOffered(): Unit = runBlocking {
        val s = song()
        for (first in listOf("title_only", "canonical", "ai", null)) {
            val r = find(Fake(found(version("1", "Unu", first), version("2", "Doi", "artist_title"))), s, attended = false)
            assertTrue("$first", r is SearchResult.Choose)
            assertFalse(Sidecar.txt(s).exists())
        }
    }

    @Test
    fun aloneOneVersionIsSaved(): Unit = runBlocking {
        val s = song()
        // an old server gives no match at all
        assertTrue(find(Fake(found(version("1", "Unu"))), s, attended = false) is SearchResult.Saved)
        assertEquals("Unu", Sidecar.txt(s).readText())
    }

    @Test
    fun lyricsOnDiskAreNeverReplaced(): Unit = runBlocking {
        for (attended in listOf(true, false)) {
            val s = song()
            Sidecar.txt(s).writeText("Ale mele")
            val r = find(Fake(found(version("1", "Altele", "artist_title"))), s, attended) as SearchResult.Choose
            assertEquals(listOf("1"), r.versions.map { it.id })
            assertEquals("Ale mele", Sidecar.txt(s).readText())
            assertFalse(Sidecar.lrc(s).exists())
        }
    }

    @Test
    fun theSameTextIsNothingNew(): Unit = runBlocking {
        val s = song()
        Sidecar.txt(s).writeText("Unu\n\n[Refren]\nDoi \n")
        assertEquals(SearchResult.NothingNew, find(Fake(found(version("1", "Unu\nDoi"), version("2", " Unu\n\n\nDoi"))), s, attended = true))
        val r = find(Fake(found(version("1", "Unu\nDoi"), version("2", "Unu\nTrei"))), s, attended = true) as SearchResult.Choose
        assertEquals(listOf("2"), r.versions.map { it.id })
    }

    @Test
    fun aSyncedVersionOfTheSameTextIsStillOffered(): Unit = runBlocking {
        val s = song()
        Sidecar.txt(s).writeText("Unu\nDoi")
        val r = find(Fake(found(version("1", "Unu\nDoi", synced = true))), s, attended = true) as SearchResult.Choose
        assertEquals(listOf("1"), r.versions.map { it.id })
        // but not when the song already has the synced one
        Sidecar.txt(s).delete()
        Sidecar.lrc(s).writeText("[00:00.00]Unu\n[00:01.00]Doi\n")
        assertEquals(SearchResult.NothingNew, find(Fake(found(version("1", "Unu\nDoi", synced = true), version("2", "Unu\nDoi"))), s, attended = true))
    }

    @Test
    fun anEmptyVersionDoesNotCount(): Unit = runBlocking {
        val s = song()
        val r = find(Fake(found(version("1", null), version("2", "  \n "), version("3", "Unu"))), s, attended = true) as SearchResult.Saved
        assertEquals("3", r.version.id)
        val other = File(tmp.root, "Alta.mp3").apply { writeText("a") }
        assertEquals(SearchResult.NotFound, find(Fake(found(version("1", null))), other, attended = true))
    }

    @Test
    fun theRawNameAndLyricistAreSent(): Unit = runBlocking {
        val api = Fake(VersionsResult.NotFound)
        assertEquals(SearchResult.NotFound, find(api, song(), attended = true, lyricist = "Ion Pop"))
        assertEquals(listOf(listOf("Orizont", "Acasă dorului", "214.0", "Orizont - Acasa dorului (negativ)", "Ion Pop")), api.asked)
        // a guess that carries the file name (TitleGuess.from) sends that one
        val named = Fake(VersionsResult.NotFound)
        LyricsSearch.find(named, LyricsRepository(), song(), guess.withRaw("Numele vechi"), null, null, SearchBudget(), attended = true)
        assertEquals("Numele vechi", named.asked.single()[3])
        assertEquals(1, api.asked.size)
    }

    @Test
    fun cutByTheMinuteIsNotFound(): Unit = runBlocking {
        val s = song()
        val r = find(Fake(found(version("1", "Unu")), slowMs = 5_000), s, attended = true, budget = SearchBudget(totalMs = 50))
        assertEquals(SearchResult.NotFound, r)
        assertFalse(Sidecar.txt(s).exists())
    }

    /** Final review 2026-12-07 (#2): a search cut by the minute, or one that fails, keeps the lyrics the song has. */
    @Test
    fun aCutOrFailedSearchKeepsTheLyricsOnDisk(): Unit = runBlocking {
        val s = song()
        Sidecar.lrc(s).writeText("[00:01.00]Vechi\n")
        assertEquals(SearchResult.NotFound, find(Fake(found(version("1", "Nou")), slowMs = 5_000), s, attended = true, budget = SearchBudget(totalMs = 50)))
        assertEquals(SearchResult.Failed(ApiResult.Offline), find(Fake(VersionsResult.Failed(ApiResult.Offline)), s, attended = true))
        assertEquals(SearchResult.NotFound, find(Fake(VersionsResult.NotFound), s, attended = false))
        assertEquals("[00:01.00]Vechi\n", Sidecar.lrc(s).readText())
        assertFalse(Sidecar.txt(s).exists())
    }

    @Test
    fun offlineIsFailed(): Unit = runBlocking {
        for (p in listOf(ApiResult.Offline, ApiResult.Unauthorized, ApiResult.Error("HTTP 500"))) {
            assertEquals(SearchResult.Failed(p), find(Fake(VersionsResult.Failed(p)), song(), attended = false))
        }
    }

    @Test
    fun aVersionThatCannotBeSavedIsStillShown(): Unit = runBlocking {
        val dir = tmp.newFolder("ro")
        val s = File(dir, "Piesa.mp3").apply { writeText("a") }
        dir.setWritable(false)
        try {
            val r = find(Fake(found(version("1", "Unu"))), s, attended = true) as SearchResult.Saved
            assertEquals("Unu", r.loaded.lyrics!!.text)
            assertTrue(r.loaded.problem is ApiResult.Error)
        } finally {
            dir.setWritable(true)
        }
    }

    // ---- final review: two searches for one song, and files the app cannot read ----

    /** Writes the song's lyrics while the request is on its way, as another search for the same song would. */
    private inner class Racing(val audio: File, val result: VersionsResult) : LyricsVersions {
        override suspend fun versions(artist: String?, title: String, durationSec: Double?, rawTitle: String?, lyricist: String?): VersionsResult {
            File(audio.parentFile, audio.nameWithoutExtension + ".txt").writeText("Unu\nDoi")
            return result
        }
    }

    private suspend fun search(api: LyricsVersions, audio: File) =
        LyricsSearch.search(api, LyricsRepository(), audio, guess, 214.0, null, SearchBudget(), attended = true)

    /**
     * Review finding 1: the song had no lyrics when the search began, another search saved them meanwhile. The end
     * of this one carries the lyrics now on disk, so the panel shows them and not "Hai să le căutăm altfel".
     */
    @Test
    fun aSearchThatLostTheRaceEndsWithTheLyricsOnDisk() = runBlocking {
        val s = song()
        val end = search(Racing(s, found(version("1", "Unu\nDoi"))), s)
        assertEquals(SearchResult.NothingNew, end.result)
        assertEquals("Unu\nDoi", end.local?.text)
    }

    @Test
    fun everyEndCarriesTheLyricsOnDisk() = runBlocking {
        val a = song()
        assertEquals("Unu\nDoi", search(Racing(a, VersionsResult.NotFound), a).local?.text)
        assertEquals("Unu\nDoi", search(Racing(a, VersionsResult.Failed(ApiResult.Offline)), a).local?.text)
        val other = search(Racing(a, found(version("1", "Unu\nDoi"), version("2", "Altele"))), a)
        assertTrue(other.result is SearchResult.Choose)
        assertEquals("Unu\nDoi", other.local?.text)
    }

    @Test
    fun aSavedSearchEndsWithWhatItSaved() = runBlocking {
        val s = song()
        val end = search(Fake(found(version("1", "Trei\nPatru"))), s)
        assertTrue(end.result is SearchResult.Saved)
        assertEquals("Trei\nPatru", end.local?.text)
        assertNull(search(Fake(VersionsResult.NotFound), File(tmp.root, "Alta - Fara versuri.mp3").apply { writeText("a") }).local)
    }

    /**
     * Review finding 11: a lyrics file is there but the app reads nothing from it. It is the owner's file: nothing
     * replaces it by itself; what was found waits to be chosen.
     */
    @Test
    fun aLyricsFileTheAppCannotReadIsNotReplacedByItself() = runBlocking {
        val s = song()
        val mine = File(s.parentFile, s.nameWithoutExtension + ".lrc").apply { writeText(" \n \n") }
        for (attended in listOf(true, false)) {
            val r = find(Fake(found(version("1", "Unu\nDoi", "artist_title"))), s, attended)
            assertTrue("$attended $r", r is SearchResult.Choose)
            assertEquals(" \n \n", mine.readText())
            assertFalse(File(s.parentFile, s.nameWithoutExtension + ".txt").exists())
        }
    }

    /**
     * Owner, 2026-12-08: a lone version found only by its title (or by the AI) may be another song with the same
     * name. It is never saved by itself: it waits in the window, with or without someone there.
     */
    @Test
    fun aLoneVersionFoundOnlyByItsTitleWaitsToBeChosen(): Unit = runBlocking {
        for (match in listOf("title_only", "ai")) for (attended in listOf(true, false)) {
            val s = song()
            val r = find(Fake(found(version("1", "Unu\nDoi", match))), s, attended)
            assertEquals("$match $attended", listOf("1"), (r as? SearchResult.Choose)?.versions?.map { it.id })
            assertFalse(Sidecar.txt(s).exists())
            s.delete()
        }
    }

    @Test
    fun aLoneVersionFoundByArtistAndTitleIsStillSaved(): Unit = runBlocking {
        // no match at all is an older server: as before
        for (match in listOf("artist_title", "canonical", null, "ceva nou")) for (attended in listOf(true, false)) {
            val s = song()
            assertTrue("$match $attended", find(Fake(found(version("1", "Unu\nDoi", match))), s, attended) is SearchResult.Saved)
            Sidecar.txt(s).delete(); s.delete()
        }
    }

    /**
     * #57: a version the owner corrected is offered even when its verses read the same as the saved ones (a fix of
     * the times alone), unless it is the very text the song already has.
     */
    @Test
    fun aCorrectedVersionIsNeverHiddenAsTheSameText(): Unit = runBlocking {
        val s = song()
        Sidecar.txt(s).writeText("Unu\nDoi")
        fun revised(ref: String, at: String?) = version("1", "Unu\nDoi").let {
            it.copy(lyrics = it.lyrics.copy(refRaw = JsonPrimitive(ref), revisedRaw = at?.let { d -> JsonPrimitive(d) }))
        }
        suspend fun ask(v: ApiVersion, saved: String?) =
            LyricsSearch.find(Fake(found(v)), LyricsRepository(), s, guess, 214.0, null, SearchBudget(), attended = true, savedRef = saved)
        assertTrue(ask(revised("bbbb", "2026-12-09T10:00:00Z"), "aaaa") is SearchResult.Choose)
        // Lyrics saved before the server gave refs: the same words are not offered again at every search.
        assertEquals(SearchResult.NothingNew, ask(revised("bbbb", "2026-12-09T10:00:00Z"), null))
        assertEquals(SearchResult.NothingNew, ask(revised("bbbb", "2026-12-09T10:00:00Z"), "bbbb"))
        assertEquals(SearchResult.NothingNew, ask(revised("bbbb", null), "aaaa"))
    }


    /**
     * #58 (server: `timing_fits`): synced lyrics whose times were made for a recording of another length are never
     * saved without being looked at; the same text without times, or times that fit, is saved as before.
     */
    @Test
    fun timesThatDoNotFitWaitToBeChosen(): Unit = runBlocking {
        fun timed(fits: Boolean?) = version("1", "Unu\nDoi", "artist_title", synced = true).let {
            it.copy(timingRaw = fits?.let { f -> JsonPrimitive(f) })
        }
        for (attended in listOf(true, false)) {
            val s = song()
            assertTrue("$attended", find(Fake(found(timed(false))), s, attended) is SearchResult.Choose)
            assertFalse(Sidecar.lrc(s).exists())
            s.delete()
        }
        for (fits in listOf(true, null)) {
            val s = song()
            assertTrue("$fits", find(Fake(found(timed(fits))), s, attended = true) is SearchResult.Saved)
            Sidecar.lrc(s).delete(); s.delete()
        }
    }
}
