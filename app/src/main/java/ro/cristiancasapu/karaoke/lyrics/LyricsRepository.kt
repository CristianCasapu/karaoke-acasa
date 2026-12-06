package ro.cristiancasapu.karaoke.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToLong

enum class LyricsSource { LOCAL_LRC, LOCAL_TXT, API, NONE }

/** What the player shows: synced lines (karaoke possible) or plain text, one verse per line. */
data class Lyrics(
    val synced: Boolean,
    val lines: List<LrcLine>,
    val text: String,
    val tags: Map<String, String> = emptyMap(),
    val diacriticsRestored: Boolean = false,
)

data class Loaded(val source: LyricsSource, val lyrics: Lyrics?, val problem: ApiResult? = null)

/** Order: .lrc next to the song, .txt next to the song, then the API (whose answer is saved next to the song). */
class LyricsRepository(private val api: LyricsFetcher) {

    suspend fun load(audio: File, guess: TitleGuess, durationSec: Double?): Loaded = withContext(Dispatchers.IO) {
        readLocal(audio) ?: fetchAndSave(audio, guess, durationSec)
    }

    suspend fun refresh(audio: File, guess: TitleGuess, durationSec: Double?): Loaded = withContext(Dispatchers.IO) {
        fetchAndSave(audio, guess, durationSec)
    }

    suspend fun save(audio: File, lyrics: Lyrics) = withContext(Dispatchers.IO) { write(audio, lyrics) }

    fun readLocal(audio: File): Loaded? {
        val lrc = Sidecar.lrc(audio)
        if (lrc.isFile) {
            val doc = Lrc.parse(Diacritics.fixLegacy(lrc.readText()))
            if (doc.lines.isNotEmpty()) {
                return Loaded(LyricsSource.LOCAL_LRC, Lyrics(true, doc.lines, doc.lines.joinToString("\n") { it.text }, doc.tags))
            }
        }
        val txt = Sidecar.txt(audio)
        if (txt.isFile) {
            val text = Diacritics.fixLegacy(txt.readText()).trim('\n', '\r')
            if (text.isNotBlank()) return Loaded(LyricsSource.LOCAL_TXT, Lyrics(false, emptyList(), text))
        }
        return null
    }

    private suspend fun fetchAndSave(audio: File, guess: TitleGuess, durationSec: Double?): Loaded {
        return when (val r = api.fetch(guess.artist, guess.title, durationSec)) {
            is ApiResult.Found -> {
                val lyrics = toLyrics(r.lyrics) ?: return Loaded(LyricsSource.NONE, null, ApiResult.NotFound)
                write(audio, lyrics)
                Loaded(LyricsSource.API, lyrics)
            }
            else -> Loaded(LyricsSource.NONE, null, r)
        }
    }

    private fun toLyrics(a: ApiLyrics): Lyrics? {
        if (a.synced && a.lines.isNotEmpty()) {
            val lines = a.lines.map { LrcLine((it.start * 1000).roundToLong(), it.text) }
            return Lyrics(true, lines, lines.joinToString("\n") { it.text }, diacriticsRestored = a.diacritics_restored)
        }
        val text = a.text?.trim('\n')?.takeIf { it.isNotBlank() } ?: return null
        return Lyrics(false, emptyList(), text, diacriticsRestored = a.diacritics_restored)
    }

    private fun write(audio: File, lyrics: Lyrics) {
        if (lyrics.synced) {
            AtomicText.write(Sidecar.lrc(audio), Lrc.write(LrcDoc(lyrics.lines, lyrics.tags)))
            Sidecar.txt(audio).delete()
        } else {
            AtomicText.write(Sidecar.txt(audio), lyrics.text)
            Sidecar.lrc(audio).delete()
        }
    }
}
