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
        var out: Outcome
        do {
            // Something queued while this runs is picked up by another pass, not by cancelling a request on its way.
            Contrib.dirty.set(false)
            if (outbox.all().isEmpty()) return Result.success()
            out = try {
                val settings = Settings(app)
                val url = settings.current().apiUrl
                val token = settings.token()
                // Without a server set the entries wait like without a network, and grow old the same way.
                val api: ContribSender = if (url.isBlank() || token.isNullOrBlank()) NoServer else ContribApi(url, token, LogSetup.installId(app), LyricsHttp.client())
                OutboxSender.run(outbox, LyricsOrigins.of(app.filesDir), api, Contrib::writtenText, System.currentTimeMillis())
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Trouble that is not the server's: the entries still grow old, and the retries have an end.
                runCatching { OutboxSender.expire(outbox, System.currentTimeMillis()) }
                return if (runAttemptCount >= MAX_ATTEMPTS) Result.failure() else Result.retry()
            }
            // 403: nothing more goes to this server until the app starts again.
            if (out.blocked) { Contrib.blocked.set(true); return Result.success() }
        } while (!out.retry && Contrib.dirty.get())
        return when {
            !out.retry -> Result.success()
            out.afterSec != null -> { Contrib.later(app, out.afterSec); Result.success() }
            else -> Result.retry()
        }
    }

    private companion object { const val MAX_ATTEMPTS = 12 }

    private object NoServer : ContribSender {
        override suspend fun contribute(artist: String?, title: String, durationSec: Double?, rawTitle: String?, text: String): Sent = Sent.Later(null)
        override suspend fun report(artist: String?, title: String, source: String?, ref: String?, reason: String): Sent = Sent.Later(null)
    }

}

object Contrib {
    private const val WORK = "trimiteri"
    private const val MAX_FILE = 200_000L

    /** The hand-written lyrics as they are on disk now: the song's .txt, unless something else took its place. */
    fun writtenText(path: String): String? = runCatching {
        val audio = File(path)
        val txt = Sidecar.txt(audio)
        if (Sidecar.lrc(audio).isFile || !txt.isFile || txt.length() > MAX_FILE) null else txt.readText()
    }.getOrNull()


    /** Set when something is queued while the worker runs: it makes one more pass. */
    internal val dirty = java.util.concurrent.atomic.AtomicBoolean(false)
    /** Set by a 403, until the process ends. */
    internal val blocked = java.util.concurrent.atomic.AtomicBoolean(false)

    /** Starts the sending; safe to call from anywhere off the main thread, any number of times. */
    fun kick(ctx: Context) {
        if (blocked.get()) return
        runCatching {
            val wm = WorkManager.getInstance(ctx.applicationContext)
            val running = wm.getWorkInfosForUniqueWork(WORK).get(2, TimeUnit.SECONDS).any { it.state == androidx.work.WorkInfo.State.RUNNING }
            if (running) dirty.set(true) else enqueue(ctx, 0)
        }.onFailure { runCatching { enqueue(ctx, 0) } }
    }

    /** The server asked to be left alone for [delaySec]. */
    internal fun later(ctx: Context, delaySec: Long) { runCatching { enqueue(ctx, delaySec) } }

    private fun enqueue(ctx: Context, delaySec: Long) {
        val req = OneTimeWorkRequestBuilder<OutboxWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .setInitialDelay(delaySec.coerceIn(0, 24 * 3600L), TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(ctx.applicationContext).enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, req)
    }
}
