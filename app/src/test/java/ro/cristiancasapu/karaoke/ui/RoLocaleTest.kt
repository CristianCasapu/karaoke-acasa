package ro.cristiancasapu.karaoke.ui

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.KaraokeApp

/** Emulator test 2026-12-07: a tablet in English counted „3 de piese”; the app's contexts use Romanian (checked on the emulator, en-US). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS-w1280dp-h800dp-land-night")
class RoLocaleTest {
    private val app: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun configKeepsEverythingButTheLanguage() {
        val en = app.resources.configuration
        val ro = RoLocale.config(en)
        assertEquals("ro", ro.locales.toLanguageTags())
        assertEquals(en.screenWidthDp, ro.screenWidthDp)
        assertEquals(en.orientation, ro.orientation)
        assertEquals(Configuration.UI_MODE_NIGHT_YES, ro.uiMode and Configuration.UI_MODE_NIGHT_MASK)
        assertEquals("en-US", en.locales.toLanguageTags())
    }

    @Test
    fun theAppRegistersTheRomanianApplication() {
        assertTrue(app.javaClass.name, app is KaraokeApp)
    }
}
