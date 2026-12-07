package ro.cristiancasapu.karaoke.settings

import ro.cristiancasapu.karaoke.library.PendingWrites
import ro.cristiancasapu.karaoke.library.RatingMarks
import ro.cristiancasapu.karaoke.library.Stars

/** How [Settings] changes the stored ratings and the write queue; pure, so it is tested without a DataStore. */
object RatingEdits {
    data class State(val ratings: Set<String>, val pending: Set<String>)

    /** [stars] null removes the rating; either way the file is queued, so the tag follows. */
    fun set(s: State, paths: List<String>, stars: Int?, stamp: (String) -> Pair<Long, Long>): State {
        val r = RatingMarks.decode(s.ratings).toMutableMap()
        val q = PendingWrites.decode(s.pending).associateBy { it.path }.toMutableMap()
        for (p in paths) {
            if (stars != null && Stars.valid(stars)) r[p] = stars else r.remove(p)
            val (size, modified) = stamp(p)
            q[p] = PendingWrites.Entry(p, size, modified, 0)
        }
        return State(RatingMarks.encode(r), PendingWrites.encode(q.values))
    }

    fun remap(s: State, moves: Map<String, String>): State = State(
        RatingMarks.remap(s.ratings, moves),
        PendingWrites.encode(PendingWrites.decode(s.pending).map { e -> moves[e.path]?.let { e.copy(path = it) } ?: e }),
    )

    fun done(s: State, path: String): State = s.copy(pending = PendingWrites.encode(PendingWrites.decode(s.pending).filter { it.path != path }))

    /**
     * The file at [path] now holds [stars], with a new [stamp]. The entry goes only if the app still says the same;
     * a rating changed in the meantime keeps it, with the file's new stamp, so the next pass writes it.
     */
    fun written(s: State, path: String, stars: Int?, stamp: Pair<Long, Long>?): State {
        if (RatingMarks.decode(s.ratings)[path] == stars || stamp == null) return done(s, path)
        return s.copy(pending = PendingWrites.encode(PendingWrites.decode(s.pending).map { e ->
            if (e.path == path) e.copy(size = stamp.first, modified = stamp.second) else e
        }))
    }

    /** [stamp] null: one more failed attempt; a stamp: the file changed, so only the stamp is renewed. */
    fun retry(s: State, path: String, stamp: Pair<Long, Long>?): State = s.copy(
        pending = PendingWrites.encode(PendingWrites.decode(s.pending).map { e ->
            when {
                e.path != path -> e
                stamp == null -> e.copy(attempts = e.attempts + 1)
                else -> e.copy(size = stamp.first, modified = stamp.second)
            }
        }),
    )

    /**
     * Ratings (and queued writes) of songs deleted from disk go; a song whose folder is missing too (a card not
     * mounted) keeps its rating (plan reparații B1).
     */
    fun prune(s: State, fileExists: (String) -> Boolean, dirExists: (String) -> Boolean): State {
        fun gone(p: String) = !fileExists(p) && (java.io.File(p).parent?.let(dirExists) ?: false)
        return State(
            RatingMarks.encode(RatingMarks.decode(s.ratings).filterKeys { !gone(it) }),
            PendingWrites.encode(PendingWrites.decode(s.pending).filter { !gone(it.path) }),
        )
    }

    /** Ratings read from the files: only for songs without one in the app; nothing to write back. */
    fun adopt(s: State, found: Map<String, Int>): State {
        val r = RatingMarks.decode(s.ratings)
        // A song queued since the import read it carries the user's own choice, removal included.
        val queued = PendingWrites.decode(s.pending).map { it.path }.toSet()
        return s.copy(ratings = RatingMarks.encode(found.filterKeys { it !in queued }.filterValues { Stars.valid(it) } + r))
    }
}
