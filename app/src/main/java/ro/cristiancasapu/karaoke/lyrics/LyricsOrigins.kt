package ro.cristiancasapu.karaoke.lyrics

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Where a song's saved lyrics came from (#57): the server's [source] and [ref] of the text, whether the user
 * [written] them by hand, the [sentRef] the server gave for that text, and whether they were [reported].
 */
@Serializable
data class Origin(
    val source: String? = null,
    val ref: String? = null,
    val written: Boolean = false,
    val sentRef: String? = null,
    val reported: Boolean = false,
    /** The print of the hand-written text: it is the user's own only while the file holds that very text. */
    val hash: String? = null,
) {
    /** Whether [text], as it is on disk, is what the user wrote: a file put in its place is not his, whatever the path says. */
    fun owns(text: String): Boolean = written && hash != null && hash == LyricsOrigins.hash(text)
}

/**
 * The origins, by the song's path, in the app's own data: next to the song stay only the lyrics. A file that
 * cannot be read is an empty store.
 */
class LyricsOrigins(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val form = MapSerializer(String.serializer(), Origin.serializer())

    /** Read once for the process: the questions (one at every change of the lyrics on screen) do not go to the disk. */
    private fun read(): MutableMap<String, Origin> = CACHE.getOrPut(file.absolutePath) {
        if (!file.exists()) HashMap() else runCatching { HashMap(json.decodeFromString(form, file.readText())) }.getOrDefault(HashMap())
    }

    private fun save(m: Map<String, Origin>) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.encodeToString(form, m))
            if (!tmp.renameTo(file)) { file.writeText(tmp.readText()); tmp.delete() }
        }
    }

    private fun change(path: String, f: (Origin?) -> Origin) = synchronized(LOCK) {
        val m = read()
        m[path] = f(m[path])
        save(m)
    }

    fun get(path: String): Origin? = synchronized(LOCK) { read()[path] }

    /** A version of the server saved for the song. The user's own text coming back (the ref he was given) stays his. */
    fun saved(path: String, source: String?, ref: String?) = change(path) { old ->
        val his = old != null && old.written && source == "user" && ref != null && ref == old.sentRef
        Origin(source, ref, written = his, sentRef = if (his) old?.sentRef else null, hash = if (his) old?.hash else null)
    }

    /** New lyrics written by hand. */
    fun written(path: String, text: String) = change(path) { old ->
        Origin(written = true, sentRef = old?.takeIf { it.written }?.sentRef, hash = hash(text))
    }

    /** His own text came back from the server and was saved in the server's form: that form is his now. */
    fun rehash(path: String, text: String) = synchronized(LOCK) {
        val m = read()
        val old = m[path]?.takeIf { it.written } ?: return@synchronized
        m[path] = old.copy(hash = hash(text))
        save(m)
    }

    /** The server kept the hand-written text under [ref]. */
    fun sent(path: String, ref: String?) = change(path) { (it ?: Origin()).copy(sentRef = ref) }

    fun reported(path: String) = change(path) { (it ?: Origin()).copy(reported = true) }

    fun moved(moves: Map<String, String>) = synchronized(LOCK) {
        val m = read()
        val hit = moves.filterKeys { it in m }
        if (hit.isEmpty()) return@synchronized
        for ((from, to) in hit) m.remove(from)?.let { m[to] = it }
        save(m)
    }

    fun removed(paths: Collection<String>) = synchronized(LOCK) {
        val m = read()
        if (paths.none { it in m }) return@synchronized
        for (p in paths) m.remove(p)
        save(m)
    }

    companion object {
        private val LOCK = Any()
        private val CACHE = HashMap<String, MutableMap<String, Origin>>()
        fun hash(text: String): String =
            java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        fun of(filesDir: File) = LyricsOrigins(File(filesDir, "lyrics/origins.json"))
    }
}
