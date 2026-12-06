package ro.cristiancasapu.karaoke.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

data class Release(val version: String, val apkUrl: String, val size: Long, val notes: String?)

object Version {
    private val RE = Regex("""^v?(\d+)\.(\d+)\.(\d+)(-[0-9A-Za-z.]+)?$""")

    private fun parse(s: String): Pair<List<Int>, Boolean>? {
        val m = RE.matchEntire(s.trim()) ?: return null
        return listOf(m.groupValues[1], m.groupValues[2], m.groupValues[3]).map { it.toInt() } to m.groupValues[4].isNotEmpty()
    }

    /** SemVer: true when [remote] is a later release than [local]; a pre-release (0.1.0-dev) is older than 0.1.0. */
    fun isNewer(remote: String, local: String): Boolean {
        val (r, rPre) = parse(remote) ?: return false
        val (l, lPre) = parse(local) ?: return true
        for (i in 0..2) if (r[i] != l[i]) return r[i] > l[i]
        return lPre && !rPre
    }
}

object UpdatePolicy {
    // Checked each time the app is opened (owner, 2026-12-06); 10 minutes keep GitHub's limit of 60 requests/hour far away.
    const val EVERY_MS = 10 * 60_000L

    /** At most once every 10 minutes; a clock that went back counts as due. */
    fun due(now: Long, last: Long) = now - last >= EVERY_MS || now < last
}

@Serializable
private data class GhAsset(val name: String, @SerialName("browser_download_url") val url: String, val size: Long = 0)

@Serializable
private data class GhRelease(@SerialName("tag_name") val tag: String, val body: String? = null, val assets: List<GhAsset> = emptyList())

class UpdateChecker(
    private val client: OkHttpClient,
    private val apiBase: String = "https://api.github.com",
    private val repo: String = "CristianCasapu/karaoke-acasa",
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$apiBase/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json").build()
        try {
            client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@withContext null
                val rel = json.decodeFromString<GhRelease>(r.body?.string().orEmpty())
                val apk = rel.assets.firstOrNull { it.name.endsWith(".apk") } ?: return@withContext null
                Release(rel.tag.removePrefix("v"), apk.url, apk.size, rel.body)
            }
        } catch (e: IOException) {
            null
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }
}

class Downloader(private val client: OkHttpClient) {
    /** Downloads to [target]; returns null (and leaves nothing behind) on error or when the size is not [size]. */
    suspend fun fetch(url: String, size: Long, target: File, progress: (Int) -> Unit): File? = withContext(Dispatchers.IO) {
        val tmp = File(target.parentFile, target.name + ".part")
        try {
            target.parentFile?.mkdirs()
            client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (!r.isSuccessful) return@withContext null
                val body = r.body ?: return@withContext null
                var done = 0L
                tmp.outputStream().use { out ->
                    body.byteStream().use { inp ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = inp.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (size > 0) progress((done * 100 / size).toInt().coerceAtMost(100))
                        }
                    }
                }
                if (size > 0 && done != size) return@withContext null
            }
            target.delete()
            if (!tmp.renameTo(target)) return@withContext null
            target
        } catch (e: IOException) {
            null
        } finally {
            tmp.delete()
        }
    }
}
