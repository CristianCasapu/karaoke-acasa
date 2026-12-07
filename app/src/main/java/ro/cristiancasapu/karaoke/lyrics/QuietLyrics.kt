package ro.cristiancasapu.karaoke.lyrics

import java.io.File

/**
 * The whole lyrics chain where nobody is there to pick (a song's ⋮ "Caută versurile din nou", the search for many
 * songs), #47: artist + title, then every version by title, then the AI's reading of the file name and its
 * versions; the first version (the server ranks the same artist, then synced, then the right length first) is
 * saved. All of it inside [budget] (owner 2026-12-07: under a minute).
 */
object QuietLyrics {
    suspend fun find(
        repo: LyricsRepository, api: LyricsVersions, audio: File, guess: TitleGuess, durationSec: Double?,
        budget: SearchBudget, refresh: Boolean,
    ): Loaded {
        val first = if (refresh) repo.refreshWithin(budget, audio, guess, durationSec) else repo.loadWithin(budget, audio, guess, durationSec)
        if (first.lyrics != null || first.problem == ApiResult.Offline || first.problem == ApiResult.Unauthorized) return first
        val raw = guess.raw ?: audio.nameWithoutExtension
        pick(repo, audio, budget.step { api.versions(guess.artist, guess.title, durationSec, raw) })?.let { return it }
        val ai = budget.step { api.parse(audio.nameWithoutExtension) }?.takeIf { it.title.isNotBlank() }
        if (ai != null && (ai.title != guess.title || ai.artist != guess.artist)) {
            pick(repo, audio, budget.step { api.versions(ai.artist, ai.title, durationSec, raw) })?.let { return it }
        }
        return first
    }

    private suspend fun pick(repo: LyricsRepository, audio: File, r: VersionsResult?): Loaded? {
        val v = (r as? VersionsResult.Found)?.versions?.firstOrNull() ?: return null
        return repo.choose(audio, v.lyrics).takeIf { it.lyrics != null }
    }
}
