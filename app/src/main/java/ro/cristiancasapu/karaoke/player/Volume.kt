package ro.cristiancasapu.karaoke.player

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** The phone's music volume, in the device's own notches (0..max). */
data class VolumeLevel(val level: Int, val max: Int)

/**
 * The device's music volume (the same one the side buttons change), so "louder" really gets louder:
 * the player's own gain can only turn the sound down.
 */
class Volume(ctx: Context) {
    private val app = ctx.applicationContext
    private val am = app.getSystemService(AudioManager::class.java)

    fun read() = VolumeLevel(am.getStreamVolume(STREAM), am.getStreamMaxVolume(STREAM))

    /** No system panel: the app's bar shows the level. */
    fun set(level: Int) {
        runCatching { am.setStreamVolume(STREAM, level.coerceIn(0, am.getStreamMaxVolume(STREAM)), 0) }
    }

    fun step(by: Int) = set(read().level + by)

    /** The level now and after every change, including the side buttons. */
    fun changes(): Flow<VolumeLevel> = callbackFlow {
        trySend(read())
        val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { trySend(read()) }
        }
        app.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, obs)
        awaitClose { app.contentResolver.unregisterContentObserver(obs) }
    }.distinctUntilChanged()

    private companion object { const val STREAM = AudioManager.STREAM_MUSIC }
}
