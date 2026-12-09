package ro.cristiancasapu.karaoke.ui

import android.app.Dialog
import android.view.ViewGroup
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The owner's phone, 2026-12-09: "Alege versurile" was pushed down (upright) or right (sideways) by the status bar and
 * the camera cutout, and its buttons went off the screen. The window now covers the whole screen, cutout included,
 * and its content keeps clear of the bars itself.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WholeScreenWindowTest {
    @Test
    fun theWindowCoversTheWholeScreenCutoutIncluded() {
        val d = Dialog(ApplicationProvider.getApplicationContext())
        val w = d.window!!
        WholeScreenWindow.apply(w)
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, w.attributes.width)
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, w.attributes.height)
        assertEquals(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS, w.attributes.layoutInDisplayCutoutMode)
    }
}
