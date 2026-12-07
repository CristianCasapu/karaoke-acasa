package ro.cristiancasapu.karaoke.library.tags

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import ro.cristiancasapu.karaoke.library.PendingWrites
import ro.cristiancasapu.karaoke.log.AppLog
import java.io.File

data class FlushResult(val written: Int, val dropped: Int, val postponed: Int)

/**
 * Takes the queued ratings into the files (spec „Favorite și stele”): never the song loaded in the player, never a
 * file that changed since it was rated (only its stamp is renewed), at most [MAX_ATTEMPTS] failures, then given up
 * with a counter in the log. The rating in the app stays whatever happens here.
 */
class RatingWriter(
    val pending: suspend () -> List<PendingWrites.Entry>,
    val ratings: suspend () -> Map<String, Int>,
    val done: suspend (String) -> Unit,
    val retry: suspend (String, Pair<Long, Long>?) -> Unit,
    val write: (File, Int?) -> WriteResult = TagFile::writeRating,
    /** Gets the files written in a pass: the rename over them takes them out of Android's media index. */
    val index: suspend (List<File>) -> Unit = {},
    /**
     * A file now holds [Int?] stars and has a new stamp. The queue removes the entry only if the app still says the
     * same; otherwise it keeps it with the new stamp, so the next pass writes the newer rating (final review 2026-12-07).
     */
    val written: suspend (String, Int?, Pair<Long, Long>?) -> Unit = { p, _, _ -> done(p) },
    /** Only songs inside the folders chosen in Settings are written; the others leave the queue (plan reparații B3). */
    val allowed: suspend (String) -> Boolean = { true },
) {
    suspend fun flush(loadedPath: String?): FlushResult = flush { loadedPath }

    /** [loaded] is asked for each song: one that starts playing during the pass is not written under the player. */
    suspend fun flush(loaded: () -> String?): FlushResult {
        var ok = 0; var dropped = 0; var postponed = 0
        val wrote = mutableListOf<File>()
        for (e in pending()) {
            if (e.path == loaded()) continue
            if (!allowed(e.path)) { done(e.path); dropped++; continue }
            val f = File(e.path)
            val stamp = withContext(Dispatchers.IO) { if (f.isFile) f.length() to f.lastModified() else null }
            // Its folder is missing too: a card not mounted. The entry waits for it without spending attempts (final
            // review #12); the rating in the app stays anyway.
            if (stamp == null && withContext(Dispatchers.IO) { f.parentFile?.isDirectory != true }) { postponed++; continue }
            when {
                // Missing: maybe mid-rename (the queue is remapped right after); it waits, then is given up.
                stamp == null -> if (e.attempts + 1 >= MAX_ATTEMPTS) { done(e.path); dropped++ } else { retry(e.path, null); postponed++ }
                stamp != e.size to e.modified -> { retry(e.path, stamp); postponed++ }
                else -> {
                    // The rating as it is now, not as it was when the pass started.
                    val want = ratings()[e.path]
                    val result = withContext(Dispatchers.IO) { write(f, want) }
                    // The reason reaches the log (class or code only, never a name): "frames", "format", "verify"… (#9).
                    if (result is WriteResult.Failed) AppLog.w("rating", "nescris", mapOf("why" to result.why.substringBefore(':')))
                    if (result is WriteResult.Ok) {
                        val now = withContext(Dispatchers.IO) { if (f.isFile) f.length() to f.lastModified() else null }
                        written(e.path, want, now); ok++; wrote += f
                    } else if (e.attempts + 1 >= MAX_ATTEMPTS) { done(e.path); dropped++ } else retry(e.path, null)
                }
            }
        }
        if (dropped > 0) AppLog.w("rating", "renunțat", mapOf("count" to dropped))
        if (wrote.isNotEmpty()) index(wrote)
        return FlushResult(ok, dropped, postponed)
    }

    companion object { const val MAX_ATTEMPTS = 3 }
}

/** Rated songs that are on disk but not in the scan (their index entry was lost): to be indexed again. */
object RatingIndex {
    /** [tried]: files already handed to the index once; Android may never list them (.nomedia, ringtones). */
    fun lost(rated: Collection<String>, shown: Set<String>, tried: Set<String> = emptySet()): List<File> =
        rated.filter { it !in shown && it !in tried }.map(::File).filter { it.isFile }
}

object RatingTriggers {
    /**
     * The path loaded in the player each time it changes, only once the player is connected: before that the path
     * is unknown (null), and a song the service is already playing must not be written to.
     */
    fun loadedPaths(connected: Flow<Boolean>, path: Flow<String?>): Flow<String?> =
        combine(connected, path) { c, p -> c to p }.filter { it.first }.map { it.second }.distinctUntilChanged()
}
