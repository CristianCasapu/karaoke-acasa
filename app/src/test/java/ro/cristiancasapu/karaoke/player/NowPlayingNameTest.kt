package ro.cristiancasapu.karaoke.player

import org.junit.Assert.assertEquals
import org.junit.Test
import ro.cristiancasapu.karaoke.library.Track
import java.io.File

/** Emulator test 2026-12-08: names corrected while the song plays show in the player at once. */
class NowPlayingNameTest {
    private val now = NowPlaying("/m/Lumenar - Zefirul.mp3", "Zefirul", "Lumenar", true, 1000)

    @Test
    fun theLibraryNamesWin() {
        val t = Track(File("/m/Lumenar - Zefirul.mp3"), "Valea lină", "Holograf", 1000, 0)
        assertEquals("Valea lină" to "Holograf", now.named(t).let { it.title to it.artist })
    }

    @Test
    fun withoutATrackNothingChanges() {
        assertEquals(now, now.named(null))
    }
}
