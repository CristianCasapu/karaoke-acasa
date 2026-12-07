package ro.cristiancasapu.karaoke.library.cleanup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ro.cristiancasapu.karaoke.library.FileOps
import ro.cristiancasapu.karaoke.library.FileOpResult
import ro.cristiancasapu.karaoke.lyrics.Sidecar
import ro.cristiancasapu.karaoke.library.tags.TagFile
import ro.cristiancasapu.karaoke.library.tags.Tags
import ro.cristiancasapu.karaoke.library.tags.WriteResult
import ro.cristiancasapu.karaoke.meta.MetaStore
import ro.cristiancasapu.karaoke.meta.SongInfo
import java.io.File

@Serializable
data class SavedTags(val artist: String? = null, val title: String? = null, val album: String? = null, val year: Int? = null)

/** One file of a batch; written before each step ([state] says how far it got). */
@Serializable
data class JournalStep(
    val n: Int,
    val from: String,
    val to: String?,
    val state: String,
    val before: SavedTags? = null,
    val hadCover: Boolean = false,
    val info: SongInfo? = null,
    /** The file's report line, once it is done: a resumed batch reports the files done before the stop too. */
    val line: ReportLine? = null,
) {
    companion object {
        const val PLANNED = "planned"
        const val RENAMED = "renamed"
        const val TAGGED = "tagged"
        const val DONE = "done"
    }
}

@Serializable
private data class JournalFile(val id: String, val manual: Boolean, val started: Long, val finished: Boolean = false, val steps: List<JournalStep> = emptyList())

/** What "Anulează" managed: files put back, and files that could not be (their steps stay in the journal). */
/** [touched]: the files undo renamed or rewrote; Android must index them again or they leave the library. */
data class UndoResult(val restored: Int, val failed: Int, val touched: List<File> = emptyList())

data class JournalSummary(val id: String, val manual: Boolean, val started: Long, val files: Int, val finished: Boolean)

/**
 * Spec 5.6: `filesDir/cleanup/<id>.json`, the old cover of step n as `<id>/<n>.jpg`. The last 5 cleanups the
 * owner started and the last 20 automatic batches are kept, for "Anulează o curățenie".
 */
class CleanupJournal(private val dir: File) {
    private val json = Json { ignoreUnknownKeys = true }
    internal var now: () -> Long = System::currentTimeMillis

    private fun file(id: String) = File(dir, "$id.json")
    fun coverFile(id: String, n: Int) = File(File(dir, id), "$n.jpg")

    private fun load(id: String): JournalFile? =
        runCatching { json.decodeFromString(JournalFile.serializer(), file(id).readText()) }.getOrNull()

    private fun save(j: JournalFile) {
        dir.mkdirs()
        val tmp = File(dir, ".${j.id}.json.tmp")
        tmp.writeText(json.encodeToString(JournalFile.serializer(), j))
        if (!tmp.renameTo(file(j.id))) { file(j.id).writeText(tmp.readText()); tmp.delete() }
    }

    @Synchronized fun begin(id: String, manual: Boolean) {
        if (load(id) == null) save(JournalFile(id, manual, now()))
    }

    @Synchronized fun record(id: String, step: JournalStep) {
        val j = load(id) ?: return
        // Keyed by the file, not by its place in the plan: a resumed batch re-plans and the places can shift.
        save(j.copy(steps = j.steps.filter { it.from != step.from } + step))
    }

    @Synchronized fun steps(id: String): List<JournalStep> = load(id)?.steps.orEmpty()

    @Synchronized fun done(id: String) {
        val j = load(id) ?: return
        save(j.copy(finished = true))
        prune()
    }

    private fun all(): List<JournalFile> =
        dir.listFiles { f -> f.name.endsWith(".json") && !f.name.startsWith(".") }.orEmpty()
            .mapNotNull { runCatching { json.decodeFromString(JournalFile.serializer(), it.readText()) }.getOrNull() }
            .sortedByDescending { it.started }

    @Synchronized fun pending(): String? = all().firstOrNull { !it.finished }?.id

    @Synchronized fun list(): List<JournalSummary> =
        all().map { j -> JournalSummary(j.id, j.manual, j.started, j.steps.count { it.to != null && it.to != it.from }, j.finished) }

    private fun prune() {
        val done = all().filter { it.finished }
        (done.filter { it.manual }.drop(5) + done.filter { !it.manual }.drop(20)).forEach { delete(it.id) }
    }

    private fun delete(id: String) {
        file(id).delete()
        File(dir, id).deleteRecursively()
    }

    /**
     * Old tags back, then old names, last file first; the app's metadata as it was before. Steps that cannot be
     * undone (the old name is taken, the file is gone) stay in the journal, so they can be tried again.
     */
    suspend fun undo(id: String, store: MetaStore?, onMoved: (Map<File, File>) -> Unit): UndoResult = withContext(Dispatchers.IO) {
        val j = synchronized(this@CleanupJournal) { load(id) } ?: return@withContext UndoResult(0, 0)
        var restored = 0
        val failed = mutableListOf<JournalStep>()
        val touched = mutableListOf<File>()
        for (s in j.steps.sortedByDescending { it.n }) {
            val from = File(s.from)
            val to = s.to?.let(::File)
            if (s.state == JournalStep.PLANNED) {
                // The process died around the rename: put it back only if it happened.
                if (to != null && to != from && to.isFile && !from.exists()) {
                    val r = FileOps.rename(to, Sidecar.base(from))
                    if (r is FileOpResult.Ok) { onMoved(mapOf(to to r.file)); store?.remap(mapOf(to.path to r.file.path)); restored++; touched += r.file }
                    else failed += s
                }
                continue
            }
            var current = to ?: from
            var ok = current.isFile
            var changed = false
            if (ok && s.before != null) {
                val cover = coverFile(id, s.n).takeIf { s.hadCover && it.isFile }?.readBytes()
                val b = s.before
                if (TagFile.restore(current, Tags(b.artist, b.title, b.album, b.year, cover)) is WriteResult.Ok) changed = true else ok = false
            }
            if (ok && current != from) {
                val r = if (from.exists()) null else FileOps.rename(current, Sidecar.base(from))
                if (r is FileOpResult.Ok) {
                    onMoved(mapOf(current to r.file))
                    store?.remap(mapOf(current.path to r.file.path))
                    current = r.file
                    changed = true
                } else ok = false
            }
            if (!ok) { failed += s; continue }
            // What the cleanup wrote in the app's metadata goes too: the next look-up starts from the old state.
            if (s.info != null) store?.put(from.path, s.info) else store?.remove(from.path, s.to ?: s.from)
            if (changed) { restored++; touched += current }
        }
        synchronized(this@CleanupJournal) {
            if (failed.isEmpty()) delete(id) else save(j.copy(steps = failed))
        }
        UndoResult(restored, failed.size, touched)
    }
}
