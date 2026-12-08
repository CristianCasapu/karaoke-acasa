package ro.cristiancasapu.karaoke.lyrics

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * #47 (owner, 2026-12-07: lyrics are priority zero; by title as the fallback, then the AI): the search a song's ⋮
 * and the search for many songs run is the whole chain, not the first step only.
 */
class QuietLyricsTest {
    @get:Rule val tmp = TemporaryFolder()

    private class Fake(
        val lyrics: ApiResult = ApiResult.NotFound,
        val byTitle: Map<String, VersionsResult> = emptyMap(),
        val ai: ApiGuess? = null,
    ) : LyricsFetcher, LyricsVersions {
        val asked = mutableListOf<String>()
        override suspend fun fetch(artist: String?, title: String, durationSec: Double?) = lyrics
        override suspend fun versions(artist: String?, title: String, durationSec: Double?, rawTitle: String?, lyricist: String?): VersionsResult {
            asked += title
            return byTitle[title] ?: VersionsResult.NotFound
        }
        override suspend fun parse(fileName: String) = ai
    }

    private fun song() = File(tmp.root, "Orizont - Acasa dorului.mp3").apply { writeText("audio") }
    private val guess = TitleGuess("Orizont", "Acasa dorului")
    private fun version(text: String) = ApiVersion("1", "Altcineva", "Acasă dorului", lyrics = ApiLyrics("versuri_org", false, text = text))

    private suspend fun run(api: Fake, audio: File) =
        QuietLyrics.find(LyricsRepository(api), api, audio, guess, 200.0, SearchBudget(), refresh = false)

    @Test
    fun notFoundByArtistTakesTheVersionByTitle(): Unit = runBlocking {
        val s = song()
        val api = Fake(byTitle = mapOf("Acasa dorului" to VersionsResult.Found(listOf(version("Unu\nDoi")))))
        val r = run(api, s)
        assertNotNull(r.lyrics)
        assertEquals("Unu\nDoi", Sidecar.txt(s).readText().trim())
    }

    @Test
    fun thenTheAiReadingOfTheName(): Unit = runBlocking {
        val s = song()
        val api = Fake(ai = ApiGuess("Orizont", "Acasă, la dor"), byTitle = mapOf("Acasă, la dor" to VersionsResult.Found(listOf(version("Trei")))))
        assertNotNull(run(api, s).lyrics)
        assertEquals(listOf("Acasa dorului", "Acasă, la dor"), api.asked)
    }

    /** Emulator test 2026-12-08: "Caută versurile din nou" on a song with lyrics stopped at the first step and said "found". */
    @Test
    fun searchingAgainGoesOnPastTheLyricsAlreadyOnDisk(): Unit = runBlocking {
        val s = song()
        Sidecar.txt(s).writeText("Vechi")
        val api = Fake(byTitle = mapOf("Acasa dorului" to VersionsResult.Found(listOf(version("Nou")))))
        val r = QuietLyrics.find(LyricsRepository(api), api, s, guess, 200.0, SearchBudget(), refresh = true)
        assertTrue(r.found)
        assertEquals("Nou", Sidecar.txt(s).readText().trim())
    }

    @Test
    fun nothingNewKeepsTheOldLyricsButIsNotFound(): Unit = runBlocking {
        val s = song()
        Sidecar.txt(s).writeText("Vechi")
        val api = Fake()
        val r = QuietLyrics.find(LyricsRepository(api), api, s, guess, 200.0, SearchBudget(), refresh = true)
        assertNotNull(r.lyrics)
        assertFalse(r.found)
        assertEquals("Vechi", Sidecar.txt(s).readText().trim())
    }

    @Test
    fun noServerStopsAtOnce(): Unit = runBlocking {
        val api = Fake(lyrics = ApiResult.Offline)
        val r = run(api, song())
        assertNull(r.lyrics)
        assertEquals(emptyList<String>(), api.asked)
    }
}
