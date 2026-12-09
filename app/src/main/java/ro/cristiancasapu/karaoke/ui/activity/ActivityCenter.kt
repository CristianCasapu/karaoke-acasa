package ro.cristiancasapu.karaoke.ui.activity

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import ro.cristiancasapu.karaoke.log.AppLog
import java.util.concurrent.atomic.AtomicLong

enum class TaskKind(val cat: String) {
    CLEANUP("cleanup"), LYRICS("lyrics"), VERSIONS("lyrics"), META("meta"), NEGATIVE("negative"), UPDATE("update"), MOVE("files"), RENAME("files")
}

/** A background operation on screen: "Caut versurile · Lumenar - Zefirul", optionally 37/412 and the current file. */
/** [percent]: [done] is a percent of the work (a negative), not a count of items. */
data class Task(val id: Long, val kind: TaskKind, val label: String, val done: Int?, val total: Int?, val detail: String?, val percent: Boolean = false)

/** What the toast's button does. */
sealed interface DoneAction {
    data class Report(val batchId: String) : DoneAction
}

/** The result of an operation: the toast's text (and, in the background, the notification's). */
data class Done(val kind: TaskKind, val message: String, val ok: Boolean, val action: DoneAction?)

/** What a tracked block returns: its value and the toast's text (null: nothing worth a toast). */
data class Outcome<T>(val value: T, val message: String?, val ok: Boolean = true, val action: DoneAction? = null)

class Progress internal constructor(private val update: (Int?, Int?, String?, Boolean) -> Unit) {
    fun set(done: Int?, total: Int?, detail: String? = null) = update(done, total, detail, false)
    /** How far the work is, 0..100 (a negative): shown as a percent. */
    fun percent(p: Int) = update(p.coerceIn(0, 100), 100, null, true)
}

/**
 * Every operation that runs in the background (spec 5.9): the spinner shows [running], each end is a toast from
 * [finished], and every start and end goes to the app's log with its duration and result.
 */
object ActivityCenter {
    private val ids = AtomicLong()
    private val _running = MutableStateFlow<List<Task>>(emptyList())
    val running: StateFlow<List<Task>> = _running
    private val _finished = MutableSharedFlow<Done>(extraBufferCapacity = 32)
    val finished: SharedFlow<Done> = _finished
    private val _recent = MutableStateFlow<List<Done>>(emptyList())
    /** The last results, newest first, for the activity panel. */
    val recent: StateFlow<List<Done>> = _recent

    suspend fun <T> track(kind: TaskKind, label: String, block: suspend (Progress) -> Outcome<T>): T {
        val id = ids.incrementAndGet()
        _running.update { it + Task(id, kind, label, null, null, null) }
        val t0 = System.currentTimeMillis()
        AppLog.i(kind.cat, "început", mapOf("label" to label))
        val progress = Progress { done, total, detail, percent ->
            _running.update { list -> list.map { if (it.id == id) it.copy(done = done, total = total, detail = detail, percent = percent) else it } }
        }
        try {
            val o = block(progress)
            AppLog.i(kind.cat, "gata", mapOf("label" to label, "ms" to System.currentTimeMillis() - t0, "ok" to o.ok, "result" to o.message))
            o.message?.let { finish(Done(kind, it, o.ok, o.action)) }
            return o.value
        } catch (e: CancellationException) {
            AppLog.i(kind.cat, "oprit", mapOf("label" to label, "ms" to System.currentTimeMillis() - t0))
            throw e
        } catch (e: Exception) {
            AppLog.e(kind.cat, "eroare", mapOf("label" to label, "ms" to System.currentTimeMillis() - t0, "error" to e.toString()))
            finish(Done(kind, failText, false, null)) // the details are in the log
            throw e
        } finally {
            _running.update { list -> list.filterNot { it.id == id } }
        }
    }

    /** The toast after a failure (set from the app's texts); what failed is in the log. */
    @Volatile var failText: String = ""

    /** A quick operation that did not need a spinner (moving, renaming): only its result. */
    fun finish(d: Done) {
        _recent.update { (listOf(d) + it).take(10) }
        _finished.tryEmit(d)
    }

    /** Work that runs elsewhere (the cleanup's WorkManager batch), mirrored here; null removes it. */
    fun external(key: Long, task: Task?) {
        _running.update { list -> list.filterNot { it.id == key } + listOfNotNull(task?.copy(id = key)) }
    }

    internal fun reset() {
        _running.value = emptyList()
        _recent.value = emptyList()
    }
}
