package ro.cristiancasapu.karaoke.lyrics

import kotlinx.coroutines.withTimeoutOrNull

/**
 * One deadline for every step of a lyrics search (owner 2026-12-07: "toate astea, în mai puțin de 1 minut").
 * A step after the deadline does not start; a step still running at the deadline is cut (null).
 */
class SearchBudget(private val totalMs: Long = TOTAL_MS, private val now: () -> Long = System::currentTimeMillis) {
    private val end = now() + totalMs

    fun left(): Long = (end - now()).coerceAtLeast(0)

    suspend fun <T> step(capMs: Long = Long.MAX_VALUE, block: suspend () -> T): T? {
        val ms = minOf(left(), capMs)
        if (ms <= 0) return null
        return withTimeoutOrNull(ms) { block() }
    }

    companion object {
        const val TOTAL_MS = 59_000L
        /** The song details (artist, title, cover) help the search, but may not eat the minute. */
        const val META_MS = 6_000L
    }
}
