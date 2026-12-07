package ro.cristiancasapu.karaoke.settings

import kotlinx.coroutines.CancellationException

/** A save that may fail (disk full, storage gone): the failure goes to [onError] instead of crashing the app (plan reparații B7). */
object SafeSave {
    suspend fun <T> run(onError: (Exception) -> Unit, block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onError(e)
        null
    }
}
