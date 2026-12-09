package ro.cristiancasapu.karaoke.settings

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.player.PlayMode

/** Review 2026-12-09: two quick taps on a player button count twice: each one starts from what is stored. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SettingsTogglesTest {
    @Test
    fun eachTapStartsFromTheStoredValue() = runBlocking {
        val s = Settings(ApplicationProvider.getApplicationContext())
        s.setAutoPlay(false)
        s.setPlayMode(PlayMode.NEXT)
        s.toggleAutoPlay(); s.toggleAutoPlay(); s.toggleAutoPlay()
        s.nextPlayMode(); s.nextPlayMode()
        val p = s.prefs.first()
        assertEquals(true, p.autoPlay)
        assertEquals(PlayMode.SHUFFLE, p.playMode)
    }
}
