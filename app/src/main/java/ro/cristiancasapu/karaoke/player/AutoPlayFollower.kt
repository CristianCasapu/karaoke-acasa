package ro.cristiancasapu.karaoke.player

import androidx.media3.common.MediaItem
import androidx.media3.common.Player

/**
 * "Redare automată" (owner, 2026-12-08), decided in the playback service so it holds with the app closed, from the
 * notification and from a headset. Off: the player stops at the end of every song, the song asked by "La finalul
 * piesei" is loaded and waits for Play; a jump to another song (next, previous) waits too. On: nothing is touched.
 * Opening a song is the caller's part (see [PlayerConnection.play]).
 */
class AutoPlayFollower(private val ops: Ops) : Player.Listener {
    /** What the follower needs from the player; small, so the rule is tested without one. */
    interface Ops {
        fun pauseAtEnd(on: Boolean)
        fun repeatOne(): Boolean
        fun hasNext(): Boolean
        fun toNext()
        fun toStart()
        fun pause()
    }

    private var autoPlay = true

    fun prefChanged(autoPlay: Boolean) {
        this.autoPlay = autoPlay
        ops.pauseAtEnd(!autoPlay)
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (autoPlay || playWhenReady || reason != Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) return
        // The song ended and the player paused on its last moment: load what comes next, at its start.
        if (!ops.repeatOne() && ops.hasNext()) ops.toNext() else ops.toStart()
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (!autoPlay && reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) ops.pause()
    }
}
