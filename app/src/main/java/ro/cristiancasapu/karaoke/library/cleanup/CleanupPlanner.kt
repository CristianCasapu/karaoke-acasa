package ro.cristiancasapu.karaoke.library.cleanup

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import ro.cristiancasapu.karaoke.library.Identity
import ro.cristiancasapu.karaoke.library.Kind
import ro.cristiancasapu.karaoke.library.Kinds
import ro.cristiancasapu.karaoke.library.SongIdentity
import ro.cristiancasapu.karaoke.library.Source
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.library.tags.Tags
import ro.cristiancasapu.karaoke.lyrics.ApiBatchItem
import ro.cristiancasapu.karaoke.lyrics.BatchResult
import ro.cristiancasapu.karaoke.meta.ApiMeta
import ro.cristiancasapu.karaoke.meta.MetaFetcher
import ro.cristiancasapu.karaoke.meta.MetaResult
import ro.cristiancasapu.karaoke.meta.Titles
import ro.cristiancasapu.karaoke.meta.SongInfo
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/** One file of a cleanup: who sings what (null: left as it is, for [skipReason]) and what the providers found. */
data class PlanItem(
    val from: File,
    val identity: Identity?,
    val kind: Kind,
    val unsure: Boolean,
    val skipReason: String?,
    val meta: ApiMeta?,
    /** For an unsure name: every reading found (rules, AI), for the owner to listen and choose (owner, 2026-12-07). */
    val choices: List<Identity> = emptyList(),
)

/**
 * Spec 5.3: the app's metadata and clean tags first (no AI), then the file-name rules checked at the providers,
 * then the AI in batches of 50 (one batch in flight), its answers checked at the providers too (2 lookups at once).
 * The rules beat the AI; the AI is only a second opinion for them.
 */
class CleanupPlanner(
    private val meta: MetaFetcher,
    private val ai: suspend (List<String>) -> BatchResult,
    private val tags: (File) -> Tags?,
    /** "AI-ul citește 50 de nume", from the app's texts. */
    private val aiLabel: (Int) -> String = { "" },
) {
    companion object {
        const val DEFERRED = Reasons.DEFERRED
        const val NO_ARTIST = Reasons.NO_ARTIST
        const val UNREADABLE = Reasons.UNREADABLE
        private const val BATCH = 50
    }

    private class Waiting(val i: Int, val t: Track, val kind: Kind, val rules: Identity?)

    suspend fun plan(
        tracks: List<Track>,
        infos: Map<String, SongInfo>,
        marks: Map<String, Kind>,
        progress: (done: Int, total: Int, what: String) -> Unit,
    ): List<PlanItem> = coroutineScope {
        val lookups = Semaphore(2)
        val total = tracks.size
        val done = AtomicInteger(0)
        val out = arrayOfNulls<PlanItem>(tracks.size)
        val waiting = arrayOfNulls<Waiting>(tracks.size)

        suspend fun find(kind: Kind, t: Track, artist: String?, title: String): ApiMeta? = lookups.withPermit {
            val duration = if (kind == Kind.NEGATIVE) null else t.durationMs.takeIf { it > 0 }?.div(1000.0)
            // An answer about another title confirms nothing and brings nothing for the file (owner, 2026-12-08).
            (runCatching { meta.fetch(artist, title, duration) }.getOrNull() as? MetaResult.Found)?.meta?.takeIf { Titles.same(it.title, title) }
        }

        // The provider confirms the names and gives their diacritics; the song keeps its own writing and its own
        // artist (owner, 2026-12-08).
        fun confirmed(m: ApiMeta, artist: String, title: String) = Identity(Titles.artist(artist, m.artist) ?: artist, Titles.spelling(title, m.title), Source.PROVIDER)

        tracks.mapIndexed { i, t ->
            async {
                val kind = Kinds.of(t, marks)
                if (TargetName.isTarget(t.file.nameWithoutExtension, kind)) {
                    progress(done.incrementAndGet(), total, t.file.name)
                    return@async
                }
                val tg = tags(t.file)
                val id = SongIdentity.resolve(t, infos[t.file.path], tg?.artist, tg?.title)
                when (id?.source) {
                    Source.APP, Source.TAGS, Source.FILE_NAME ->
                        out[i] = PlanItem(t.file, id, kind, false, null, find(kind, t, id.artist, id.title))
                    Source.RULES -> {
                        val m = find(kind, t, id.artist, id.title)
                        if (m != null) out[i] = PlanItem(t.file, confirmed(m, id.artist, id.title), kind, false, null, m)
                        else waiting[i] = Waiting(i, t, kind, id)
                    }
                    else -> waiting[i] = Waiting(i, t, kind, null)
                }
                progress(done.incrementAndGet(), total, t.file.name)
            }
        }.awaitAll()

        for (batch in waiting.filterNotNull().chunked(BATCH)) {
            progress(done.get(), total, aiLabel(batch.size))
            val answers: List<ApiBatchItem?> = when (val r = runCatching { ai(batch.map { it.t.file.nameWithoutExtension }) }.getOrNull()) {
                is BatchResult.Items -> batch.mapIndexed { n, w ->
                    r.items.getOrNull(n)?.takeIf { it.name == w.t.file.nameWithoutExtension }
                        ?: r.items.firstOrNull { it.name == w.t.file.nameWithoutExtension }
                }
                else -> List(batch.size) { null } // unavailable, offline or refused: next run
            }
            batch.zip(answers).map { (w, a) -> async { out[w.i] = decide(w, a, ::find, ::confirmed) } }.awaitAll()
        }
        out.filterNotNull()
    }

    private suspend fun decide(
        w: Waiting,
        a: ApiBatchItem?,
        find: suspend (Kind, Track, String?, String) -> ApiMeta?,
        confirmed: (ApiMeta, String, String) -> Identity,
    ): PlanItem {
        fun item(id: Identity?, unsure: Boolean, skip: String? = null, m: ApiMeta? = null, choices: List<Identity> = emptyList()) =
            PlanItem(w.t.file, id, w.kind, unsure, skip, m, if (unsure) choices.distinct().ifEmpty { listOfNotNull(id) } else emptyList())
        if (a == null || a.status == "unavailable") return item(null, false, DEFERRED)
        val aiArtist = a.artist?.trim()?.takeIf { it.isNotEmpty() }
        val aiTitle = a.title?.trim()?.takeIf { it.isNotEmpty() }
        val rules = w.rules
        if (rules != null) {
            if (a.status != "ok" || aiArtist == null || aiTitle == null) return item(rules, true)
            val ai = Identity(aiArtist, aiTitle, Source.AI)
            // The same words are the same name, wherever a comma or a hyphen is put (owner's library, 2026-12-08).
            val same = Titles.same(aiArtist, rules.artist) && Titles.same(aiTitle, rules.title)
            val swapped = Titles.same(aiArtist, rules.title) && Titles.same(aiTitle, rules.artist)
            return when {
                same -> item(rules, false)
                swapped -> find(w.kind, w.t, aiArtist, aiTitle)?.let { item(confirmed(it, aiArtist, aiTitle), false, m = it) }
                    ?: item(ai, true, choices = listOf(ai, rules))
                else -> item(rules, true, choices = listOf(rules, ai))
            }
        }
        if (a.status != "ok" || aiTitle == null) return item(null, false, UNREADABLE)
        if (aiArtist == null) return item(null, false, NO_ARTIST)
        return find(w.kind, w.t, aiArtist, aiTitle)?.let { item(confirmed(it, aiArtist, aiTitle), false, m = it) }
            ?: item(Identity(aiArtist, aiTitle, Source.AI), true)
    }
}
