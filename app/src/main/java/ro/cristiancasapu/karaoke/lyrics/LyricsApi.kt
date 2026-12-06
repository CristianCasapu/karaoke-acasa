package ro.cristiancasapu.karaoke.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** `GET /api/v1/lyrics` of ringtone-api (contract: ringtone-api/docs/API.md). Field names match the JSON. */
@Suppress("PropertyName")
@Serializable
data class ApiLyrics(
    val source: String,
    val synced: Boolean,
    val lines: List<ApiLine> = emptyList(),
    val text: String? = null,
    val url: String? = null,
    val diacritics_restored: Boolean = false,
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

sealed interface ConnCheck {
    data class Ok(val version: String) : ConnCheck
    data object BadToken : ConnCheck
    data object Offline : ConnCheck
}

@Serializable
private data class Health(val version: String = "?")

fun interface LyricsFetcher {
    suspend fun fetch(artist: String?, title: String, durationSec: Double?): ApiResult
}

class LyricsApi(private val baseUrl: String, private val token: String, private val client: OkHttpClient) : LyricsFetcher {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun fetch(artist: String?, title: String, durationSec: Double?): ApiResult = withContext(Dispatchers.IO) {
        val url = "$baseUrl/api/v1/lyrics".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("title", title)
            ?.apply { if (!artist.isNullOrBlank()) addQueryParameter("artist", artist) }
            ?.apply { if (durationSec != null && durationSec > 0) addQueryParameter("duration", durationSec.toString()) }
            ?.build() ?: return@withContext ApiResult.Error("adresă invalidă")
        val req = Request.Builder().url(url).header("Authorization", "Bearer $token").build()
        try {
            client.newCall(req).execute().use { r ->
                when (r.code) {
                    200 -> ApiResult.Found(json.decodeFromString<ApiLyrics>(r.body?.string().orEmpty()))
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
