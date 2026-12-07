package ro.cristiancasapu.karaoke.player

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.settings.Transpose

/**
 * Review #41 I1/I2: the playback service picks the pitch of every song itself, so a song that starts while the app
 * is closed gets its own step, and reopening the app never forces another one.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PitchFollowerTest {
    private val set = mutableListOf<Float>()
    private val f = PitchFollower { set += it }
    private fun song(p: String) = MediaItem.Builder().setMediaId(p).build()

    @Test
    fun theNextSongTakesItsOwnStep() {
        f.prefsChanged(mapOf("/m/a.mp3" to 3), 0)
        f.onMediaItemTransition(song("/m/a.mp3"), Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
        f.onMediaItemTransition(song("/m/b.mp3"), Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        assertEquals(Transpose.pitch(3), set[set.size - 2])
        assertEquals(1f, set.last())
    }

    @Test
    fun aSongWithoutItsOwnStepTakesTheGeneralOne() {
        f.onMediaItemTransition(song("/m/b.mp3"), Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        f.prefsChanged(emptyMap(), -2)
        assertEquals(Transpose.pitch(-2), set.last())
    }

    @Test
    fun aChangedStepAppliesToTheSongThatPlays() {
        f.onMediaItemTransition(song("/m/a.mp3"), Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
        f.prefsChanged(mapOf("/m/a.mp3" to -1), 0)
        assertEquals(Transpose.pitch(-1), set.last())
    }
}
