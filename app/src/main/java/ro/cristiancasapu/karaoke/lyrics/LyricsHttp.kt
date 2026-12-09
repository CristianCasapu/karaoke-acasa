package ro.cristiancasapu.karaoke.lyrics

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * The client for ringtone-api's lyrics, meta and parse calls. The server's lyrics search (artist + title, title only,
 * web search, AI) stops at about 50 s, so the app waits 70 s: it never gives up while the server is still searching.
 */
object LyricsHttp {
    /** The install's id, set at the app's start; it goes with every request that carries the server's key. */
    @Volatile var installId: () -> String? = { null }

    fun client(): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val req = chain.request()
            // Only to our server (the requests with its key): a cover from a public site is told nothing.
            val id = if (req.header("Authorization") != null && req.header("X-Install-Id") == null) runCatching { installId() }.getOrNull() else null
            chain.proceed(if (id.isNullOrBlank()) req else req.newBuilder().header("X-Install-Id", id).build())
        }
        .connectTimeout(8, TimeUnit.SECONDS).readTimeout(70, TimeUnit.SECONDS).build()
}
