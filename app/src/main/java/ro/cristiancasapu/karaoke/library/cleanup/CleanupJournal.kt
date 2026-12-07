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
        save(j.copy(steps = j.steps.filter { it.n != step.n } + step))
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

    /** Old tags back, then old names, last file first. Returns how many files were restored. */
    suspend fun undo(id: String, store: MetaStore?, onMoved: (Map<File, File>) -> Unit): Int = withContext(Dispatchers.IO) {
        val j = synchronized(this@CleanupJournal) { load(id) } ?: return@withContext 0
        var restored = 0
        for (s in j.steps.sortedByDescending { it.n }) {
            if (s.state == JournalStep.PLANNED) continue
            val from = File(s.from)
            var current = File(s.to ?: s.from)
            var changed = false
            if (s.before != null && current.isFile) {
                val cover = coverFile(id, s.n).takeIf { s.hadCover && it.isFile }?.readBytes()
                val b = s.before
                TagFile.restore(current, Tags(b.artist, b.title, b.album, b.year, cover))
                changed = true
            }
            if (current != from && current.isFile && !from.exists()) {
                val r = FileOps.rename(current, Sidecar.base(from))
                if (r is FileOpResult.Ok) {
                    onMoved(mapOf(current to r.file))
                    store?.remap(mapOf(current.path to r.file.path))
                    current = r.file
                    changed = true
                }
            }
            if (s.info != null && current == from) store?.put(from.path, s.info)
            if (changed) restored++
        }
        synchronized(this@CleanupJournal) { delete(id) }
        restored
    }
}
