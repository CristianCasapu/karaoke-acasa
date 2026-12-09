package ro.cristiancasapu.karaoke.player

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Owner, 2026-12-08: with auto-play off, no song starts by itself: not the one opened, not the next one at the end
 * of a song, not after "next" or "previous". The rule lives in the playback service, so it holds with the app closed.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AutoPlayFollowerTest {
    private val calls = mutableListOf<String>()
    private var repeatOne = false
    private var hasNext = true
    private val f = AutoPlayFollower(object : AutoPlayFollower.Ops {
        override fun pauseAtEnd(on: Boolean) { calls += "pauseAtEnd=$on" }
        override fun repeatOne() = repeatOne
        override fun hasNext() = hasNext
        override fun toNext() { calls += "toNext" }
        override fun toStart() { calls += "toStart" }
        override fun pause() { calls += "pause" }
    })
    private val song = MediaItem.Builder().setMediaId("/m/a.mp3").build()
    private fun off() { f.prefChanged(false); calls.clear() }
    private fun ended() = f.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM)

    @Test
    fun offMeansPauseAtTheEndOfEverySong() {
        f.prefChanged(false)
        f.prefChanged(true)
        assertEquals(listOf("pauseAtEnd=true", "pauseAtEnd=false"), calls)
    }

    @Test
    fun atTheEndTheNextSongWaits() {
        off()
        ended()
        assertEquals(listOf("toNext"), calls)
    }

    @Test
    fun repeatOneGoesBackToTheStart() {
        off()
        repeatOne = true
        ended()
        assertEquals(listOf("toStart"), calls)
    }

    @Test
    fun theLastSongGoesBackToTheStart() {
        off()
        hasNext = false
        ended()
        assertEquals(listOf("toStart"), calls)
    }

    @Test
    fun aJumpToAnotherSongWaits() {
        off()
        f.onMediaItemTransition(song, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
        f.onMediaItemTransition(song, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        assertEquals(emptyList<String>(), calls)
        f.onMediaItemTransition(song, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
        assertEquals(listOf("pause"), calls)
    }

    @Test
    fun aPauseByTheOwnerIsNotTheEnd() {
        off()
        f.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        f.onPlayWhenReadyChanged(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun onChangesNothing() {
        f.prefChanged(true)
        calls.clear()
        ended()
        f.onMediaItemTransition(song, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
        assertEquals(emptyList<String>(), calls)
    }

    /**
     * Review 2026-12-08: "Ascultă" on the "alege numele" window is a Play button, not a song being opened: it plays
     * at once, whatever "Redare automată" says.
     */
    @Test
    fun anExplicitPlayButtonPlaysAtOnce() {
        org.junit.Assert.assertFalse(PlayerConnection.playsAtOnce(autoPlay = false, asked = false))
        org.junit.Assert.assertTrue(PlayerConnection.playsAtOnce(autoPlay = false, asked = true))
        org.junit.Assert.assertTrue(PlayerConnection.playsAtOnce(autoPlay = true, asked = false))
    }

    /**
     * Owner, 2026-12-09: "Doar asta" no longer queues a single song (so "next" and "previous" stay active); the player
     * stops at the end of the song and stays on it, at its start, whatever "Redare automată" says.
     */
    @Test
    fun onlyThisSongStopsAndStaysOnIt() {
        for (auto in listOf(true, false)) {
            calls.clear()
            f.prefChanged(auto, onlyCurrent = true)
            assertEquals(listOf("pauseAtEnd=true"), calls)
            calls.clear()
            ended()
            assertEquals("$auto", listOf("toStart"), calls)
        }
        calls.clear()
        f.prefChanged(true, onlyCurrent = false)
        assertEquals(listOf("pauseAtEnd=false"), calls)
    }
}
