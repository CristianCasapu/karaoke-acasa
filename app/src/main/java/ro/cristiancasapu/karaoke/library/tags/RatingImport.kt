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
}

/** Reads the ratings of files the app has not seen (spec „Favorite și stele”): new songs, or after a reinstall. */
object RatingImport {
    /** Reads that outlive their time limit finish here, away from the caller. */
    private val stray = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Ratings to adopt: only for paths without one in [known]; a file slower than [perFileMs] is skipped. */
    suspend fun run(
        paths: List<String>,
        known: Map<String, Int>,
        read: (File) -> Int? = TagFile::readRating,
        perFileMs: Long = 2_000,
    ): Map<String, Int> {
        val found = HashMap<String, Int>()
        for (p in paths) {
            coroutineContext.ensureActive()
            if (p in known) continue
            val one = stray.async { runInterruptible { runCatching { read(File(p)) }.getOrNull() } }
            val stars = try {
                withTimeoutOrNull(perFileMs) { one.await() }
            } finally {
                one.cancel()
            }
            if (stars != null) found[p] = stars
        }
        return found
    }
}
