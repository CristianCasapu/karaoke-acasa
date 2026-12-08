package ro.cristiancasapu.karaoke.contrib

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.text.Normalizer

/**
 * One thing waiting to go to the server (#57): hand-written lyrics of a song, or a report of the lyrics it has.
 * It holds what the request needs except the lyrics themselves, which are read from disk when it leaves.
 */
@Serializable
data class Entry(
    val kind: String,
    val path: String,
    val artist: String? = null,
    val title: String,
    val durationSec: Double? = null,
    val rawTitle: String? = null,
    val source: String? = null,
    val ref: String? = null,
    val reason: String? = null,
    val at: Long,
    val tries: Int = 0,
) {
    companion object {
        const val CONTRIBUTION = "c"
        const val REPORT = "r"
        fun contribution(path: String, artist: String?, title: String, durationSec: Double?, rawTitle: String?, at: Long) =
            Entry(CONTRIBUTION, path, artist, title, durationSec, rawTitle, at = at)
        fun report(path: String, artist: String?, title: String, source: String?, ref: String?, reason: String, at: Long) =
            Entry(REPORT, path, artist, title, source = source, ref = ref, reason = reason, at = at)
    }
}

/** The queue on disk. One entry of a kind for a song; a file that cannot be read is an empty queue. */
class Outbox(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val form = ListSerializer(Entry.serializer())

    private fun read(): List<Entry> =
        if (!file.exists()) emptyList() else runCatching { json.decodeFromString(form, file.readText()) }.getOrDefault(emptyList())

    private fun save(l: List<Entry>) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.encodeToString(form, l))
            if (!tmp.renameTo(file)) { file.writeText(tmp.readText()); tmp.delete() }
        }
    }

    private fun edit(f: (List<Entry>) -> List<Entry>) = synchronized(LOCK) {
        val before = read()
        val after = f(before)
        if (after != before) save(after)
    }

    /** One contribution for a song; one report for a version of its lyrics. */
    private fun same(a: Entry, b: Entry) = a.kind == b.kind && a.path == b.path && (a.kind != Entry.REPORT || a.ref == b.ref)

    fun all(): List<Entry> = synchronized(LOCK) { read() }
    fun add(e: Entry) = edit { (it.filterNot { o -> same(o, e) } + e).takeLast(MAX) }
    fun remove(e: Entry) = edit { it.filterNot { o -> same(o, e) } }
    fun bump(e: Entry) = edit { it.map { o -> if (same(o, e)) o.copy(tries = o.tries + 1) else o } }
    fun moved(moves: Map<String, String>) = edit { it.map { o -> moves[o.path]?.let { to -> o.copy(path = to) } ?: o } }

    companion object {
        const val MAX = 50
        private val LOCK = Any()
        fun of(filesDir: File) = Outbox(File(filesDir, "contrib/outbox.json"))
    }
}

/** What is worth sending: the server wants at least four verses that are not labels, in at most 20,000 characters. */
object ContribRules {
    const val MIN_VERSES = 4
    const val MAX_CHARS = 20_000
    private val LABEL = Regex("""^\[?\s*(refren|chorus|pre-?refren|pre-?chorus|punte|bridge|intro|final|outro|strofa|verse)\s*\d{0,3}\s*:?\s*\]?\s*:?$""")

    private fun label(row: String): Boolean =
        LABEL.matches(Normalizer.normalize(row, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase())

    fun sendable(text: String): Boolean =
        text.length <= MAX_CHARS && text.split("\n").map { it.trim() }.count { it.isNotEmpty() && !label(it) } >= MIN_VERSES
}
