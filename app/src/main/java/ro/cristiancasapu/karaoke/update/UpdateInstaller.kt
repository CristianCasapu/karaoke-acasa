package ro.cristiancasapu.karaoke.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/** Installs a downloaded APK through a PackageInstaller session; Android always asks the user to confirm. */
object UpdateInstaller {
    fun canInstall(ctx: Context) = ctx.packageManager.canRequestPackageInstalls()

    fun permissionIntent(ctx: Context) =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName))

    /** Copies the APK into an install session off the main thread; a failure is reported through [InstallEvents]. */
    suspend fun install(ctx: Context, apk: File) = withContext(Dispatchers.IO) {
        InstallEvents.state.value = InstallEvents.State.Installing
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        var id = -1
        try {
            id = installer.createSession(params)
            commit(ctx, installer, id, apk)
        } catch (e: Exception) {
            if (id >= 0) runCatching { installer.abandonSession(id) }
            InstallEvents.state.value = InstallEvents.State.Failed
        }
    }

    private fun commit(ctx: Context, installer: PackageInstaller, id: Int, apk: File) {
        installer.openSession(id).use { s ->
            s.openWrite("karaoke-acasa.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                s.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            val pi = PendingIntent.getBroadcast(ctx, id, Intent(ctx, InstallReceiver::class.java), flags)
            s.commit(pi.intentSender)
        }
    }
}

object InstallEvents {
    enum class State { Idle, Installing, Failed }
    val state = MutableStateFlow(State.Idle)
}

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when {
            status == PackageInstaller.STATUS_SUCCESS -> InstallEvents.state.value = InstallEvents.State.Idle
            status == PackageInstaller.STATUS_FAILURE_ABORTED -> InstallEvents.state.value = InstallEvents.State.Idle
            status != PackageInstaller.STATUS_PENDING_USER_ACTION -> InstallEvents.state.value = InstallEvents.State.Failed
        }
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            else intent.getParcelableExtra(Intent.EXTRA_INTENT)
            confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let(context::startActivity)
        }
    }
}
