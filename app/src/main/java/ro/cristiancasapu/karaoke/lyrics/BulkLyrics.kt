package ro.cristiancasapu.karaoke.lyrics

import kotlinx.coroutines.CancellationException
import java.io.File

/** [choose]: songs with several versions, none of them sure: they wait for the owner's choice (#54, D-0009). */
data class BulkResult(val total: Int, val found: Int, val skipped: Int, val stopped: Boolean, val choose: Int = 0)

/**
 * "Caută informații și versuri" on the selected songs (owner, 2026-12-07, #45): one after the other, the details
 * first, then the lyrics; songs that already have lyrics are skipped. A failure on one song does not stop the rest;
 * no server ([NoServer]) does.
 */
object BulkLyrics {
    class NoServer : Exception()

    enum class Found { SAVED, CHOOSE, NONE }

    suspend fun run(
        files: List<File>,
        hasLyrics: suspend (File) -> Boolean,
        meta: suspend (File) -> Unit,
        find: suspend (File) -> Found,
        progress: (Int, Int) -> Unit = { _, _ -> },
        failed: (Exception) -> Unit = {},
    ): BulkResult {
        var found = 0
        var skipped = 0
        var choose = 0
        for ((i, f) in files.withIndex()) {
            try {
                if (hasLyrics(f)) skipped++
                else {
                    meta(f)
                    when (find(f)) {
                        Found.SAVED -> found++
                        Found.CHOOSE -> choose++
                        Found.NONE -> Unit
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: NoServer) {
                return BulkResult(files.size, found, skipped, true, choose)
            } catch (e: Exception) {
                failed(e)
            }
            progress(i + 1, files.size)
        }
        return BulkResult(files.size, found, skipped, false, choose)
    }
}
