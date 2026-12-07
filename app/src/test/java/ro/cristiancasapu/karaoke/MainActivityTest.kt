package ro.cristiancasapu.karaoke

import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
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
}
