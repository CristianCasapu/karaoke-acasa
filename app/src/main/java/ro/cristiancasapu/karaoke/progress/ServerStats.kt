package ro.cristiancasapu.karaoke.progress

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * How long each step usually takes on the server (`GET /activity/stats`): the estimate before the server's first
 * answer. Rows that cannot be read are left out.
 */
class ServerStats private constructor(private val rows: List<Row>) {
    private class Row(val kind: String, val stage: String, val machine: String?, val perMinute: Boolean, val share: Double, val p50: Double)

    /**
     * The whole work of a [kind] ("search", "job", "instrumental", "transcription"): the sum of each step's usual
     * duration, weighed by how often the work goes through it; per minute of music where the server says so.
     */
    fun typical(kind: String, minutes: Double): Double? {
        val mine = rows.filter { it.kind == kind }.groupBy { it.stage }
        if (mine.isEmpty()) return null
        val sum = mine.values.sumOf { stage ->
            // The general row when there is one; else the middle of the machines'.
            val use = stage.filter { it.machine == null }.ifEmpty { stage }
            use.sumOf { it.p50 * it.share * (if (it.perMinute) minutes else 1.0) } / use.size
        }
        return sum.takeIf { it.isFinite() && it > 0 }
    }

    companion object {
        const val UNKNOWN_MINUTES = 3.5

        fun from(e: JsonElement?): ServerStats? {
            val list = (e as? JsonObject)?.get("stages") as? JsonArray ?: return null
            fun JsonObject.text(k: String) = (this[k] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
            fun JsonObject.num(k: String) = (this[k] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull?.takeIf { it.isFinite() }
            return ServerStats(list.mapNotNull { item ->
                val o = item as? JsonObject ?: return@mapNotNull null
                val kind = o.text("kind") ?: return@mapNotNull null
                val stage = o.text("stage") ?: return@mapNotNull null
                val p50 = o.num("p50_seconds")?.takeIf { it >= 0 && it <= 86_400 } ?: return@mapNotNull null
                val share = o.num("share")?.coerceIn(0.0, 1.0) ?: return@mapNotNull null
                Row(kind, stage, o.text("machine"), (o["per_minute"] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull == true, share, p50)
            })
        }
    }
}
