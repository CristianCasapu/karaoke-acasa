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
}
