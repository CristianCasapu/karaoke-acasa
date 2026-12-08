package ro.cristiancasapu.karaoke.settings

import org.junit.Assert.assertFalse
import org.junit.Test

/** Owner, 2026-12-08: karaoke mode and auto-play are both off until the owner turns them on. */
class SettingsPlaybackTest {
    @Test
    fun bothAreOffByDefault() {
        assertFalse(Prefs().autoPlay)
        assertFalse(Prefs().karaoke)
    }
}
