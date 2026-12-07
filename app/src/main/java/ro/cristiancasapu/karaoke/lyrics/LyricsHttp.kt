package ro.cristiancasapu.karaoke.lyrics

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * The client for ringtone-api's lyrics, meta and parse calls. The server's lyrics search (artist + title, title only,
 * Brave, AI) stops at 55 s, so the app waits 70 s: it never gives up while the server is still searching.
 */
object LyricsHttp {
    fun client(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS).readTimeout(70, TimeUnit.SECONDS).build()
}
