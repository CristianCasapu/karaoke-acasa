package ro.cristiancasapu.karaoke.settings

import ro.cristiancasapu.karaoke.library.PendingWrites

/**
 * The songs whose credits wait to be written into the file (#54, D-0008), kept like the queue of the stars: the
 * path, the file's stamp when it was queued and the failed attempts.
 */
object CreditsQueue {
    private fun edit(q: Set<String>, change: (List<PendingWrites.Entry>) -> List<PendingWrites.Entry>): Set<String> =
        PendingWrites.encode(change(PendingWrites.decode(q)))

    /** Queued again, a song starts over: its credits changed, so earlier failures no longer count. */
    fun add(q: Set<String>, path: String, stamp: Pair<Long, Long>): Set<String> =
        edit(q) { it.filter { e -> e.path != path } + PendingWrites.Entry(path, stamp.first, stamp.second, 0) }

    fun done(q: Set<String>, path: String): Set<String> = edit(q) { it.filter { e -> e.path != path } }

    /** [stamp] null: one more failed attempt; a stamp: the file changed, so only the stamp is renewed. */
    fun retry(q: Set<String>, path: String, stamp: Pair<Long, Long>?): Set<String> = edit(q) {
        it.map { e ->
            when {
                e.path != path -> e
                stamp == null -> e.copy(attempts = e.attempts + 1)
                else -> e.copy(size = stamp.first, modified = stamp.second)
            }
        }
    }

    fun remap(q: Set<String>, moves: Map<String, String>): Set<String> = edit(q) { it.map { e -> moves[e.path]?.let { p -> e.copy(path = p) } ?: e } }
}
