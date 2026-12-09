package ro.cristiancasapu.karaoke.settings

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.player.PlayerButton

/** Owner, 2026-12-09: the chosen folders as a whole, the last folder of the library, the player's hidden buttons. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SettingsFoldersTest {
    @Test
    fun rootsLastDirAndButtonsAreStored() = runBlocking {
        val s = Settings(ApplicationProvider.getApplicationContext())
        val fresh = s.prefs.first()
        assertTrue(fresh.hiddenButtons.isEmpty())
        assertNull(fresh.lastDir)
        s.setMusicRoots(listOf("/s/Music", "/s/Karaoke"))
        s.setLastDir("/s/Music/Lumenar")
        s.setButtonShown(PlayerButton.BACK10, false)
        s.setButtonShown(PlayerButton.VOLUME, false)
        s.setButtonShown(PlayerButton.BACK10, true)
        val p = s.prefs.first()
        assertEquals(listOf("/s/Music", "/s/Karaoke"), p.musicRoots)
        assertEquals("/s/Music/Lumenar", p.lastDir)
        assertEquals(setOf(PlayerButton.VOLUME), p.hiddenButtons)
        s.setLastDir(null)
        assertNull(s.prefs.first().lastDir)
    }
}
