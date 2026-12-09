package ro.cristiancasapu.karaoke.negative

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import ro.cristiancasapu.karaoke.lyrics.ApiLine
import ro.cristiancasapu.karaoke.lyrics.AtomicText
import ro.cristiancasapu.karaoke.lyrics.Lrc
import ro.cristiancasapu.karaoke.lyrics.LrcDoc
import ro.cristiancasapu.karaoke.lyrics.LrcLine
import java.io.File
import ro.cristiancasapu.karaoke.progress.ServerActivity
import java.io.IOException
import java.net.URLDecoder
import kotlin.math.roundToLong

enum class NegError { BAD_LINK, OFFLINE, UNAUTHORIZED, SERVER }

sealed interface NegStage {
    /** [activity]: what the server says it is doing (#58); null from a server that does not say. */
    data class Downloading(val percent: Int, val activity: ServerActivity? = null) : NegStage
    data class Separating(val percent: Int, val activity: ServerActivity? = null) : NegStage
    data object Saving : NegStage
    data class Done(val file: File) : NegStage
    data class Failed(val error: NegError, val message: String? = null) : NegStage
}

object Links {
    private val YT = Regex("""https?://(?:www\.|m\.|music\.)?(?:youtube\.com/(?:watch\?|shorts/|embed/|live/)|youtu\.be/)\S+""")

    /** The first YouTube / YouTube Music link in a shared text, or null. */
    fun youtube(text: String): String? = YT.find(text)?.value?.trimEnd('.', ',', '!', ')', '"')
}

@Serializable private data class Create(val query: String)
@Serializable private data class Err(val code: String = "", val message: String = "")
@Serializable private data class ErrWrap(val error: Err? = null)
@Serializable private data class Meta(val title: String = "", val artist: String? = null)
@Serializable private data class Inst(val status: String, val progress: Int = 0, val error: Err? = null, val activity: kotlinx.serialization.json.JsonElement? = null)

@Serializable
private data class JobLyrics(
    val synced: Boolean = false, val lines: List<ApiLine> = emptyList(), val text: String? = null,
    val source: kotlinx.serialization.json.JsonElement? = null, val ref: kotlinx.serialization.json.JsonElement? = null,
)

