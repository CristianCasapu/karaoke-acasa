package ro.cristiancasapu.karaoke.progress

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import java.io.File

/**
 * What the server says it is doing (`activity` on every asynchronous resource, ringtone-api): the step, its
 * detail, the percent and its estimate of the time left. Every field may be missing; the codes are shown through
 * the app's own texts.
 */
data class ServerActivity(
    val stage: String?,
    val detail: String? = null,
    val step: Int? = null,
    val steps: Int? = null,
    val progress: Int? = null,
    val etaSec: Double? = null,
    val elapsedSec: Double? = null,
    val queuePosition: Int? = null,
    val found: Int? = null,
) {
    companion object {
        /** Never throws: a field of another type counts as missing. */
        fun from(e: JsonElement?): ServerActivity? {
            val o = e as? JsonObject ?: return null
            fun text(k: String) = (o[k] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            fun number(k: String) = (o[k] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull?.takeIf { it.isFinite() }
            fun count(k: String) = number(k)?.takeIf { it >= 0 && it < 1_000_000 }?.toInt()
            return ServerActivity(
                text("stage"), text("detail"), count("step"), count("steps"),
                number("progress")?.coerceIn(0.0, 100.0)?.toInt(),
                number("eta_seconds")?.coerceIn(0.0, 86_400.0), number("elapsed_seconds")?.coerceIn(0.0, 86_400.0),
                count("queue_position"), count("found"),
            )
        }
    }
}

/**
 * How long each kind of work took on this device, in seconds (for a negative: per minute of music): the estimate
 * when the server gives none. The median of the last [KEEP] runs; one "kind<TAB>seconds" line each.
 */
class DurationStats(private val file: File) {
    private fun read(): List<Pair<String, Double>> = runCatching {
        if (!file.exists()) emptyList() else file.readLines().mapNotNull { line ->
            val i = line.indexOf('\t')
            if (i <= 0) null else line.substring(i + 1).toDoubleOrNull()?.takeIf { ok(it) }?.let { line.substring(0, i) to it }
        }
    }.getOrDefault(emptyList())

    private fun ok(v: Double) = v.isFinite() && v > 0 && v <= 86_400

    fun record(kind: String, seconds: Double) = synchronized(LOCK) {
        if (!ok(seconds)) return@synchronized
        val all = read() + (kind to seconds)
        // The last runs of every kind, in the order they happened.
        val kept = all.withIndex().groupBy { it.value.first }.flatMap { it.value.takeLast(KEEP) }.sortedBy { it.index }.map { it.value }
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(kept.joinToString("") { "${it.first}\t${it.second}\n" })
            if (!tmp.renameTo(file)) { file.writeText(tmp.readText()); tmp.delete() }
        }
        Unit
    }

    fun typical(kind: String): Double? = synchronized(LOCK) {
        val v = read().filter { it.first == kind }.map { it.second }.sorted()
        if (v.isEmpty()) null else v[v.size / 2]
    }

    companion object {
        const val KEEP = 20
        private val LOCK = Any()
        fun of(filesDir: File) = DurationStats(File(filesDir, "progress/durations.txt"))
    }
}
