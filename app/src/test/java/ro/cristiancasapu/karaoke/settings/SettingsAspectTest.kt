package ro.cristiancasapu.karaoke.settings

import org.junit.Assert.assertEquals
import org.junit.Test
import ro.cristiancasapu.karaoke.ui.theme.UiStep

class SettingsAspectTest {
    @Test
    fun defaultsAreSmallAnd60() {
        assertEquals(UiStep.SMALL, Prefs().uiSize)
        assertEquals(60, Prefs().lyricsShare)
        assertEquals(UiStep.SMALL, UiStep.parse(null))
        assertEquals(UiStep.LARGE, UiStep.parse("LARGE"))
        assertEquals(UiStep.SMALL, UiStep.parse("nonsense"))
    }

    @Test
    fun shareIsClampedTo50to80InStepsOf5() {
        assertEquals(50, lyricsShareClamp(47))
        assertEquals(80, lyricsShareClamp(83))
        assertEquals(60, lyricsShareClamp(62))
        assertEquals(65, lyricsShareClamp(63))
    }
}