private fun kotlinx.serialization.json.JsonElement?.text(): String? =
    (this as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

@Serializable
private data class Job(
    val id: String,
    val status: String,
    val progress: Int = 0,
    val error: Err? = null,
    val meta: Meta? = null,
    val lyrics: JobLyrics? = null,
    val instrumental: Inst? = null,
    val activity: kotlinx.serialization.json.JsonElement? = null,
)

private class Stop(val stage: NegStage.Failed) : Exception()

/**
 * "Creează negativ": a YouTube / YouTube Music link → job on ringtone-api → negativ (vocals removed)
 * → `<dest>/<Artist> - <Titlu> (negativ).mp3`, with the job's lyrics saved next to it.
 */
class NegativeClient(
    private val baseUrl: String,
    private val token: String,
    private val client: OkHttpClient,
    private val pause: suspend (Long) -> Unit = { delay(it) },
    /** #57: lyrics were saved next to this audio file; they are the server's version [source] / [ref]. */
    private val onLyrics: (audio: File, source: String?, ref: String?) -> Unit = { _, _, _ -> },
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val JSON = "application/json".toMediaType()

    suspend fun create(text: String, dest: File, onStage: (NegStage) -> Unit): NegStage {
        val link = Links.youtube(text) ?: return NegStage.Failed(NegError.BAD_LINK)
        return try {
            withContext(Dispatchers.IO) { run(link, dest, onStage) }
        } catch (s: Stop) {
            s.stage
        } catch (e: IOException) {
            NegStage.Failed(NegError.OFFLINE)
        }
    }

    private suspend fun run(link: String, dest: File, onStage: (NegStage) -> Unit): NegStage {
        var job = call(post("/api/v1/jobs", json.encodeToString(Create.serializer(), Create(link))))
        var wait = 1_000L
        while (job.status != "done") {
            if (job.status == "failed") throw Stop(NegStage.Failed(NegError.SERVER, job.error?.message))
            onStage(NegStage.Downloading(job.progress, ServerActivity.from(job.activity)))
            pause(wait)
            wait = (wait * 3 / 2).coerceAtMost(5_000)
            job = call(get("/api/v1/jobs/${job.id}"))
        }
        job = call(post("/api/v1/jobs/${job.id}/instrumental", "{}"))
        wait = 3_000L
        while (job.instrumental?.status != "done") {
            val inst = job.instrumental
            if (inst == null || inst.status == "failed") throw Stop(NegStage.Failed(NegError.SERVER, inst?.error?.message))
            onStage(NegStage.Separating(inst.progress, ServerActivity.from(inst.activity)))
            pause(wait)
            wait = (wait * 3 / 2).coerceAtMost(15_000)
            job = call(get("/api/v1/jobs/${job.id}"))
        }
        onStage(NegStage.Saving)
        val file = download(job, dest)
        saveLyrics(job, file)
        // The song with the voice, for the player's switch (#42); without it the negative is still done.
        try {
            downloadOriginal(job, file)
        } catch (e: IOException) {
        } catch (e: Stop) {
        }
        // The files are on the device: the job is given back to the server (it would keep it a day otherwise).
        // Not waited for: a network that stalls now must not hold back a negative that is already saved.
        runCatching {
            client.newCall(Request.Builder().url(baseUrl + "/api/v1/jobs/${job.id}").delete().auth().build()).enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, e: IOException) = Unit
                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) = response.close()
            })
        }
        return NegStage.Done(file)
    }

    private fun get(path: String) = Request.Builder().url(baseUrl + path).auth().build()
    private fun post(path: String, body: String) = Request.Builder().url(baseUrl + path).post(body.toRequestBody(JSON)).auth().build()
    private fun Request.Builder.auth() = header("Authorization", "Bearer $token").header("Accept-Language", "ro")

    private fun check(r: Response) {
        if (r.code == 401) throw Stop(NegStage.Failed(NegError.UNAUTHORIZED))
        if (!r.isSuccessful) {
            val msg = runCatching { json.decodeFromString<ErrWrap>(r.body?.string().orEmpty()).error?.message }.getOrNull()
            throw Stop(NegStage.Failed(NegError.SERVER, msg ?: "HTTP ${r.code}"))
        }
    }

    private fun call(req: Request): Job = client.newCall(req).execute().use { r ->
        check(r)
        try {
            json.decodeFromString<Job>(r.body?.string().orEmpty())
        } catch (e: SerializationException) {
            throw Stop(NegStage.Failed(NegError.SERVER, "răspuns invalid"))
        } catch (e: IllegalArgumentException) {
            throw Stop(NegStage.Failed(NegError.SERVER, "răspuns invalid"))
        }
    }

    private fun download(job: Job, dest: File): File = client.newCall(get("/api/v1/jobs/${job.id}/instrumental")).execute().use { r ->
        check(r)
        val name = fileName(r.header("Content-Disposition")) ?: fallbackName(job)
        dest.mkdirs()
        val target = File(dest, name)
        val tmp = File(dest, ".$name.part")
        try {
            r.body!!.byteStream().use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
            target.delete()
            if (!tmp.renameTo(target)) throw IOException("nu pot salva $name")
        } finally {
            tmp.delete()
        }
        target
    }

    private fun downloadOriginal(job: Job, negative: File) = client.newCall(get("/api/v1/jobs/${job.id}/audio")).execute().use { r ->
        check(r)
        val target = Originals.prepare(negative)
        val tmp = File(target.parentFile, ".${target.name}.part")
        try {
            r.body!!.byteStream().use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
            target.delete()
            if (!tmp.renameTo(target)) throw IOException("nu pot salva originalul")
        } finally {
            tmp.delete()
        }
    }

    private fun fileName(cd: String?): String? {
        val enc = cd?.substringAfter("filename*=UTF-8''", "")?.substringBefore(';')?.takeIf { it.isNotBlank() } ?: return null
        return safe(URLDecoder.decode(enc.replace("+", "%2B"), "UTF-8"))
    }

    private fun fallbackName(job: Job): String {
        val m = job.meta
        val base = listOfNotNull(m?.artist, m?.title).joinToString(" - ").ifBlank { "negativ" }
        return safe("$base (negativ).mp3")
    }

    private fun safe(s: String) = s.replace(Regex("""[\\/:*?"<>|\u0000-\u001f]+"""), " ").trim().take(150)

    private fun saveLyrics(job: Job, audio: File) {
        val l = job.lyrics ?: return
        val base = audio.nameWithoutExtension
        if (l.synced && l.lines.isNotEmpty()) {
            val lines = l.lines.map { LrcLine((it.start * 1000).roundToLong(), it.text) }
            AtomicText.write(File(audio.parentFile, "$base.lrc"), Lrc.write(LrcDoc(lines)))
        } else {
            l.text?.trim('\n')?.takeIf { it.isNotBlank() }?.let { AtomicText.write(File(audio.parentFile, "$base.txt"), it) } ?: return
        }
        runCatching { onLyrics(audio, l.source.text(), l.ref.text()) }
    }
}
