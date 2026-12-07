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
) {
    suspend fun flush(loadedPath: String?): FlushResult {
        var written = 0; var dropped = 0; var postponed = 0
        val stars = ratings()
        for (e in pending()) {
            if (e.path == loadedPath) continue
            val f = File(e.path)
            val stamp = withContext(Dispatchers.IO) { if (f.isFile) f.length() to f.lastModified() else null }
            when {
                stamp == null -> { done(e.path); dropped++ }
                stamp != e.size to e.modified -> { retry(e.path, stamp); postponed++ }
                withContext(Dispatchers.IO) { write(f, stars[e.path]) } is WriteResult.Ok -> { done(e.path); written++ }
                e.attempts + 1 >= MAX_ATTEMPTS -> { done(e.path); dropped++ }
                else -> retry(e.path, null)
            }
        }
        if (dropped > 0) AppLog.w("rating", "renunțat", mapOf("count" to dropped))
        return FlushResult(written, dropped, postponed)
    }

    companion object { const val MAX_ATTEMPTS = 3 }
}

object RatingTriggers {
    /**
     * The path loaded in the player each time it changes, only once the player is connected: before that the path
     * is unknown (null), and a song the service is already playing must not be written to.
     */
    fun loadedPaths(connected: Flow<Boolean>, path: Flow<String?>): Flow<String?> =
        combine(connected, path) { c, p -> c to p }.filter { it.first }.map { it.second }.distinctUntilChanged()
}
