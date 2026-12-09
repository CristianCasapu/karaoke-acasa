package ro.cristiancasapu.karaoke.player

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/** Background playback with notification and lock-screen controls; pauses when headphones are unplugged. */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val scope = kotlinx.coroutines.MainScope()

    override fun attachBaseContext(base: android.content.Context) = super.attachBaseContext(ro.cristiancasapu.karaoke.ui.RoLocale.wrap(base))

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
        session = MediaSession.Builder(this, player).setSessionActivity(NotificationTap.pending(this)).build()
        // The pitch of each song is decided here, so it follows the queue with the app closed (review #41 I1/I2).
        val pitch = PitchFollower { f -> if (player.playbackParameters.pitch != f) player.playbackParameters = PlaybackParameters(1f, f) }
        player.addListener(pitch)
        scope.launch {
            ro.cristiancasapu.karaoke.settings.Settings(applicationContext).prefs
                .map { it.transpose to it.transposeGeneral }.distinctUntilChanged()
                .catch { }
                .collect { (own, general) -> pitch.prefsChanged(own, general) }
        }
        // "Redare automată" follows the queue the same way: off, every new song waits for Play (owner, 2026-12-08).
        val autoPlay = AutoPlayFollower(object : AutoPlayFollower.Ops {
            override fun pauseAtEnd(on: Boolean) { if (player.pauseAtEndOfMediaItems != on) player.pauseAtEndOfMediaItems = on }
            override fun repeatOne() = player.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE
            override fun hasNext() = player.hasNextMediaItem()
            override fun toNext() = player.seekToNextMediaItem()
            override fun toStart() = player.seekTo(0)
            override fun pause() = player.pause()
        })
        // Off until the stored choice is read: the default, and the careful side (nothing starts by itself).
        autoPlay.prefChanged(false)
        player.addListener(autoPlay)
        scope.launch {
            ro.cristiancasapu.karaoke.settings.Settings(applicationContext).prefs
                .map { it.autoPlay to (it.playMode == PlayMode.CURRENT_ONLY) }.distinctUntilChanged()
                .catch { }
                .collect { (on, onlyCurrent) -> autoPlay.prefChanged(on, onlyCurrent) }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}
