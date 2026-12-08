package ro.cristiancasapu.karaoke.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.roundToLong

enum class LyricsSource { LOCAL_LRC, LOCAL_TXT, API, NONE }

/** What the player shows: synced lines (karaoke possible) or plain text, one verse per line. */
data class Lyrics(
    val synced: Boolean,
    val lines: List<LrcLine>,
    val text: String,
    val tags: Map<String, String> = emptyMap(),
    val diacriticsRestored: Boolean = false,
    /** #54: the stanzas, the chorus among them; empty when the structure is unknown (see [Stanzas]). */
    val stanzas: List<Stanza> = emptyList(),
)

/** [problem] can come with lyrics: e.g. a failed "Caută din nou" keeps the local ones, or they could not be saved. */
data class Loaded(val source: LyricsSource, val lyrics: Lyrics?, val problem: ApiResult? = null) {
    /** Lyrics this search brought; the ones kept from disk after a failed "Caută din nou" carry their problem. */
    val found: Boolean get() = lyrics != null && problem == null
}

/**
 * Order: .lrc next to the song, .txt next to the song, then the API (whose answer is saved next to the song).
 * The user's own files are replaced only on an explicit "Caută din nou" that found something.
 */
class LyricsRepository(private val api: LyricsFetcher) {

    suspend fun load(audio: File, guess: TitleGuess, durationSec: Double?): Loaded = withContext(Dispatchers.IO) {
        readLocal(audio) ?: fetchAndSave(audio, guess, durationSec, replaceOther = false)
    }

    suspend fun refresh(audio: File, guess: TitleGuess, durationSec: Double?): Loaded = withContext(Dispatchers.IO) {
        val r = fetchAndSave(audio, guess, durationSec, replaceOther = true)
        if (r.lyrics != null) r else readLocal(audio)?.copy(problem = r.problem) ?: r
    }

    /** The version the owner picked from the list: it replaces whatever lyrics the song had. */
    suspend fun choose(audio: File, chosen: ApiLyrics): Loaded = withContext(Dispatchers.IO) {
        val lyrics = toLyrics(chosen) ?: return@withContext Loaded(LyricsSource.NONE, null, ApiResult.NotFound)
        try {
            write(audio, lyrics, replaceOther = true)
            Loaded(LyricsSource.API, lyrics)
        } catch (e: IOException) {
            Loaded(LyricsSource.API, lyrics, ApiResult.Error("nu am putut salva versurile lângă melodie"))
        }
    }

    /** Saves edited lyrics as the kind being edited; false when the file could not be written. */
    suspend fun save(audio: File, lyrics: Lyrics): Boolean = withContext(Dispatchers.IO) {
        try {
            write(audio, lyrics, replaceOther = false)
            true
        } catch (e: IOException) {
            false
        }
    }

    /** [load] inside the minute; cut by it, the search counts as "not found" so the next steps follow. */
    suspend fun loadWithin(budget: SearchBudget, audio: File, guess: TitleGuess, durationSec: Double?): Loaded =
        budget.step { load(audio, guess, durationSec) } ?: Loaded(LyricsSource.NONE, null, ApiResult.NotFound)

    /**
     * [refresh] inside the minute; cut by it, the lyrics already on disk stay, with the problem shown (final review
     * #2: a slow "Caută din nou" replaced them with "not found").
     */
    suspend fun refreshWithin(budget: SearchBudget, audio: File, guess: TitleGuess, durationSec: Double?): Loaded =
        budget.step { refresh(audio, guess, durationSec) }
            ?: readLocal(audio)?.copy(problem = ApiResult.Offline)
            ?: Loaded(LyricsSource.NONE, null, ApiResult.NotFound)

    fun readLocal(audio: File): Loaded? = try {
        readLocalOrThrow(audio)
    } catch (e: IOException) {
        null
    }

