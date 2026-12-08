package ro.cristiancasapu.karaoke.lyrics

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
)

@Serializable
data class ApiLine(val start: Double, val end: Double, val text: String)

sealed interface ApiResult {
    data class Found(val lyrics: ApiLyrics) : ApiResult
    data object NotFound : ApiResult
    data object Unauthorized : ApiResult
    data object Offline : ApiResult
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
) {
    /** Found with the artist and the title asked for: the only match saved with nobody there to choose (D-0009). */
    val sureMatch: Boolean get() = (match as? JsonPrimitive)?.takeIf { it.isString }?.content == "artist_title"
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

interface LyricsVersions {
    /** [rawTitle]: the file name without extension (ringtone-api 0.7.2 reads it at the AI step; older ones ignore it). */
    suspend fun versions(artist: String?, title: String, durationSec: Double?, rawTitle: String? = null, lyricist: String? = null): VersionsResult
    /** Null when no AI is available or it could not read the name. */
    suspend fun parse(fileName: String): ApiGuess?
}

sealed interface ConnCheck {
    data class Ok(val version: String) : ConnCheck
    data object BadToken : ConnCheck
    data object Offline : ConnCheck
}

@Serializable
private data class Health(val version: String = "?")

fun interface LyricsFetcher {
    suspend fun fetch(artist: String?, title: String, durationSec: Double?): ApiResult

    /** With the raw file name for the server's AI step; fetchers that do not use it answer as without. */
    suspend fun fetch(artist: String?, title: String, durationSec: Double?, rawTitle: String?): ApiResult = fetch(artist, title, durationSec)
}

/** A finished answer: the status and the whole body, read on OkHttp's own thread. */
internal class Answer(val code: Int, val body: String)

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
                response.use { Result.success(Answer(it.code, it.body?.string().orEmpty())) }
            } catch (e: IOException) {
                Result.failure(e)
            }
            if (cont.isActive) cont.resumeWith(r)
        }
    })
}

class LyricsApi(private val baseUrl: String, private val token: String, private val client: OkHttpClient) : LyricsFetcher, LyricsVersions {
    private companion object { const val RAW_MAX = 300; const val LYRICIST_MAX = 200; const val MAX_VERSIONS = 12 }
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun fetch(artist: String?, title: String, durationSec: Double?): ApiResult = fetch(artist, title, durationSec, null)

    override suspend fun fetch(artist: String?, title: String, durationSec: Double?, rawTitle: String?): ApiResult = withContext(Dispatchers.IO) {
        val url = "$baseUrl/api/v1/lyrics".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("title", title)
            ?.apply { if (!artist.isNullOrBlank()) addQueryParameter("artist", artist) }
            ?.apply { if (durationSec != null && durationSec > 0) addQueryParameter("duration", durationSec.toString()) }
            ?.apply { if (!rawTitle.isNullOrBlank()) addQueryParameter("raw_title", rawTitle.take(RAW_MAX)) }
            ?.build() ?: return@withContext ApiResult.Error("adresă invalidă")
        val req = Request.Builder().url(url).header("Authorization", "Bearer $token").build()
        try {
            client.newCall(req).answer().let { r ->
                when (r.code) {
                    200 -> ApiResult.Found(json.decodeFromString<ApiLyrics>(r.body))
                    404 -> ApiResult.NotFound
                    401 -> ApiResult.Unauthorized
                    else -> ApiResult.Error("HTTP ${r.code}")
                }
            }
        } catch (e: IOException) {
            ApiResult.Offline
        } catch (e: SerializationException) {
            ApiResult.Error("răspuns invalid")
        } catch (e: IllegalArgumentException) {
            ApiResult.Error("răspuns invalid")
        }
    }

    private fun get(path: String, params: Map<String, String?>): Request? {
        val url = "$baseUrl/api/v1/$path".toHttpUrlOrNull()?.newBuilder()?.apply {
            for ((k, v) in params) if (!v.isNullOrBlank()) addQueryParameter(k, v)
        }?.build() ?: return null
        // The server writes its labels in this language; the app shows only Romanian.
        return Request.Builder().url(url).header("Authorization", "Bearer $token").header("Accept-Language", "ro").build()
    }

    override suspend fun versions(artist: String?, title: String, durationSec: Double?, rawTitle: String?, lyricist: String?): VersionsResult = withContext(Dispatchers.IO) {
        val req = get("lyrics/versions", mapOf(
            "title" to title, "artist" to artist, "duration" to durationSec?.takeIf { it > 0 }?.toString(), "raw_title" to rawTitle?.take(RAW_MAX),
            "lyricist" to lyricist?.trim()?.take(LYRICIST_MAX),
        ))
            ?: return@withContext VersionsResult.Failed(ApiResult.Error("adresă invalidă"))
        try {
            client.newCall(req).answer().let { r ->
                when (r.code) {
                    200 -> json.decodeFromString<List<ApiVersion>>(r.body).take(MAX_VERSIONS)
                        .let { if (it.isEmpty()) VersionsResult.NotFound else VersionsResult.Found(it) }
                    404 -> VersionsResult.NotFound
                    401 -> VersionsResult.Failed(ApiResult.Unauthorized)
                    else -> VersionsResult.Failed(ApiResult.Error("HTTP ${r.code}"))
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

    override suspend fun parse(fileName: String): ApiGuess? = withContext(Dispatchers.IO) {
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
            client.newCall(probe).execute().use { r -> if (r.code == 401) ConnCheck.BadToken else ConnCheck.Ok(version) }
        } catch (e: IOException) {
            ConnCheck.Offline
        } catch (e: SerializationException) {
            ConnCheck.Offline
        } catch (e: IllegalArgumentException) {
            ConnCheck.Offline
        }
    }
}
