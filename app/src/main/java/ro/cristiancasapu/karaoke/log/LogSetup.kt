package ro.cristiancasapu.karaoke.log

import android.content.Context
import android.os.Build
import okhttp3.OkHttpClient
import ro.cristiancasapu.karaoke.BuildConfig
import ro.cristiancasapu.karaoke.settings.Settings
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/** The app log's start, from the screen or from background work (the cleanup runs with the app closed too). */
object LogSetup {
    private val http by lazy {
        OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
    }

    /** The id made at the first start; it names this install on the server, not the phone. */
    fun installId(ctx: Context): String {
        val f = File(ctx.filesDir, "log/install_id")
        return runCatching { f.readText().trim() }.getOrNull()?.takeIf { it.isNotEmpty() }
            ?: UUID.randomUUID().toString().also { runCatching { f.parentFile?.mkdirs(); f.writeText(it) } }
    }

    fun device(ctx: Context) = Device(Build.MODEL ?: "", Build.VERSION.RELEASE ?: "", BuildConfig.VERSION_NAME, installId(ctx))

    /** Starts the log once; later calls do nothing. */
    @Synchronized fun ensure(ctx: Context) {
        val app = ctx.applicationContext
        ro.cristiancasapu.karaoke.lyrics.LyricsHttp.installId = { installId(app) }
        if (AppLog.ready) return
        val settings = Settings(app)
        AppLog.init(app) { events ->
            val p = settings.current()
            val token = settings.token()
            if (p.apiUrl.isBlank() || token.isNullOrBlank()) false
            else TelemetryApi(p.apiUrl, token, http).send(device(app), events)
        }
        AppLog.crashHandler()
    }

    /** The device's profile on the server, once per app version (see [DeviceProfiles.ensure]). */
    suspend fun registerDevice(ctx: Context): Boolean {
        val app = ctx.applicationContext
        val settings = Settings(app)
        return DeviceProfiles.ensure(app) { profile ->
            val p = settings.current()
            val token = settings.token()
            if (p.apiUrl.isBlank() || token.isNullOrBlank()) false
            else TelemetryApi(p.apiUrl, token, http).register(profile).also { ok ->
                AppLog.i("app", if (ok) "profil trimis" else "profil netrimis", mapOf("install_id" to profile.install_id))
            }
        }
    }
}
