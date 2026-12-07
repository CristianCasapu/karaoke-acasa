package ro.cristiancasapu.karaoke.library.cleanup

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import ro.cristiancasapu.karaoke.log.LogSetup
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.log.AppLog
import java.util.concurrent.atomic.AtomicReference

/** One cleanup batch: the plan (rules, tags, AI, providers), then the renames, with a progress notification. */
class CleanupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    private data class Progress(val phase: String, val done: Int, val total: Int, val what: String)

    private val now = AtomicReference(Progress("", 0, 0, ""))

    override suspend fun doWork(): Result = coroutineScope {
        val ctx = applicationContext
        val id = inputData.getString("id") ?: return@coroutineScope Result.failure()
        val manual = inputData.getBoolean("manual", true)
        LogSetup.ensure(ctx) // also when WorkManager runs the batch without the app on screen
        val d = Cleanup.deps(ctx)
        if (d == null) {
            AppLog.w("cleanup", "fără server sau token", mapOf("id" to id))
            return@coroutineScope Result.failure(workDataOf("id" to id, "error" to "server"))
        }
        val tracks = Cleanup.readQueue(ctx, id) ?: return@coroutineScope Result.failure(workDataOf("id" to id))
        AppLog.i("cleanup", "pornire", mapOf("id" to id, "manual" to manual, "files" to tracks.size))
        runCatching { setForeground(foregroundInfo()) }
        val ticker = launch {
            while (isActive) {
                push()
                delay(700)
            }
        }
        val planning = ctx.getString(R.string.cleanup_phase_plan)
        val renaming = ctx.getString(R.string.cleanup_phase_run)
        val report = try {
            val items = d.planner.plan(tracks, d.infos(), d.marks()) { done, total, what -> now.set(Progress(planning, done, total, what)) }
            d.runner.run(id, items, manual) { done, total, what -> now.set(Progress(renaming, done, total, what)) }
        } catch (e: CancellationException) {
            // "Oprește" (the app or the notification): the batch ends; a stop by the system resumes later.
            if (Cleanup.stopRequested(ctx)) {
                withContext(NonCancellable) {
                    Cleanup.closeStopped(ctx, id, d.runner.partial)
                    AppLog.i("cleanup", "oprită", mapOf("id" to id, "renamed" to d.runner.partial?.renamed))
                    AppLog.flush()
                }
            }
            throw e
        } finally {
            ticker.cancel()
        }
        Cleanup.saveReport(ctx, id, report)
        Cleanup.seen(ctx).add(report.lines.mapNotNull { l -> l.to?.let { to -> tracks.firstOrNull { it.file.name == l.from }?.file?.resolveSibling(to)?.path } })
        Cleanup.queueFile(ctx, id).delete()
        if (manual) Cleanup.markFirstDone(ctx)
        AppLog.i("cleanup", "gata", mapOf("id" to id, "renamed" to report.renamed, "unsure" to report.unsure,
            "unchanged" to report.unchanged, "tagFailures" to report.tagFailures, "deferred" to report.deferred))
        for (l in report.lines) AppLog.d("cleanup", l.status.name, mapOf("from" to l.from, "to" to l.to, "reason" to l.reason))
        AppLog.flush()
        if (!Cleanup.visible) notifyResult(report)
        Result.success(workDataOf("id" to id, "renamed" to report.renamed, "unsure" to report.unsure,
            "unchanged" to report.unchanged, "tagFailures" to report.tagFailures, "deferred" to report.deferred))
    }

    private suspend fun push() {
        val p = now.get()
        runCatching { setProgress(workDataOf("phase" to p.phase, "done" to p.done, "total" to p.total, "what" to p.what)) }
        runCatching { setForeground(foregroundInfo()) }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = foregroundInfo()

    private fun foregroundInfo(): ForegroundInfo {
        val n = progressNotification(now.get())
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ForegroundInfo(NOTIFY_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(NOTIFY_ID, n)
    }

    private fun channel(): String {
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, applicationContext.getString(R.string.cleanup_channel), NotificationManager.IMPORTANCE_LOW))
        }
        return CHANNEL
    }

    private fun progressNotification(p: Progress): Notification {
        val ctx = applicationContext
        val text = if (p.total > 0) ctx.getString(R.string.cleanup_progress, p.phase, p.done, p.total, p.what) else ctx.getString(R.string.cleanup_starting)
        return NotificationCompat.Builder(ctx, channel())
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(ctx.getString(R.string.cleanup_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setProgress(p.total, p.done, p.total == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, ctx.getString(R.string.cleanup_stop), PendingIntent.getBroadcast(
                ctx, 0, Intent(ctx, CleanupStopReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ))
            .build()
    }

    private fun notifyResult(r: Report) {
        val ctx = applicationContext
        val n = NotificationCompat.Builder(ctx, channel())
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(ctx.getString(R.string.cleanup_title))
            .setContentText(summary(ctx, r))
            .setContentIntent(ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.let {
                android.app.PendingIntent.getActivity(ctx, 0, it, android.app.PendingIntent.FLAG_IMMUTABLE)
            })
            .setAutoCancel(true)
            .build()
        runCatching { ctx.getSystemService(NotificationManager::class.java).notify(RESULT_ID, n) }
    }

    companion object {
        private const val CHANNEL = "curatenie"
        private const val NOTIFY_ID = 4101
        private const val RESULT_ID = 4102

        /** "Am redenumit 372 · 21 nesigure · 7 neschimbate" (spec 5.9). */
        fun summary(ctx: Context, r: Report): String = buildString {
            append(ctx.getString(R.string.cleanup_summary, r.renamed, ctx.resources.getQuantityString(R.plurals.unsure_n, r.unsure, r.unsure), ctx.resources.getQuantityString(R.plurals.unchanged_n, r.unchanged, r.unchanged)))
            if (r.tagFailures > 0) append(ctx.getString(R.string.cleanup_summary_tags, r.tagFailures))
            if (r.deferred > 0) append(ctx.getString(R.string.cleanup_summary_deferred, ctx.resources.getQuantityString(R.plurals.deferred_n, r.deferred, r.deferred)))
        }
    }
}

/** "Oprește" in the progress notification: the same stop as in the app (the batch ends, it does not resume). */
class CleanupStopReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) = Cleanup.cancel(ctx)
}
