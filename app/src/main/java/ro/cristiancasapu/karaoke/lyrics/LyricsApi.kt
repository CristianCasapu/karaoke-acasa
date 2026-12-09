package ro.cristiancasapu.karaoke.lyrics

import ro.cristiancasapu.karaoke.progress.ServerActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * The lyrics object of ringtone-api (contract: ringtone-api/docs/API.md). Field names match the JSON.
 *
 * The fields added by 0.9.0 are kept raw: a new field with an unexpected shape must never lose the lyrics, so
 * [Stanzas] and the credit rules read them leniently (#54).
 */
@Suppress("PropertyName")
@Serializable
data class ApiLyrics(
    val source: String,
    val synced: Boolean,
    val lines: List<ApiLine> = emptyList(),
    val text: String? = null,
    val url: String? = null,
    val diacritics_restored: Boolean = false,
    val stanzas: JsonElement? = null,
    val lyricist: JsonElement? = null,
    val composer: JsonElement? = null,
    val credits_source: JsonElement? = null,
    val album: JsonElement? = null,
    val year: JsonElement? = null,
    /** 0.10.0 (#57): the server's name for this text, and the date of the owner's correction; raw, like the rest. */
    @kotlinx.serialization.SerialName("ref") val refRaw: JsonElement? = null,
    @kotlinx.serialization.SerialName("revised_at") val revisedRaw: JsonElement? = null,
) {
    val ref: String? get() = (refRaw as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
    @Suppress("PropertyName")
    val revised_at: String? get() = (revisedRaw as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
}

@Serializable
data class ApiLine(val start: Double, val end: Double, val text: String)

/** Why a lyrics request gave nothing. */
sealed interface ApiResult {
    data object NotFound : ApiResult
    data object Unauthorized : ApiResult
    data object Offline : ApiResult
    /** 429 or 503: the server cannot take the request now; [retryAfterSec] when it said how long to wait. */
    data class Busy(val retryAfterSec: Long?) : ApiResult
    /** 403: the key has no right to this, or the install was blocked. */
    data object Forbidden : ApiResult
    data class Error(val message: String) : ApiResult
}

/** `GET /api/v1/lyrics/versions`: one version of the lyrics, with who sings it and its first lines. */
@Suppress("PropertyName")
@Serializable
data class ApiVersion(
    val id: String,
    val artist: String? = null,
    val title: String? = null,
    val same_artist: Boolean = false,
    val preview: String = "",
    val lyrics: ApiLyrics,
    /** 0.9.0: how the version was found; raw, see [ApiLyrics]. */
    val match: JsonElement? = null,
    /** #58 (server 0.12.0): false when the version's times were made for a recording of another length; null when it cannot be told. */
    @kotlinx.serialization.SerialName("timing_fits") val timingRaw: JsonElement? = null,
) {
    val timingFits: Boolean? get() = (timingRaw as? JsonPrimitive)?.takeIf { !it.isString }?.content?.let { if (it == "true") true else if (it == "false") false else null }
    /** Found with the artist and the title asked for: the only match saved with nobody there to choose (D-0009). */
    val sureMatch: Boolean get() = (match as? JsonPrimitive)?.takeIf { it.isString }?.content == "artist_title"

    /** Found only by its title, or by the AI: it may be another song with the same name. */
    val byTitleOnly: Boolean get() = (match as? JsonPrimitive)?.takeIf { it.isString }?.content.let { it == "title_only" || it == "ai" }
}

sealed interface VersionsResult {
    data class Found(val versions: List<ApiVersion>) : VersionsResult
    data object NotFound : VersionsResult
    data class Failed(val problem: ApiResult) : VersionsResult
}

/** `GET /api/v1/parse`: artist and title an AI read from a file name. */
@Serializable
data class ApiGuess(val artist: String? = null, val title: String, val provider: String = "", val model: String = "")

/** `POST /api/v1/parse/batch`: one answer per name, in the order sent. */
@Serializable
data class ApiBatchItem(
    val name: String,
    val status: String,
    val artist: String? = null,
    val title: String? = null,
    val provider: String? = null,
    val model: String? = null,
)

@Serializable
private class BatchBody(val names: List<String>)

@Serializable
private class BatchAnswer(val items: List<ApiBatchItem>)

sealed interface BatchResult {
    data class Items(val items: List<ApiBatchItem>) : BatchResult
    /** 503 AI_UNAVAILABLE: no AI provider can be used now. */
    data object Unavailable : BatchResult
    data class Failed(val problem: ApiResult) : BatchResult
}

fun interface LyricsVersions {
    /** Every version of the song's lyrics; [rawTitle] is the file name, [lyricist] who wrote them, when known (#54). */
    suspend fun versions(artist: String?, title: String, durationSec: Double?, rawTitle: String?, lyricist: String?): VersionsResult
}

sealed interface ConnCheck {
    data class Ok(val version: String) : ConnCheck
    data object BadToken : ConnCheck
    data object Offline : ConnCheck
}

@Serializable
private data class Health(val version: String = "?")

internal class Answer(val code: Int, val body: String, val retryAfter: String? = null) {
    /** What a refusal means, the same on every route (audit 2026-12-09). */
    fun problem(): ApiResult = when (code) {
        401 -> ApiResult.Unauthorized
        403 -> ApiResult.Forbidden
        429, 503 -> ApiResult.Busy(retryAfter?.trim()?.toLongOrNull()?.coerceIn(1, 3600))
        else -> ApiResult.Error("HTTP $code")
    }
}

/**
 * The call, cancelled for real when the coroutine is (final review 2026-12-07 #1): a blocking execute() under
 * runInterruptible kept waiting on the socket after the minute was over.
 */
internal suspend fun okhttp3.Call.answer(): Answer = kotlinx.coroutines.suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { runCatching { cancel() } }
    enqueue(object : okhttp3.Callback {
        override fun onFailure(call: okhttp3.Call, e: IOException) {
            if (cont.isActive) cont.resumeWith(Result.failure(e))
        }

        override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
            val r = try {
                response.use { Result.success(Answer(it.code, it.body?.string().orEmpty(), it.header("Retry-After"))) }
            } catch (e: IOException) {
                Result.failure(e)
            }
            if (cont.isActive) cont.resumeWith(r)
        }
    })
}

/** The cancellable call, for the other clients of the same server. */
object LyricsCalls {
    suspend fun okhttp3.Call.await(): Pair<Int, String> = answer().let { it.code to it.body }
}

class LyricsApi(
    private val baseUrl: String, private val token: String, private val client: OkHttpClient,
    private val pause: suspend (Long) -> Unit = { kotlinx.coroutines.delay(it) },
    private val now: () -> Long = { System.nanoTime() / 1_000_000 },
    /** Set when the server turned out not to have `/lyrics/searches`: shared by whoever makes the clients, so it is asked once. */
    private val steppedOff: java.util.concurrent.atomic.AtomicBoolean = java.util.concurrent.atomic.AtomicBoolean(false),
) : LyricsVersions {
    private companion object { const val RAW_MAX = 300; const val LYRICIST_MAX = 200; const val MAX_VERSIONS = 12; const val NAME_MAX = 200; const val DURATION_MAX = 3600.0
        /** The server's search ends within a minute (owner's rule); the app waits a little longer than that. */
        const val SEARCH_MAX_MS = 75_000L
        const val SEARCH_POLL_MS = 1_000L
        const val SEARCH_POLL_NEAR_MS = 300L
        const val SEARCH_NEAR_SEC = 2.0
        const val SEARCH_BAD_MAX = 5
        val SEARCH_ID = Regex("^[A-Za-z0-9_-]{1,80}$")
    }
    private val json = Json { ignoreUnknownKeys = true }

    private fun get(path: String, params: Map<String, String?>): Request? {
        val url = "$baseUrl/api/v1/$path".toHttpUrlOrNull()?.newBuilder()?.apply {
            for ((k, v) in params) if (!v.isNullOrBlank()) addQueryParameter(k, v)
        }?.build() ?: return null
        // The server writes its labels in this language; the app shows only Romanian.
        return Request.Builder().url(url).header("Authorization", "Bearer $token").header("Accept-Language", "ro").build()
    }

    suspend fun versions(artist: String?, title: String, durationSec: Double?, rawTitle: String? = null): VersionsResult =
        versions(artist, title, durationSec, rawTitle, null)

    override suspend fun versions(artist: String?, title: String, durationSec: Double?, rawTitle: String?, lyricist: String?): VersionsResult = withContext(Dispatchers.IO) {
        val req = get("lyrics/versions", mapOf(
            "title" to title.take(NAME_MAX), "artist" to artist?.take(NAME_MAX),
            "duration" to durationSec?.takeIf { it > 0 && it <= DURATION_MAX }?.toString(), "raw_title" to rawTitle?.take(RAW_MAX),
            "lyricist" to lyricist?.trim()?.take(LYRICIST_MAX),
        ))
            ?: return@withContext VersionsResult.Failed(ApiResult.Error("adresă invalidă"))
        try {
            client.newCall(req).answer().let { r ->
                when (r.code) {
                    // The same id twice would crash the list that shows them (its rows are keyed by id).
                    200 -> json.decodeFromString<List<ApiVersion>>(r.body).distinctBy { it.id }.take(MAX_VERSIONS)
                        .let { if (it.isEmpty()) VersionsResult.NotFound else VersionsResult.Found(it) }
                    404 -> VersionsResult.NotFound
                    else -> VersionsResult.Failed(r.problem())
                }
            }
        } catch (e: IOException) {
            VersionsResult.Failed(ApiResult.Offline)
        } catch (e: SerializationException) {
            VersionsResult.Failed(ApiResult.Error("răspuns invalid"))
        } catch (e: IllegalArgumentException) {
            VersionsResult.Failed(ApiResult.Error("răspuns invalid"))
        }
    }

    /** `GET /api/v1/activity/stats`: how long each step usually takes on the server; null when it cannot be had. */
    suspend fun activityStats(): ro.cristiancasapu.karaoke.progress.ServerStats? = withContext(Dispatchers.IO) {
        val url = "$baseUrl/api/v1/activity/stats".toHttpUrlOrNull() ?: return@withContext null
        try {
            val r = client.newCall(Request.Builder().url(url).header("Authorization", "Bearer $token").build()).answer()
            if (r.code == 200) ro.cristiancasapu.karaoke.progress.ServerStats.from(json.parseToJsonElement(r.body)) else null
        } catch (e: IOException) {
            null
        } catch (e: SerializationException) {
            null
        }
    }

    private class SearchState(val id: String, val status: String, val activity: ServerActivity?, val versions: List<ApiVersion>?, val errorCode: String?)

    private fun searchState(body: String): SearchState? = try {
        val o = json.parseToJsonElement(body) as? kotlinx.serialization.json.JsonObject
        val id = (o?.get("id") as? JsonPrimitive)?.takeIf { it.isString }?.content
        val status = (o?.get("status") as? JsonPrimitive)?.takeIf { it.isString }?.content
        if (o == null || id.isNullOrBlank() || status == null || !SEARCH_ID.matches(id)) null else SearchState(
            id, status, ServerActivity.from(o["activity"]),
            // One by one: a version the app cannot read does not take the others with it.
            (o["versions"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { v ->
                try { json.decodeFromJsonElement(ApiVersion.serializer(), v) } catch (e: SerializationException) { null } catch (e: IllegalArgumentException) { null }
            },
            ((o["error"] as? kotlinx.serialization.json.JsonObject)?.get("code") as? JsonPrimitive)?.takeIf { it.isString }?.content,
        )
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    /**
     * The same search as [versions], told step by step (#58, ringtone-api `POST /lyrics/searches`): [onActivity]
     * gets what the server is doing about once a second. A server without the route is asked the old way; the
     * lyrics never depend on the new form. Left before its end (cancelled, or past [SEARCH_MAX_MS]), the search
     * is stopped on the server too.
     */
    suspend fun versionsStepped(
        artist: String?, title: String, durationSec: Double?, rawTitle: String?, lyricist: String?, onActivity: (ServerActivity) -> Unit,
    ): VersionsResult = withContext(Dispatchers.IO) {
        if (steppedOff.get()) return@withContext versions(artist, title, durationSec, rawTitle, lyricist)
        val url = "$baseUrl/api/v1/lyrics/searches".toHttpUrlOrNull() ?: return@withContext VersionsResult.Failed(ApiResult.Error("adresă invalidă"))
        val body = kotlinx.serialization.json.buildJsonObject {
            put("title", JsonPrimitive(title.take(NAME_MAX)))
            artist?.takeIf { it.isNotBlank() }?.let { put("artist", JsonPrimitive(it.take(NAME_MAX))) }
            durationSec?.takeIf { it > 0 && it <= DURATION_MAX }?.let { put("duration", JsonPrimitive(it)) }
            rawTitle?.takeIf { it.isNotBlank() }?.let { put("raw_title", JsonPrimitive(it.take(RAW_MAX))) }
            lyricist?.trim()?.takeIf { it.isNotBlank() }?.let { put("lyricist", JsonPrimitive(it.take(LYRICIST_MAX))) }
        }.toString().toRequestBody("application/json".toMediaType())
        fun req(u: okhttp3.HttpUrl) = Request.Builder().url(u).header("Authorization", "Bearer $token").header("Accept-Language", "ro")
        val first = try {
            client.newCall(req(url).post(body).build()).answer()
        } catch (e: IOException) {
            return@withContext VersionsResult.Failed(ApiResult.Offline)
        }
        when (first.code) {
            404, 405 -> { steppedOff.set(true); return@withContext versions(artist, title, durationSec, rawTitle, lyricist) }
            200, 201, 202 -> Unit
            // A key that is refused is refused on the old route too.
            401, 403 -> return@withContext VersionsResult.Failed(first.problem())
            // Busy (the server takes a few searches at a time) or broken: the old route still finds the lyrics.
            else -> return@withContext versions(artist, title, durationSec, rawTitle, lyricist)
        }
        // A start that cannot be read: the old way still finds the lyrics.
        var st = searchState(first.body) ?: return@withContext versions(artist, title, durationSec, rawTitle, lyricist)
        val one = url.newBuilder().addPathSegment(st.id).build()
        val deadline = now() + SEARCH_MAX_MS
        var ended = false
        try {
            var bad = 0
            while (true) {
                st.activity?.let { runCatching { onActivity(it) } }
                when (st.status) {
                    "done" -> {
                        ended = true
                        val v = st.versions.orEmpty().distinctBy { it.id }.take(MAX_VERSIONS)
                        return@withContext if (v.isEmpty()) VersionsResult.NotFound else VersionsResult.Found(v)
                    }
                    "failed" -> {
                        ended = true
                        // The search broke on the server: the old route is asked before anything is called an error.
                        return@withContext if (st.errorCode == "LYRICS_NOT_FOUND") VersionsResult.NotFound else versions(artist, title, durationSec, rawTitle, lyricist)
                    }
                }
                if (now() >= deadline) return@withContext VersionsResult.Failed(ApiResult.Error("timp depășit"))
                // Near the end, sooner: the answer is not left waiting for the next second.
                pause(if (st.activity?.etaSec?.let { it <= SEARCH_NEAR_SEC } == true) SEARCH_POLL_NEAR_MS else SEARCH_POLL_MS)
                val a = try { client.newCall(req(one).build()).answer() } catch (e: IOException) { null }
                val next = when (a?.code) {
                    null -> null
                    200 -> searchState(a.body)
                    // The server no longer knows the search (it restarted): asked again the old way, never "nothing found".
                    404 -> { ended = true; return@withContext versions(artist, title, durationSec, rawTitle, lyricist) }
                    401, 403 -> return@withContext VersionsResult.Failed(a.problem())
                    else -> null
                }
                if (next != null) { bad = 0; st = next } else if (++bad > SEARCH_BAD_MAX) {
                    return@withContext VersionsResult.Failed(if (a == null) ApiResult.Offline else a.problem())
                }
            }
            @Suppress("UNREACHABLE_CODE")
            VersionsResult.NotFound
        } finally {
            if (!ended) runCatching {
                client.newCall(req(one).delete().build()).enqueue(object : okhttp3.Callback {
                    override fun onFailure(call: okhttp3.Call, e: IOException) = Unit
                    override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) = response.close()
                })
            }
        }
    }

    /** `GET /api/v1/parse`: the AI's reading of a file name, for the song's details and the cleanup. */
    suspend fun parse(fileName: String): ApiGuess? = withContext(Dispatchers.IO) {
        val req = get("parse", mapOf("name" to fileName.take(300))) ?: return@withContext null
        try {
            client.newCall(req).answer().let { r ->
                if (r.code == 200) json.decodeFromString<ApiGuess>(r.body).takeIf { it.title.isNotBlank() } else null
            }
        } catch (e: IOException) {
            null
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /** At most 50 names of at most 300 characters (the server's limits). */
    suspend fun parseBatch(names: List<String>): BatchResult = withContext(Dispatchers.IO) {
        val url = "$baseUrl/api/v1/parse/batch".toHttpUrlOrNull() ?: return@withContext BatchResult.Failed(ApiResult.Error("adresă invalidă"))
        val body = json.encodeToString(BatchBody.serializer(), BatchBody(names.take(50).map { it.take(300) }))
            .toRequestBody("application/json".toMediaType())
        val req = Request.Builder().url(url).header("Authorization", "Bearer $token").post(body).build()
        try {
            client.newCall(req).execute().use { r ->
                when (r.code) {
                    200 -> BatchResult.Items(json.decodeFromString(BatchAnswer.serializer(), r.body?.string().orEmpty()).items)
                    503 -> BatchResult.Unavailable
                    401 -> BatchResult.Failed(ApiResult.Unauthorized)
                    else -> BatchResult.Failed(ApiResult.Error("HTTP ${r.code}"))
                }
            }
        } catch (e: IOException) {
            BatchResult.Failed(ApiResult.Offline)
        } catch (e: SerializationException) {
            BatchResult.Failed(ApiResult.Error("răspuns invalid"))
        } catch (e: IllegalArgumentException) {
            BatchResult.Failed(ApiResult.Error("răspuns invalid"))
        }
    }

    /** "Testează conexiunea": the public /health gives the version; a job that does not exist checks the token. */
    suspend fun check(): ConnCheck = withContext(Dispatchers.IO) {
        try {
            val version = client.newCall(Request.Builder().url("$baseUrl/api/v1/health").build()).execute().use { r ->
                if (!r.isSuccessful) return@withContext ConnCheck.Offline
                json.decodeFromString<Health>(r.body?.string().orEmpty()).version
            }
            val probe = Request.Builder().url("$baseUrl/api/v1/jobs/00000000-0000-0000-0000-000000000000")
                .header("Authorization", "Bearer $token").build()
            // /health is public: the key is judged on a route that needs it, where the token and the right are checked
            // before the job is looked up (peer note, 2026-12-09). 404: a good key with the right to jobs; 401: wrong
            // or revoked; 403: a real key without the right. A limit (429) or a server error says nothing about the
            // key: as if the server did not answer, so a key is neither saved nor refused then.
            client.newCall(probe).execute().use { r ->
                when {
                    r.code == 401 || r.code == 403 -> ConnCheck.BadToken
                    r.code == 404 || r.isSuccessful -> ConnCheck.Ok(version)
                    else -> ConnCheck.Offline
                }
            }
        } catch (e: IOException) {
            ConnCheck.Offline
        } catch (e: SerializationException) {
            ConnCheck.Offline
        } catch (e: IllegalArgumentException) {
            ConnCheck.Offline
        }
    }
}
