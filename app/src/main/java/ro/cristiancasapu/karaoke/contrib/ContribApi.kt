package ro.cristiancasapu.karaoke.contrib

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** How the server took one entry of the queue. */
sealed interface Sent {
    /** Kept (or not needed, or known already); [ref] is the server's name for a contributed text. */
    data class Ok(val ref: String?) : Sent
    /** Refused for what it is (422): never sent again. */
    data object Drop : Sent
    /** Refused for who sends it (403): nothing more is sent now. */
    data object Blocked : Sent
    /** Not now: no network, no routes yet, the server busy; [afterSec] when it said how long to wait. */
    data class Later(val afterSec: Long?) : Sent
    /** Taken, with an answer that cannot be read. */
    data object Garbled : Sent
}

interface ContribSender {
    suspend fun contribute(artist: String?, title: String, durationSec: Double?, rawTitle: String?, text: String): Sent
    suspend fun report(artist: String?, title: String, source: String?, ref: String?, reason: String): Sent
}

/** `POST /api/v1/lyrics/contributions` and `POST /api/v1/lyrics/reports` (ringtone-api 0.10.0). */
class ContribApi(
    private val baseUrl: String, private val token: String, private val installId: String, private val client: OkHttpClient,
) : ContribSender {
    private companion object { const val RAW_MAX = 300; const val TITLE_MAX = 200; const val MAX_WAIT = 24 * 3600L }

    override suspend fun contribute(artist: String?, title: String, durationSec: Double?, rawTitle: String?, text: String): Sent =
        post("lyrics/contributions", buildJsonObject {
            put("artist", artist?.take(TITLE_MAX))
            put("title", title.take(TITLE_MAX))
            put("duration", durationSec?.takeIf { it > 0 && it.isFinite() })
            put("raw_title", rawTitle?.take(RAW_MAX))
            put("text", text)
        })

    override suspend fun report(artist: String?, title: String, source: String?, ref: String?, reason: String): Sent =
        post("lyrics/reports", buildJsonObject {
            put("artist", artist?.take(TITLE_MAX))
            put("title", title.take(TITLE_MAX))
            put("source", source)
            put("ref", ref)
            put("reason", reason)
            put("note", JsonNull)
        })

    private suspend fun post(path: String, body: JsonObject): Sent = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$baseUrl/api/v1/$path".toHttpUrlOrNull() ?: return@runCatching Sent.Later(null)
            val req = Request.Builder().url(url).header("Authorization", "Bearer $token").header("X-Install-Id", installId)
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            client.newCall(req).execute().use { r ->
                when (r.code) {
                    in 200..299 -> read(r.body?.string().orEmpty())
                    403 -> Sent.Blocked
                    429 -> Sent.Later(r.header("Retry-After")?.trim()?.toLongOrNull()?.coerceIn(1, MAX_WAIT))
                    400, 413, 422 -> Sent.Drop
                    else -> Sent.Later(null)
                }
            }
        }.getOrDefault(Sent.Later(null))
    }

    private fun read(body: String): Sent {
        val o = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return Sent.Garbled
        (o["status"] as? JsonPrimitive)?.takeIf { it.isString } ?: return Sent.Garbled
        return Sent.Ok((o["ref"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() })
    }
}
