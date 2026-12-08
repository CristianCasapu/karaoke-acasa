package ro.cristiancasapu.karaoke.library.cleanup

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import ro.cristiancasapu.karaoke.library.FileOpResult
import ro.cristiancasapu.karaoke.library.FileOps
import ro.cristiancasapu.karaoke.library.Identity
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
import ro.cristiancasapu.karaoke.meta.Titles
import ro.cristiancasapu.karaoke.meta.withoutBorrowed
import java.io.File

/** Why a line is as it is: codes in the saved report, shown with the app's texts. */
object Reasons {
    const val DEFERRED = "deferred"
    const val NO_ARTIST = "no_artist"
    const val UNREADABLE = "unreadable"
    const val MISSING = "missing"
    const val RENAME_FAILED = "rename_failed"
    const val TAGS_FAILED = "tags_failed"
    const val ERROR = "error"
}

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
    /** Where the file is now, to play it and to apply the owner's choice. */
    val path: String? = null,
    /** The readings to choose from, for an unsure name. */
    val choices: List<Choice> = emptyList(),
)

/** One reading of a file name: artist, title and where it came from (a [Source] name). */
@Serializable
data class Choice(val artist: String, val title: String, val source: String)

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
    /** The report so far, when the last run was stopped ("Oprește"). */
    var partial: Report? = null
        private set

    suspend fun run(
        batchId: String,
        items: List<PlanItem>,
        manual: Boolean,
        progress: (done: Int, total: Int, what: String) -> Unit,
    ): Report = withContext(Dispatchers.IO) {
        partial = null
        journal.begin(batchId, manual)
        val prior = journal.steps(batchId).associateBy { it.from }
        var next = (prior.values.maxOfOrNull { it.n } ?: -1) + 1
        val taken = HashMap<File, MutableSet<String>>()
        // Files finished before a stop or a kill keep their line in the report.
        val lines = prior.values.filter { it.state == JournalStep.DONE }.sortedBy { it.n }.mapTo(mutableListOf()) { s ->
            s.line ?: ReportLine(File(s.from).name, s.to?.let { File(it).name },
                if (s.to != null && s.to != s.from) LineStatus.RENAMED else LineStatus.UNCHANGED)
        }
        try {
            items.forEachIndexed { i, it ->
                progress(i, items.size, it.from.name)
                ensureActive() // "Oprește": stops between files; the journal says what was done
                val prev = prior[it.from.path]
                if (prev?.state == JournalStep.DONE) return@forEachIndexed
                val id = it.identity
                if (id == null || it.skipReason != null) {
                    val deferred = it.skipReason == Reasons.DEFERRED
                    lines += ReportLine(it.from.name, null, if (deferred) LineStatus.DEFERRED else LineStatus.UNCHANGED, it.skipReason)
                    return@forEachIndexed
                }
                val n = prev?.n ?: next++
                lines += try {
                    one(batchId, n, it, id, prev, taken)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    // One file must not stop the batch (a library class missing on this phone, no memory, a full disk).
                    val line = ReportLine(it.from.name, null, LineStatus.UNCHANGED, Reasons.ERROR, id.source.name, error = e.toString())
                    runCatching {
                        val last = journal.steps(batchId).firstOrNull { s -> s.from == it.from.path }
                        val to = last?.to?.takeIf { p -> File(p).isFile } ?: it.from.path
                        journal.record(batchId, (last ?: JournalStep(n, it.from.path, to, JournalStep.DONE))
                            .copy(to = to, state = JournalStep.DONE, line = line.copy(to = if (to != it.from.path) File(to).name else null)))
                    }
                    line
                }
            }
        } catch (e: CancellationException) {
            partial = report(lines)
            throw e
        }
        journal.done(batchId)
        progress(items.size, items.size, "")
        report(lines)
    }

    private fun report(lines: List<ReportLine>) = Report(
        renamed = lines.count { it.status != LineStatus.UNCHANGED && it.status != LineStatus.DEFERRED && it.to != null && it.to != it.from },
        unsure = lines.count { it.status == LineStatus.UNSURE },
        unchanged = lines.count { it.status == LineStatus.UNCHANGED },
        tagFailures = lines.count { it.reason == Reasons.TAGS_FAILED },
        lines = lines.toList(),
        deferred = lines.count { it.status == LineStatus.DEFERRED },
    )

    private suspend fun one(batchId: String, n: Int, it: PlanItem, id: Identity, prev: JournalStep?, taken: HashMap<File, MutableSet<String>>): ReportLine {
        val dir = it.from.parentFile!!
        val ext = it.from.extension
        // Resumed after a kill: the file may already carry its new name.
        val resumed = prev?.to?.let(::File)?.takeIf { f -> f.path != it.from.path && !it.from.exists() && f.isFile }
        if (!it.from.isFile && resumed == null) {
            return ReportLine(it.from.name, null, LineStatus.UNCHANGED, Reasons.MISSING, id.source.name, error = Reasons.MISSING)
        }
        val infoBefore = if (prev != null) prev.info else store.get(it.from.path)
        var file = it.from
        if (resumed != null) {
            file = resumed
            taken.getOrPut(dir) { HashSet() } += file.name
            onMoved(mapOf(it.from to file))
            store.remap(mapOf(it.from.path to file.path))
        } else {
            val current = it.from.nameWithoutExtension
            val wanted = TargetName.base(id.artist, id.title, it.kind)
            val base = if (TargetName.sameAs(current, wanted)) current else TargetName.free(dir, wanted, ext, taken[dir].orEmpty())
            taken.getOrPut(dir) { HashSet() } += "$base.$ext"
            // The intended name goes in first: a kill right after the rename can still be undone.
            journal.record(batchId, JournalStep(n, it.from.path, File(dir, "$base.$ext").path, JournalStep.PLANNED, info = infoBefore))
            if (base != current) {
                when (val r = FileOps.rename(it.from, base)) {
                    is FileOpResult.Ok -> file = r.file
                    else -> {
                        val line = ReportLine(it.from.name, null, LineStatus.UNCHANGED, Reasons.RENAME_FAILED, id.source.name, error = r.toString())
                        journal.record(batchId, JournalStep(n, it.from.path, it.from.path, JournalStep.DONE, info = infoBefore, line = line))
                        return line
                    }
                }
                onMoved(mapOf(it.from to file))
                store.remap(mapOf(it.from.path to file.path))
            }
        }
        journal.record(batchId, JournalStep(n, it.from.path, file.path, JournalStep.RENAMED, prev?.before, prev?.hadCover ?: false, infoBefore))

        val m = it.meta
        val cover = coverFor(file, m?.cover_url)
        // Spec 5.5: artist and title are overwritten only when a provider confirmed them or the owner chose them.
        val confirmed = m != null || (id.source == Source.APP && infoBefore?.trusted == true)
        val overwrite = if (confirmed && !it.unsure) setOf(Field.ARTIST, Field.TITLE) else emptySet()
        var saved: SavedTags? = prev?.before
        var hadCover = prev?.hadCover ?: false
        if (saved == null) {
            TagFile.read(file)?.let { before ->
                saved = SavedTags(before.artist, before.title, before.album, before.year)
                before.cover?.let { c -> journal.coverFile(batchId, n).apply { parentFile?.mkdirs(); writeBytes(c) }; hadCover = true }
                journal.record(batchId, JournalStep(n, it.from.path, file.path, JournalStep.RENAMED, saved, hadCover, infoBefore))
            }
        }
        val wrote = TagFile.write(file, Tags(id.artist, id.title, m?.album, m?.year, cover), overwrite)
        if (wrote !is WriteResult.Ok) saved = null
        journal.record(batchId, JournalStep(n, it.from.path, file.path, JournalStep.TAGGED, saved, hadCover && saved != null, infoBefore))

        val origin = when {
            id.source == Source.APP -> infoBefore?.effectiveOrigin ?: Origin.PROVIDER
            m != null -> Origin.PROVIDER
            else -> Origin.AI
        }
        // What an answer about another title had brought is not carried over as the song's own (owner, 2026-12-08).
        val own = infoBefore?.withoutBorrowed()
        // The same song under the same title keeps what the app knows about who wrote it; another title starts clean.
        val kept = own?.takeIf { it.title == null || Titles.same(it.title, id.title) } ?: SongInfo()
        store.put(file.path, kept.copy(title = id.title, artist = id.artist, album = m?.album ?: own?.album, year = m?.year ?: own?.year, checked = true, origin = origin, titleChecked = true))
        scan(listOf(it.from.path, file.path).distinct())
        val failed = wrote as? WriteResult.Failed
        val line = ReportLine(it.from.name, file.name, if (it.unsure) LineStatus.UNSURE else LineStatus.RENAMED,
            failed?.let { Reasons.TAGS_FAILED }, id.source.name, error = failed?.let { f -> "tags: ${f.why}" }, path = file.path,
            choices = if (it.unsure) it.choices.map { c -> Choice(c.artist, c.title, c.source.name) } else emptyList())
        journal.record(batchId, JournalStep(n, it.from.path, file.path, JournalStep.DONE, saved, hadCover && saved != null, infoBefore, line))
        return line
    }

    /** The cover already next to the song (".Song.jpg"), or the provider's, downloaded there. */
    private suspend fun coverFor(file: File, url: String?): ByteArray? {
        val c = Covers.of(file)
        if (!c.isFile && url != null) runCatching { covers.download(url, c) }
        return c.takeIf { it.isFile }?.let { runCatching { it.readBytes() }.getOrNull() }
    }
}
