package ro.cristiancasapu.karaoke.contrib

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ro.cristiancasapu.karaoke.log.LogSetup
import ro.cristiancasapu.karaoke.lyrics.LyricsHttp
import ro.cristiancasapu.karaoke.lyrics.LyricsOrigins
import ro.cristiancasapu.karaoke.lyrics.Sidecar
import ro.cristiancasapu.karaoke.settings.Settings
import java.io.File
import java.util.concurrent.TimeUnit

/** Sends what waits in the [Outbox] (#57): only with a network, silently, a few small requests. */
class OutboxWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext
        val outbox = Outbox.of(app.filesDir)
        if (outbox.all().isEmpty()) return Result.success()
        val out = runCatching {
            val settings = Settings(app)
            val url = settings.current().apiUrl
            val token = settings.token()
            // Without a server set the entries wait like without a network, and grow old the same way.
            val api: ContribSender = if (url.isBlank() || token.isNullOrBlank()) NoServer else ContribApi(url, token, LogSetup.installId(app), LyricsHttp.client())
            OutboxSender.run(outbox, LyricsOrigins.of(app.filesDir), api, ::written, System.currentTimeMillis())
        }.getOrElse { return Result.retry() }
        return when {
            !out.retry -> Result.success()
            out.afterSec != null -> { Contrib.kick(app, out.afterSec); Result.success() }
            else -> Result.retry()
        }
    }

    private object NoServer : ContribSender {
        override suspend fun contribute(artist: String?, title: String, durationSec: Double?, rawTitle: String?, text: String): Sent = Sent.Later(null)
        override suspend fun report(artist: String?, title: String, source: String?, ref: String?, reason: String): Sent = Sent.Later(null)
    }

    /** The hand-written lyrics as they are on disk now: the song's .txt, unless something else took its place. */
    private fun written(path: String): String? = runCatching {
        val audio = File(path)
        val txt = Sidecar.txt(audio)
        if (Sidecar.lrc(audio).isFile || !txt.isFile || txt.length() > MAX_FILE) null else txt.readText()
    }.getOrNull()

    private companion object { const val MAX_FILE = 200_000L }
}

object Contrib {
    private const val WORK = "trimiteri"

    /** Starts (or starts again) the sending; safe to call from anywhere, any number of times. */
    fun kick(ctx: Context, delaySec: Long = 0) {
        runCatching {
            val req = OneTimeWorkRequestBuilder<OutboxWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .setInitialDelay(delaySec.coerceIn(0, 24 * 3600L), TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(ctx.applicationContext).enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, req)
        }
    }
}
