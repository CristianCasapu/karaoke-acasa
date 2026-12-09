package ro.cristiancasapu.karaoke.library.cleanup

import android.content.Context
import android.media.MediaScannerConnection
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.library.Kind
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.library.tags.TagFile
import ro.cristiancasapu.karaoke.lyrics.LyricsApi
import ro.cristiancasapu.karaoke.meta.MetaApi
import ro.cristiancasapu.karaoke.meta.MetaStore
import ro.cristiancasapu.karaoke.meta.SongInfo
import ro.cristiancasapu.karaoke.settings.Settings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

/** What a cleanup needs; built from the settings, replaced in tests. */
class CleanupDeps(
    val planner: CleanupPlanner,
    val runner: CleanupRunner,
    val journal: CleanupJournal,
    val dir: File,
    val infos: suspend () -> Map<String, SongInfo>,
    val marks: suspend () -> Map<String, Kind>,
)

/** A song as the scan saw it, kept in the queue file of a batch. */
@Serializable
data class QueuedTrack(val path: String, val title: String?, val artist: String?, val durationMs: Long, val dateAddedSec: Long, val tagged: Boolean) {
    fun track() = Track(File(path), title, artist, durationMs, dateAddedSec, tagged)
}

data class CleanupState(val running: Boolean, val done: Int = 0, val total: Int = 0, val what: String = "", val phase: String = "", val lastId: String? = null)

/**
 * The library cleanup as WorkManager work (spec 5.9): one batch at a time ("curatenie", KEEP), in the foreground
 * with a progress notification, also with the app closed; an interrupted batch resumes from its journal.
 */
object Cleanup {
    const val WORK = "curatenie"
    private val json = Json { ignoreUnknownKeys = true }

    internal var constraints: Constraints = Constraints.NONE

    /** Whether the app is on screen: the result is a toast then, else a notification. */
    @Volatile var visible = false

    /** Files the cleanup renamed (old -> new), for the screens that show them. */
    private val _moved = MutableSharedFlow<Map<File, File>>(extraBufferCapacity = 64)
    val moved: SharedFlow<Map<File, File>> = _moved

    val defaultDeps: suspend (Context) -> CleanupDeps? = { ctx -> build(ctx) }
    var deps: suspend (Context) -> CleanupDeps? = defaultDeps

    fun dir(ctx: Context) = File(ctx.filesDir, "cleanup")
    fun queueFile(ctx: Context, id: String) = File(dir(ctx), "queue-$id.json")
    private fun reportFile(ctx: Context, id: String) = File(dir(ctx), "report-$id.json")
    private fun firstDoneFile(ctx: Context) = File(dir(ctx), "first-done")
    fun seen(ctx: Context) = CleanupSeen(File(dir(ctx), "seen.txt"))

    fun firstDone(ctx: Context) = firstDoneFile(ctx).exists()
    internal fun markFirstDone(ctx: Context) { dir(ctx).mkdirs(); firstDoneFile(ctx).writeText("1") }

    /** "Organizează biblioteca": how many of [tracks] (already limited to the chosen folders) are not in the owner's format. */
    fun toOrganize(ctx: Context, tracks: List<ro.cristiancasapu.karaoke.library.Track>, marks: Map<String, ro.cristiancasapu.karaoke.library.Kind>): Int {
        // Counted every time: "first done" only gates the automatic batches, never the owner's own "Pornește".
        return tracks.count { !TargetName.isTarget(it.file.nameWithoutExtension, ro.cristiancasapu.karaoke.library.Kinds.of(it, marks)) }
    }

    /** New files go in an automatic batch only after the owner ran the first cleanup himself (spec 5.7). */
    fun autoBatch(newPaths: List<String>, enabled: Boolean, firstDone: Boolean) = enabled && firstDone && newPaths.isNotEmpty()

