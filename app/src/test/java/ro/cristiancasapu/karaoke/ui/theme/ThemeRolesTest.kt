package ro.cristiancasapu.karaoke.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Emulator test 2026-12-09, the owner's choice: the sliders' empty track, the menus and the editor's letter keys were
 * Material's default lilac; they take the app's plum palette, and their text keeps 7:1.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ThemeRolesTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun containersComeFromThePaletteWithReadableText() {
        for ((mode, p) in listOf("light" to Palette.Light, "dark" to Palette.Dark)) {
            val pairs = listOf(
                "onSecondaryContainer" to (p.onSecondaryContainer to p.secondaryContainer),
                "onSurface/surfaceContainerLow" to (p.onSurface to p.surfaceContainerLow),
                "onSurface/surfaceContainer" to (p.onSurface to p.surfaceContainer),
                "onSurface/surfaceContainerHigh" to (p.onSurface to p.surfaceContainerHigh),
                "onSurface/surfaceContainerHighest" to (p.onSurface to p.surfaceContainerHighest),
            )
            for ((name, fb) in pairs) {
                val c = contrast(fb.first, fb.second)
                assertTrue("$mode $name: %.2f".format(c), c >= 7.0)
            }
        }
    }

    @Test
    fun theThemeUsesThem() {
        lateinit var light: ColorScheme
        lateinit var dark: ColorScheme
        rule.setContent {
            KaraokeTheme(dark = false) { light = MaterialTheme.colorScheme }
            KaraokeTheme(dark = true) { dark = MaterialTheme.colorScheme }
        }
        rule.waitForIdle()
        for ((s, p) in listOf(light to Palette.Light, dark to Palette.Dark)) {
            assertEquals(Color(p.secondaryContainer), s.secondaryContainer)
            assertEquals(Color(p.onSecondaryContainer), s.onSecondaryContainer)
            assertEquals(Color(p.surfaceContainer), s.surfaceContainer)
            assertEquals(Color(p.surfaceContainerHighest), s.surfaceContainerHighest)
        }
    }
}
