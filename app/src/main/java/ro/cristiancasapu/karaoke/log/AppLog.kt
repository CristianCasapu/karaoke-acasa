package ro.cristiancasapu.karaoke.log

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.time.Instant

/** One line of the app's log, as `POST /api/v1/telemetry` takes it (ringtone-api docs/API.md). */
@Serializable
data class LogEvent(val ts: String, val level: String, val cat: String, val msg: String, val data: JsonObject = JsonObject(emptyMap()))

/**
 * Everything the app does, kept in `filesDir/log/events.jsonl` and sent to the server for debugging (owner,
 * 2026-12-06). Secrets and lyrics never reach the file. The file stays under [MAX_BYTES]: the oldest 20% go first.
 */
object AppLog {
    const val MAX_BYTES = 5L * 1024 * 1024
    private const val BATCH = 500
    private const val FLUSH_EVERY = 200
    private val SECRET_KEYS = setOf("token", "api_key", "apikey", "authorization", "password", "secret", "lyrics")
    /** Owner 2026-12-07: the log goes to the server, so it carries counts, never the names or paths of the songs. */
    private val NAME_KEYS = setOf("from", "to", "label", "result", "path", "name", "title", "artist", "query")
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()
    private val flushing = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    internal var maxBytes = MAX_BYTES
    private var file: File? = null
    private var send: (suspend (List<LogEvent>) -> Boolean)? = null
    private var autoFlush = true
    private var sinceFlush = 0
    private var crashInstalled = false

    val ready: Boolean get() = synchronized(lock) { file != null }

    fun init(ctx: Context, send: suspend (List<LogEvent>) -> Boolean) = init(ctx.filesDir, true, send)

    internal fun init(dir: File, autoFlush: Boolean = true, send: suspend (List<LogEvent>) -> Boolean) {
        synchronized(lock) {
            file = File(dir, "log/events.jsonl").also { it.parentFile?.mkdirs() }
            this.send = send
            this.autoFlush = autoFlush
            sinceFlush = 0
        }
    }

    internal fun reset() = synchronized(lock) { file = null; send = null; maxBytes = MAX_BYTES; crashInstalled = false }

    fun d(cat: String, msg: String, data: Map<String, Any?> = emptyMap()) = log("debug", cat, msg, data)
    fun i(cat: String, msg: String, data: Map<String, Any?> = emptyMap()) = log("info", cat, msg, data)
    fun w(cat: String, msg: String, data: Map<String, Any?> = emptyMap()) = log("warn", cat, msg, data)
    fun e(cat: String, msg: String, data: Map<String, Any?> = emptyMap()) = log("error", cat, msg, data)

    private fun log(level: String, cat: String, msg: String, data: Map<String, Any?>) {
        val ev = LogEvent(Instant.now().toString(), level, cat.take(40), msg.take(2000), scrub(data))
        val line = json.encodeToString(LogEvent.serializer(), ev)
        val due = synchronized(lock) {
            val f = file ?: return
            runCatching {
                f.appendText(line + "\n")
                if (f.length() > maxBytes) trim(f)
            }
            sinceFlush++
            autoFlush && sinceFlush >= FLUSH_EVERY
        }
        if (due) scope.launch { flush() }
    }

    /** Drops the oldest lines until the file is at most 80% of [maxBytes]. */
    private fun trim(f: File) {
        val lines = f.readLines()
        var size = f.length()
        var drop = 0
        while (drop < lines.size && size > maxBytes * 8 / 10) {
            size -= lines[drop].toByteArray().size + 1
            drop++
        }
        f.writeText(lines.drop(drop).joinToString("") { it + "\n" })
    }

    private fun scrub(data: Map<String, Any?>): JsonObject =
        JsonObject(data.filterKeys { it.lowercase() !in SECRET_KEYS && it.lowercase() !in NAME_KEYS }
            .mapValues { (k, v) -> if (k.lowercase() in ERROR_KEYS) toJson(errorClass(v)) else toJson(v) })

    /** Final review 2026-12-07: exception messages name files („există deja: x.mp3”), so only the class is kept. */
    private val ERROR_KEYS = setOf("error", "exception", "cause")

    private fun errorClass(v: Any?): String? = when (v) {
        null -> null
        is Throwable -> v.javaClass.name
        else -> v.toString().substringBefore(':').trim()
    }

    /** The stack of [e] with every message removed: classes and lines only. */
    internal fun bareStack(e: Throwable): String = e.stackTraceToString().lineSequence().joinToString("\n") { line ->
        val t = line.trimStart()
        if (t.startsWith("at ") || t.startsWith("...")) line else line.substringBefore(": ")
    }

    private fun toJson(v: Any?): JsonElement = when (v) {
        null -> JsonNull
        is JsonElement -> v
        is Boolean -> JsonPrimitive(v)
        is Number -> JsonPrimitive(v)
        is String -> JsonPrimitive(v.take(2000))
        is Map<*, *> -> scrub(v.entries.associate { (k, x) -> k.toString() to x })
        is Iterable<*> -> JsonArray(v.map { toJson(it) })
        else -> JsonPrimitive(v.toString().take(2000))
    }

    /** Sends the file in batches of at most 500; only what the server accepted is removed. */
    suspend fun flush() = flushing.withLock {
        val sender = synchronized(lock) { send } ?: return@withLock
        while (true) {
            val batch = synchronized(lock) {
                val f = file ?: return@withLock
                if (!f.exists()) return@withLock
                f.readLines().filter { it.isNotBlank() }.take(BATCH)
            }
            if (batch.isEmpty()) return@withLock
            val events = batch.mapNotNull { runCatching { json.decodeFromString(LogEvent.serializer(), it) }.getOrNull() }
            val ok = events.isEmpty() || runCatching { sender(events) }.getOrDefault(false)
            if (!ok) return@withLock
            synchronized(lock) {
                val f = file ?: return@withLock
                // Lines are only appended or trimmed from the front; the batch is removed where it still starts.
                val now = f.readLines().filter { it.isNotBlank() }
                val rest = if (now.take(batch.size) == batch) now.drop(batch.size) else now.filterNot { it in batch.toSet() }
                f.writeText(rest.joinToString("") { it + "\n" })
                sinceFlush = 0
            }
        }
    }

    /** An uncaught exception is written to the log (sent at the next start), then handed to the previous handler. */
    fun crashHandler() {
        if (crashInstalled) return
        crashInstalled = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { e("crash", bareStack(e).take(2000), mapOf("thread" to t.name)) }
            previous?.uncaughtException(t, e)
        }
    }
}
