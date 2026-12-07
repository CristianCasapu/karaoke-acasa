package ro.cristiancasapu.karaoke.library.cleanup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import ro.cristiancasapu.karaoke.library.FileOpResult
import ro.cristiancasapu.karaoke.library.FileOps
import ro.cristiancasapu.karaoke.library.Source
import ro.cristiancasapu.karaoke.library.tags.Field
import ro.cristiancasapu.karaoke.library.tags.TagFile
import ro.cristiancasapu.karaoke.library.tags.Tags
import ro.cristiancasapu.karaoke.library.tags.WriteResult
import ro.cristiancasapu.karaoke.meta.CoverDownloader
import ro.cristiancasapu.karaoke.meta.Covers
import ro.cristiancasapu.karaoke.meta.MetaStore
import ro.cristiancasapu.karaoke.meta.Origin
import ro.cristiancasapu.karaoke.meta.SongInfo
import java.io.File

@Serializable
enum class LineStatus { RENAMED, UNSURE, UNCHANGED, DEFERRED }

@Serializable
data class ReportLine(
    val from: String,
    val to: String?,
    val status: LineStatus,
    val reason: String? = null,
    /** Where the identity came from: a [ro.cristiancasapu.karaoke.library.Source] name. */
    val source: String? = null,
    /** Rename failed, file missing or tags not written. */
    val error: String? = null,
)

@Serializable
data class Report(
    val renamed: Int,
    val unsure: Int,
    val unchanged: Int,
    val tagFailures: Int,
    val lines: List<ReportLine>,
    val deferred: Int = 0,
)

/**
 * Spec 5.5, per file: rename (with lyrics and cover) → the app's marks and metadata follow → tags written on a
 * verified copy (confirmed: artist and title overwritten; unsure: only empty fields) → the app's metadata → the
 * MediaStore. Each step is in the journal before it runs, so a batch resumes and can be undone.
 */
class CleanupRunner(
    private val journal: CleanupJournal,
    private val store: MetaStore,
    private val covers: CoverDownloader,
    private val onMoved: (Map<File, File>) -> Unit,
    private val scan: (List<String>) -> Unit = {},
) {
    suspend fun run(
        batchId: String,
        items: List<PlanItem>,
        manual: Boolean,
        progress: (done: Int, total: Int, what: String) -> Unit,
    ): Report = withContext(Dispatchers.IO) {
        journal.begin(batchId, manual)
        val finished = journal.steps(batchId).filter { it.state == JournalStep.DONE }.map { it.from }.toSet()
        val taken = HashMap<File, MutableSet<String>>()
        val lines = mutableListOf<ReportLine>()
        var renamed = 0
        var unsure = 0
        var tagFailures = 0
        items.forEachIndexed { n, it ->
            progress(n, items.size, it.from.name)
            ensureActive() // "Oprește": stops between files; the journal says what was done
            if (it.from.path in finished) return@forEachIndexed
            val id = it.identity
            if (id == null || it.skipReason != null) {
                val deferred = it.skipReason == CleanupPlanner.DEFERRED
                lines += ReportLine(it.from.name, null, if (deferred) LineStatus.DEFERRED else LineStatus.UNCHANGED, it.skipReason)
                return@forEachIndexed
            }
            if (!it.from.isFile) {
                lines += ReportLine(it.from.name, null, LineStatus.UNCHANGED, "fișierul nu mai există", id.source.name, error = "fișierul nu mai există")
                return@forEachIndexed
            }
            val dir = it.from.parentFile!!
            val ext = it.from.extension
            val current = it.from.nameWithoutExtension
            val wanted = TargetName.base(id.artist, id.title, it.kind)
            val base = if (current == wanted) current else TargetName.free(dir, wanted, ext, taken[dir].orEmpty())
            taken.getOrPut(dir) { HashSet() } += "$base.$ext"
            val infoBefore = store.get(it.from.path)
            journal.record(batchId, JournalStep(n, it.from.path, null, JournalStep.PLANNED, info = infoBefore))

            var file = it.from
            if (base != current) {
                when (val r = FileOps.rename(it.from, base)) {
                    is FileOpResult.Ok -> file = r.file
                    else -> {
                        lines += ReportLine(it.from.name, null, LineStatus.UNCHANGED, "nu pot redenumi", id.source.name, error = "nu pot redenumi: $r")
                        journal.record(batchId, JournalStep(n, it.from.path, it.from.path, JournalStep.DONE, info = infoBefore))
                        return@forEachIndexed
                    }
                }
                onMoved(mapOf(it.from to file))
                store.remap(mapOf(it.from.path to file.path))
            }
            journal.record(batchId, JournalStep(n, it.from.path, file.path, JournalStep.RENAMED, info = infoBefore))

            val m = it.meta
            val cover = coverFor(file, m?.cover_url)
            val overwrite = if (it.unsure) emptySet() else setOf(Field.ARTIST, Field.TITLE)
            val before = TagFile.read(file)
            var saved: SavedTags? = null
            var hadCover = false
            if (before != null) {
                saved = SavedTags(before.artist, before.title, before.album, before.year)
                before.cover?.let { c -> journal.coverFile(batchId, n).apply { parentFile?.mkdirs(); writeBytes(c) }; hadCover = true }
                journal.record(batchId, JournalStep(n, it.from.path, file.path, JournalStep.RENAMED, saved, hadCover, infoBefore))
            }
            val wrote = TagFile.write(file, Tags(id.artist, id.title, m?.album, m?.year, cover), overwrite)
            if (wrote !is WriteResult.Ok) {
                tagFailures++
                saved = null
            }
            journal.record(batchId, JournalStep(n, it.from.path, file.path, JournalStep.TAGGED, saved, hadCover && saved != null, infoBefore))

            val origin = when {
                id.source == Source.APP -> infoBefore?.effectiveOrigin ?: Origin.PROVIDER
                m != null -> Origin.PROVIDER
                else -> Origin.AI
            }
            store.put(file.path, SongInfo(id.title, id.artist, m?.album ?: infoBefore?.album, m?.year ?: infoBefore?.year, true, origin))
            scan(listOf(it.from.path, file.path).distinct())
            journal.record(batchId, JournalStep(n, it.from.path, file.path, JournalStep.DONE, saved, hadCover && saved != null, infoBefore))

            if (file != it.from) renamed++
            if (it.unsure) unsure++
            lines += ReportLine(it.from.name, file.name, if (it.unsure) LineStatus.UNSURE else LineStatus.RENAMED, null, id.source.name,
                error = (wrote as? WriteResult.Failed)?.let { "tag-uri nescrise: ${it.why}" })
        }
        journal.done(batchId)
        progress(items.size, items.size, "")
        Report(
            renamed = renamed,
            unsure = unsure,
            unchanged = lines.count { l -> l.status == LineStatus.UNCHANGED },
            tagFailures = tagFailures,
            lines = lines,
            deferred = lines.count { l -> l.status == LineStatus.DEFERRED },
        )
    }

    /** The cover already next to the song (".Song.jpg"), or the provider's, downloaded there. */
    private suspend fun coverFor(file: File, url: String?): ByteArray? {
        val c = Covers.of(file)
        if (!c.isFile && url != null) runCatching { covers.download(url, c) }
        return c.takeIf { it.isFile }?.let { runCatching { it.readBytes() }.getOrNull() }
    }
}
