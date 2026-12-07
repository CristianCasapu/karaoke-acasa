package ro.cristiancasapu.karaoke.player

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import ro.cristiancasapu.karaoke.settings.Transpose

/**
 * The pitch of the song that plays (#41), decided in the playback service: on every change of song, the app's screen
 * open or not, and on every change of the steps. [set] gets the factor for the player.
 */
class PitchFollower(private val set: (Float) -> Unit) : Player.Listener {
    private var current: String? = null
    private var own: Map<String, Int> = emptyMap()
    private var general = 0

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        current = mediaItem?.mediaId?.takeIf { it.isNotEmpty() }
        apply()
    }

    fun prefsChanged(own: Map<String, Int>, general: Int) {
        this.own = own
        this.general = general
        apply()
    }

    private fun apply() = set(Transpose.pitch(Transpose.effective(current, own, general)))
}
