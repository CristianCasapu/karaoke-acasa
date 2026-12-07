package ro.cristiancasapu.karaoke.library.tags

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.coroutineContext

/** The paths whose rating tag was already read; unlike CleanupSeen, the first run returns every path. */
class RatingSeen(private val file: File) {
    @Synchronized fun fresh(paths: List<String>): List<String> {
        val known = if (file.exists()) runCatching { file.readLines().toHashSet() }.getOrDefault(hashSetOf()) else hashSetOf()
        return paths.filter { it !in known }
    }

    @Synchronized fun add(paths: Collection<String>) {
        if (paths.isEmpty()) return
        file.parentFile?.mkdirs()
        file.appendText(paths.joinToString("") { "$it\n" })
    }

    /** A seen file keeps being seen under its new name: it is not read again (final review 2026-12-07). */
    @Synchronized fun moved(moves: Map<String, String>) {
        val known = fresh(moves.keys.toList()).toSet()
        add(moves.filterKeys { it !in known }.values)
    }

    companion object {
        fun of(filesDir: File) = RatingSeen(File(filesDir, "ratings-seen.txt"))
    }
}

/** Reads the ratings of files the app has not seen (spec „Favorite și stele”): new songs, or after a reinstall. */
object RatingImport {
    /** Reads that outlive their time limit finish here, away from the caller. */
    private val stray = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Reads still running past their limit; each holds an IO thread (plan reparații B2). */
    private val stuck = java.util.concurrent.atomic.AtomicInteger()
    const val MAX_STUCK = 3

    /** One pass: the ratings found, the paths really tried, and whether it stopped on stuck reads. */
    data class Pass(val found: Map<String, Int>, val tried: List<String>, val stopped: Boolean)

    /** Ratings to adopt: only for paths without one in [known]; a file slower than [perFileMs] is skipped. */
    suspend fun run(
        paths: List<String>,
        known: Map<String, Int>,
        read: (File) -> Int? = TagFile::readRating,
        perFileMs: Long = 2_000,
    ): Map<String, Int> = pass(paths, known, read, perFileMs).found

    /** [run], telling which paths were tried: only those count as seen (final review #3). */
    suspend fun pass(
        paths: List<String>,
        known: Map<String, Int>,
        read: (File) -> Int? = TagFile::readRating,
        perFileMs: Long = 2_000,
    ): Pass {
        val found = HashMap<String, Int>()
        val tried = ArrayList<String>()
        for (p in paths) {
            coroutineContext.ensureActive()
            // A few files that never finish reading are enough: the rest waits for the next pass.
            if (stuck.get() >= MAX_STUCK) return Pass(found, tried, true)
            tried += p
            if (p in known) continue
            val one = stray.async { runInterruptible { runCatching { read(File(p)) }.getOrNull() } }
            val stars = try {
                withTimeoutOrNull(perFileMs) { one.await() }
            } finally {
                if (one.isActive) {
                    stuck.incrementAndGet()
                    one.invokeOnCompletion { stuck.decrementAndGet() }
                }
                one.cancel()
            }
            if (stars != null) found[p] = stars
        }
        return Pass(found, tried, false)
    }
}