    private fun readLocalOrThrow(audio: File): Loaded? {
        val lrc = Sidecar.lrc(audio)
        if (lrc.isFile) {
            val raw = Diacritics.fixLegacy(lrc.readText()).removePrefix("\uFEFF")
            if (Lrc.looksLikeLrc(raw)) {
                val doc = Lrc.parse(raw)
                if (doc.lines.isNotEmpty()) {
                    val stanzas = Stanzas.decodeLrcTag(doc.tags[Stanzas.LRC_TAG], doc.lines.size)
                    return Loaded(LyricsSource.LOCAL_LRC, Lyrics(true, doc.lines, doc.lines.joinToString("\n") { it.text }, doc.tags - Stanzas.LRC_TAG, stanzas = stanzas))
                }
            } else if (raw.isNotBlank()) {
                // plain lyrics saved with a .lrc name: shown as text, the file is left alone
                return Loaded(LyricsSource.LOCAL_LRC, plain(raw.trim('\n', '\r')))
            }
        }
        val txt = Sidecar.txt(audio)
        if (txt.isFile) {
            val text = Diacritics.fixLegacy(txt.readText()).removePrefix("\uFEFF").trim('\n', '\r')
            if (text.isNotBlank()) return Loaded(LyricsSource.LOCAL_TXT, plain(text))
        }
        return null
    }

    /** A plain text from disk: its label rows, when it has any, become the stanzas. */
    private fun plain(onDisk: String): Lyrics {
        val (text, stanzas) = Stanzas.decodeTxt(onDisk)
        return Lyrics(false, emptyList(), text, stanzas = stanzas)
    }

    private suspend fun fetchAndSave(audio: File, guess: TitleGuess, durationSec: Double?, replaceOther: Boolean): Loaded {
        return when (val r = api.fetch(guess.artist, guess.title, durationSec, guess.raw)) {
            is ApiResult.Found -> {
                val lyrics = toLyrics(r.lyrics) ?: return Loaded(LyricsSource.NONE, null, ApiResult.NotFound)
                try {
                    write(audio, lyrics, replaceOther)
                    Loaded(LyricsSource.API, lyrics)
                } catch (e: IOException) {
                    Loaded(LyricsSource.API, lyrics, ApiResult.Error("nu am putut salva versurile lângă melodie"))
                }
            }
            else -> Loaded(LyricsSource.NONE, null, r)
        }
    }

    private fun toLyrics(a: ApiLyrics): Lyrics? {
        if (a.synced && a.lines.isNotEmpty()) {
            val lines = a.lines.map { LrcLine((it.start * 1000).roundToLong(), it.text) }
            val stanzas = Stanzas.fromApi(a.stanzas, synced = true, verses = lines.map { it.text })
            return Lyrics(true, lines, lines.joinToString("\n") { it.text }, diacriticsRestored = a.diacritics_restored, stanzas = stanzas)
        }
        val text = a.text?.trim('\n')?.takeIf { it.isNotBlank() } ?: return null
        val stanzas = Stanzas.fromApi(a.stanzas, synced = false, verses = Stanzas.verses(text))
        return Lyrics(false, emptyList(), text, diacriticsRestored = a.diacritics_restored, stanzas = stanzas)
    }

    private fun write(audio: File, lyrics: Lyrics, replaceOther: Boolean) {
        val lrc = Sidecar.lrc(audio)
        val plainLrc = !lyrics.synced && !replaceOther && lrc.isFile && !Lrc.looksLikeLrc(lrc.readText())
        val (mine, other) = when {
            lyrics.synced -> lrc to Sidecar.txt(audio)
            plainLrc -> lrc to Sidecar.txt(audio) // edits go back into the plain .lrc the user had
            else -> Sidecar.txt(audio) to lrc
        }
        if (lyrics.synced) {
            val structure = Stanzas.decodeLrcTag(Stanzas.encodeLrcTag(lyrics.stanzas), lyrics.lines.size)
            // The structure first, so the tag is the first row of the file; one that does not fit the lines is dropped.
            val tags = (if (structure.isEmpty()) emptyMap() else mapOf(Stanzas.LRC_TAG to Stanzas.encodeLrcTag(structure))) + (lyrics.tags - Stanzas.LRC_TAG)
            AtomicText.write(mine, Lrc.write(LrcDoc(lyrics.lines, tags)))
        } else {
            AtomicText.write(mine, Stanzas.encodeTxt(lyrics.text, lyrics.stanzas))
        }
        if (replaceOther) other.delete()
    }
}