    fun queue(ctx: Context, manual: Boolean, tracks: List<Track>): String {
        val id = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date()) + "-" + (if (manual) "m" else "a") +
            UUID.randomUUID().toString().take(4)
        dir(ctx).mkdirs()
        val q = tracks.map { QueuedTrack(it.file.path, it.title, it.artist, it.durationMs, it.dateAddedSec, it.tagged) }
        queueFile(ctx, id).writeText(json.encodeToString(ListSerializer(QueuedTrack.serializer()), q))
        return id
    }

    fun readQueue(ctx: Context, id: String): List<Track>? = runCatching {
        json.decodeFromString(ListSerializer(QueuedTrack.serializer()), queueFile(ctx, id).readText()).map { it.track() }
    }.getOrNull()

    fun input(id: String, manual: Boolean): Data = workDataOf("id" to id, "manual" to manual)

    private fun running(ctx: Context) =
        runCatching { WorkManager.getInstance(ctx).getWorkInfosForUniqueWork(WORK).get().any { !it.state.isFinished } }.getOrDefault(false)

    /** False when a batch is already running (blocking: call off the main thread). */
    fun start(ctx: Context, manual: Boolean, tracks: List<Track>): Boolean {
        if (running(ctx)) return false
        enqueue(ctx, queue(ctx, manual, tracks), manual)
        return true
    }

    private fun enqueue(ctx: Context, id: String, manual: Boolean) {
        stopFile(ctx).delete() // a stop asked for an earlier batch does not stop this one
        val req = OneTimeWorkRequestBuilder<CleanupWorker>()
            .setInputData(input(id, manual))
            .setConstraints(constraints)
            .setBackoffCriteria(androidx.work.BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
            .addTag(WORK)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(WORK, ExistingWorkPolicy.KEEP, req)
    }

    /** At start: a batch the system stopped (journal not finished) goes on from where it was. */
    /**
     * The new files for an automatic batch: only those inside the chosen [roots] are marked seen, so a folder added
     * later still has its files organized (spec 5.7).
     */
    fun autoNew(ctx: Context, roots: List<File>, tracks: List<Track>, enabled: Boolean, firstDone: Boolean): List<Track> {
        val mine = ro.cristiancasapu.karaoke.library.Roots.within(roots, tracks)
        val fresh = seen(ctx).update(mine.map { it.file.path })
        if (!autoBatch(fresh, enabled, firstDone)) return emptyList()
        val set = fresh.toHashSet()
        return mine.filter { it.file.path in set }
    }

    /** A batch left pending resumes, with only the files inside the chosen [roots] (a queue may predate the scoping). */
    fun resume(ctx: Context, roots: List<File>) {
        val id = CleanupJournal(dir(ctx)).pending() ?: return
        if (!queueFile(ctx, id).exists() || running(ctx)) return
        val queued = readQueue(ctx, id) ?: return
        val mine = ro.cristiancasapu.karaoke.library.Roots.within(roots, queued)
        if (mine.isEmpty()) { closeStopped(ctx, id, null); return }
        if (mine.size < queued.size) {
            val q = mine.map { QueuedTrack(it.file.path, it.title, it.artist, it.durationMs, it.dateAddedSec, it.tagged) }
            queueFile(ctx, id).writeText(json.encodeToString(ListSerializer(QueuedTrack.serializer()), q))
        }
        enqueue(ctx, id, manual = id.contains("-m"))
    }

    /** "Oprește": the batch ends here; what was done is kept, reported and can be undone. */
    fun closeStopped(ctx: Context, id: String, partial: Report?) {
        val journal = CleanupJournal(dir(ctx))
        if (journal.steps(id).isNotEmpty() || journal.pending() == id) journal.done(id)
        partial?.let { saveReport(ctx, id, it) }
        queueFile(ctx, id).delete()
        stopFile(ctx).delete()
    }

    private fun stopFile(ctx: Context) = File(dir(ctx), "stop-requested")

    /** The owner pressed "Oprește" (here or in the notification): set before the work is cancelled. */
    fun stopRequested(ctx: Context) = stopFile(ctx).exists()

    fun cancel(ctx: Context) {
        dir(ctx).mkdirs()
        stopFile(ctx).writeText("1")
        WorkManager.getInstance(ctx).cancelUniqueWork(WORK)
    }

    internal fun saveReport(ctx: Context, id: String, r: Report) =
        reportFile(ctx, id).writeText(json.encodeToString(Report.serializer(), r))

    fun report(ctx: Context, id: String): Report? =
        runCatching { json.decodeFromString(Report.serializer(), reportFile(ctx, id).readText()) }.getOrNull()

    fun state(ctx: Context): Flow<CleanupState> = WorkManager.getInstance(ctx).getWorkInfosForUniqueWorkFlow(WORK).map { infos ->
        val w = infos.lastOrNull() ?: return@map CleanupState(false)
        if (w.state == WorkInfo.State.RUNNING || w.state == WorkInfo.State.ENQUEUED) {
            CleanupState(true, w.progress.getInt("done", 0), w.progress.getInt("total", 0), w.progress.getString("what").orEmpty(),
                w.progress.getString("phase").orEmpty())
        } else {
            CleanupState(false, lastId = w.outputData.getString("id"))
        }
    }

    internal fun emitMoved(m: Map<File, File>) { _moved.tryEmit(m) }

    private suspend fun build(ctx: Context): CleanupDeps? {
        val settings = Settings(ctx)
        val p = settings.current()
        val token = settings.token()
        if (p.apiUrl.isBlank() || token.isNullOrBlank()) return null
        val http = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(90, TimeUnit.SECONDS).build()
        val meta = MetaApi(p.apiUrl, token, http)
        val lyrics = LyricsApi(p.apiUrl, token, http)
        val store = MetaStore.shared(File(ctx.filesDir, "meta.json"))
        val journal = CleanupJournal(dir(ctx))
        val runner = CleanupRunner(
            journal, store, meta,
            onMoved = { m ->
                val paths = m.entries.associate { it.key.path to it.value.path }
                runBlocking { settings.remapKinds(paths); settings.remapEdited(paths); settings.remapChoose(paths); settings.remapRatings(paths); settings.remapCredits(paths); settings.remapTranspose(paths) }
                // #42: a renamed negative keeps its hidden original.
                ro.cristiancasapu.karaoke.negative.Originals.follow(m)
                emitMoved(m)
            },
            scan = { paths -> MediaScannerConnection.scanFile(ctx, paths.toTypedArray(), null, null) },
        )
        val planner = CleanupPlanner(meta, { names -> lyrics.parseBatch(names) }, TagFile::read) { n -> ctx.getString(R.string.cleanup_ai_reading, ctx.resources.getQuantityString(R.plurals.names_n, n, n)) }
        return CleanupDeps(planner, runner, journal, dir(ctx), { store.all() }, { settings.current().kindMarks })
    }
}

/** The paths the app has seen: on the first scan all are "seen", after that only new ones come out. */
class CleanupSeen(private val file: File) {
    @Synchronized fun update(paths: List<String>): List<String> {
        val first = !file.exists()
        val known = if (first) emptySet() else file.readLines().toHashSet()
        val fresh = paths.filter { it !in known }
        if (first || fresh.isNotEmpty()) add(fresh)
        return if (first) emptyList() else fresh
    }

    @Synchronized fun add(paths: Collection<String>) {
        file.parentFile?.mkdirs()
        file.appendText(paths.joinToString("") { "$it\n" })
    }
}
