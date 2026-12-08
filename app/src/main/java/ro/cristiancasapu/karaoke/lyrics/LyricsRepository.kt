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

/** What became of lyrics written by hand: saved; not written, because some were [FOUND] meanwhile; or the write failed. */
enum class NewSave { SAVED, FOUND, FAILED }

/** [problem] can come with lyrics: e.g. a failed "Caută din nou" keeps the local ones, or they could not be saved. */
data class Loaded(val source: LyricsSource, val lyrics: Lyrics?, val problem: ApiResult? = null) {
    /** Lyrics this search brought; the ones kept from disk after a failed "Caută din nou" carry their problem. */
    val found: Boolean get() = lyrics != null && problem == null
}

/**
 * The lyrics files next to a song: read (.lrc first, then .txt) and written. What is searched and when a version
 * may be saved is decided by [LyricsSearch]; the owner's own files are replaced only by a version chosen here.
 */
class LyricsRepository {

    /** The version picked (by the owner, or the only sure one): it replaces whatever lyrics the song had. */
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

    /**
     * "Scrie versurile": lyrics written by hand for a song that had none. If some appeared meanwhile (a search that
     * ended while the owner typed), nothing is written until he says his take their place ([replace]): written
     * beside them they would never be shown again, written over them the found ones would be lost unasked.
     */
    suspend fun saveNew(audio: File, lyrics: Lyrics, replace: Boolean): NewSave = withContext(Dispatchers.IO) {
        try {
            if (!replace && hasFile(audio)) return@withContext NewSave.FOUND
            write(audio, lyrics, replaceOther = true)
            NewSave.SAVED
        } catch (e: IOException) {
            NewSave.FAILED
        }
    }

    /** Whether a lyrics file with something in it stands next to the song, readable or not. */
    fun hasFile(audio: File): Boolean = listOf(Sidecar.lrc(audio), Sidecar.txt(audio)).any { runCatching { it.isFile && it.length() > 0 }.getOrDefault(true) }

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

    /** The server's lyrics as the app shows them; null when they have no verses. */
    fun toLyrics(a: ApiLyrics): Lyrics? {
        if (a.synced && a.lines.isNotEmpty()) {
            val lines = a.lines.map { LrcLine((it.start * 1000).roundToLong(), it.text) }
            val stanzas = Stanzas.fromApi(a.stanzas, synced = true, verses = lines.map { it.text })
            return Lyrics(true, lines, lines.joinToString("\n") { it.text }, diacriticsRestored = a.diacritics_restored, stanzas = stanzas)
        }
        val text = a.text?.trim('\n')?.takeIf { it.isNotBlank() } ?: return null
        val stanzas = Stanzas.fromApi(a.stanzas, synced = false, verses = Stanzas.verses(text))
        if (stanzas.isNotEmpty()) return Lyrics(false, emptyList(), text, diacriticsRestored = a.diacritics_restored, stanzas = stanzas)
        // No structure from the server (an older one, or a page it could not split): label rows inside the text are
        // read as they will be read back from the file, so the version looks the same now and after it is reopened.
        val (shown, fromText) = Stanzas.decodeTxt(text)
        return Lyrics(false, emptyList(), shown, diacriticsRestored = a.diacritics_restored, stanzas = fromText)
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
