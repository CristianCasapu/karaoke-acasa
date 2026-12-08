package ro.cristiancasapu.karaoke.lyrics

import java.io.File

/** What one lyrics search ends with (#54). */
sealed interface SearchResult {
    /** Saved next to the song; [version] carries its credits. [loaded] has a problem when the file could not be written. */
    data class Saved(val loaded: Loaded, val version: ApiVersion) : SearchResult
    /** Several versions, or one that would replace the song's lyrics: the owner chooses in the window. */
    data class Choose(val versions: List<ApiVersion>) : SearchResult
    /** The song has lyrics and every version found is the same text. */
    data object NothingNew : SearchResult
    data object NotFound : SearchResult
    data class Failed(val problem: ApiResult) : SearchResult
}

/**
 * The one way lyrics are searched (#54, ringtone-api 0.9.0): a single request for every version, the server doing
 * the rest (without the artist, the canonical name, the AI assistant). Then:
 * - lyrics the song already has are never replaced here: what was found is offered, to be chosen in the window;
 * - a song without lyrics gets the only version found; with someone there to choose ([attended]) several versions
 *   are offered; with nobody there the first is saved only when the server matched the artist and the title
 *   (D-0009), else they wait for the owner.
 * All inside [budget] (owner 2026-12-07: under a minute); a search cut by it counts as "not found".
 */
object LyricsSearch {
    suspend fun find(
        api: LyricsVersions, repo: LyricsRepository, audio: File, guess: TitleGuess, durationSec: Double?,
        lyricist: String?, budget: SearchBudget, attended: Boolean,
    ): SearchResult {
        val raw = guess.raw ?: audio.nameWithoutExtension
        val found = when (val r = budget.step { api.versions(guess.artist, guess.title, durationSec, raw, lyricist) }) {
            null, VersionsResult.NotFound -> return SearchResult.NotFound
            is VersionsResult.Failed -> return SearchResult.Failed(r.problem)
            is VersionsResult.Found -> r.versions
        }
        // A version without verses is not a version: "one version" must mean one that can be shown and saved.
        val usable = found.mapNotNull { v -> repo.toLyrics(v.lyrics)?.let { v to it } }
        if (usable.isEmpty()) return SearchResult.NotFound
        val local = repo.readLocal(audio)?.lyrics
        if (local != null) {
            val mine = verses(local)
            // The same words again are nothing new, unless they now come with times and the song's own have none.
            val other = usable.filter { (_, l) -> verses(l) != mine || (l.synced && !local.synced) }
            return if (other.isEmpty()) SearchResult.NothingNew else SearchResult.Choose(other.map { it.first })
        }
        val first = usable.first().first
        val alone = usable.size == 1
        if (alone || (!attended && first.sureMatch)) {
            val saved = repo.choose(audio, first.lyrics)
            return if (saved.lyrics != null) SearchResult.Saved(saved, first) else SearchResult.NotFound
        }
        return SearchResult.Choose(usable.map { it.first })
    }

    private fun verses(l: Lyrics): List<String> =
        if (l.synced) l.lines.map { it.text.trim() }.filter { it.isNotEmpty() } else Stanzas.verses(l.text)
}
