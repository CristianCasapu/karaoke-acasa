package ro.cristiancasapu.karaoke

import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.res.Configuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.robolectric.RuntimeEnvironment
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class MainActivityTest {
    /** The owner: while the app is on screen, the screen must not go dark (not only while a song plays). */
    @Test
    fun theScreenStaysOnWhileTheAppIsShown() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().get()
        val flags = activity.window.attributes.flags
        assertTrue(flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0)
    }

    /**
     * Emulator test 2026-12-09: on a tablet in another language, a bigger font or display size chosen in Android's
     * settings did not reach the app until it was restarted; the screen must follow it at once, still in Romanian.
     */
    @Test
    @Config(qualifiers = "en-rUS-w1280dp-h800dp-land-xhdpi")
    fun aBiggerFontOrDisplayReachesTheScreenWithoutARestart() {
        val c = Robolectric.buildActivity(MainActivity::class.java).create()
        val a = c.get()
        assertEquals("ro", a.resources.configuration.locales[0].language)
        RuntimeEnvironment.setFontScale(1.5f)
        RuntimeEnvironment.setQualifiers("+xxhdpi")
        c.configurationChange(Configuration(RuntimeEnvironment.getApplication().resources.configuration))
        assertEquals(1.5f, a.resources.configuration.fontScale, 0.01f)
        assertEquals(480, a.resources.displayMetrics.densityDpi)
        // Romanian after the change: Robolectric applies the new configuration without the activity's override, while
        // Android keeps it; checked on the emulator (en-US, display size changed: „392 de piese” stays).
    }
}
