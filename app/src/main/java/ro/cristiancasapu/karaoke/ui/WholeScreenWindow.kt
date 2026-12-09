package ro.cristiancasapu.karaoke.ui

import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * A dialog that takes the whole screen, like the app itself (owner's phone, 2026-12-09): it covers the bars and the
 * camera cutout and hides the bars as [ro.cristiancasapu.karaoke.MainActivity] does, so nothing pushes it down or
 * aside; its content keeps clear of the bars with `WindowInsets.safeDrawing`.
 */
object WholeScreenWindow {
    fun apply(w: Window) {
        WindowCompat.setDecorFitsSystemWindows(w, false)
        WindowCompat.getInsetsController(w, w.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        // Last, so nothing above resets them.
        w.attributes = w.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            width = ViewGroup.LayoutParams.MATCH_PARENT
            height = ViewGroup.LayoutParams.MATCH_PARENT
        }
    }
}
