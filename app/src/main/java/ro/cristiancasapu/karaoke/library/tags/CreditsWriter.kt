package ro.cristiancasapu.karaoke.library.tags

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ro.cristiancasapu.karaoke.library.PendingWrites
import ro.cristiancasapu.karaoke.log.AppLog
import java.io.File

/**
 * Takes the queued credits into the files (#54, D-0008): who wrote the verses and the music, the album and the year,
 * each only where the file's own tag is empty. The same care as for the stars ([RatingWriter]): never the song
 * loaded in the player, never a file that changed since it was queued (only its stamp is renewed), never a file
 * outside the chosen folders, at most [MAX_ATTEMPTS] failures. What the app knows stays whatever happens here.
 */
class CreditsWriter(
    val pending: suspend () -> List<PendingWrites.Entry>,
    /** The sure values to write for that path (see CreditRules.wantedTags); null when there is none. */
    val credits: suspend (String) -> Tags?,
    val done: suspend (String) -> Unit,
    val retry: suspend (String, Pair<Long, Long>?) -> Unit,
    val read: (File) -> Tags? = TagFile::read,
    val write: (File, Tags, Set<Field>) -> WriteResult = { f, t, o -> TagFile.write(f, t, o, keepFrames = true) },
    /** Gets the files written in a pass: the rename over them takes them out of Android's media index. */
    val index: suspend (List<File>) -> Unit = {},
    val allowed: suspend (String) -> Boolean = { true },
    val written: suspend (String) -> Unit = {},
    /** Whether the app has the song's information at hand; false right after a start or a move. */
    val known: suspend (String) -> Boolean = { true },
) {
    /** [loaded] is asked for each song: one that starts playing during the pass is not written under the player. */
    suspend fun flush(loaded: () -> String?): FlushResult {
        var ok = 0; var dropped = 0; var postponed = 0
        val wrote = mutableListOf<File>()
        for (e in pending()) {
            if (e.path == loaded()) continue
            if (!allowed(e.path)) { done(e.path); dropped++; continue }
            val f = File(e.path)
            val stamp = withContext(Dispatchers.IO) { if (f.isFile) f.length() to f.lastModified() else null }
            // Its folder is missing too: a card not mounted. The entry waits for it without spending attempts.
            if (stamp == null && withContext(Dispatchers.IO) { f.parentFile?.isDirectory != true }) { postponed++; continue }
            when {
                // Missing: maybe mid-rename (the queue is remapped right after); it waits, then is given up.
                stamp == null -> if (e.attempts + 1 >= MAX_ATTEMPTS) { done(e.path); dropped++ } else { retry(e.path, null); postponed++ }
                stamp != e.size to e.modified -> { retry(e.path, stamp); postponed++ }
                // The app does not have the song's information at hand yet: the entry waits, a few passes at most.
                !known(e.path) -> if (e.attempts + 1 >= MAX_ATTEMPTS) { done(e.path); dropped++ } else { retry(e.path, null); postponed++ }
                else -> {
                    val want = credits(e.path)
                    if (want == null) { done(e.path); continue }
                    // A file the library cannot read is left alone for good.
                    val have = withContext(Dispatchers.IO) { read(f) }
                    if (have == null) { done(e.path); dropped++; continue }
                    if (!missing(have, want)) { done(e.path); continue }
                    // Nothing is overwritten: the owner's own tags always stay.
                    val result = withContext(Dispatchers.IO) { write(f, want, emptySet()) }
                    when {
                        result is WriteResult.Ok -> { written(e.path); done(e.path); ok++; wrote += f }
                        else -> {
                            // The reason reaches the log (a class or a code only, never a name).
                            AppLog.w("credits", "nescris", mapOf("why" to (result as WriteResult.Failed).why.substringBefore(':')))
                            if (e.attempts + 1 >= MAX_ATTEMPTS) { done(e.path); dropped++ } else { retry(e.path, null); postponed++ }
                        }
                    }
                }
            }
        }
        if (dropped > 0) AppLog.w("credits", "abandonat", mapOf("count" to dropped))
        if (wrote.isNotEmpty()) index(wrote)
        return FlushResult(ok, dropped, postponed)
    }

    companion object {
        const val MAX_ATTEMPTS = 3

        /** Whether [want] has something for a field that is empty in the file. */
        fun missing(have: Tags, want: Tags): Boolean =
            (want.lyricist != null && have.lyricist == null) || (want.composer != null && have.composer == null) ||
                (want.album != null && have.album == null) || (want.year != null && have.year == null)
    }
}
