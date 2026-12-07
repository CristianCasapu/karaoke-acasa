package ro.cristiancasapu.karaoke.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.player.VolumeLevel
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-port-xxhdpi")
class VolumeBarTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun louderAndQuieterButtonsMoveOneNotch() {
        var level = 0
        rule.setContent {
            var l by remember { mutableIntStateOf(5) }
            KaraokeTheme { VolumeBar(VolumeLevel(l, 15)) { l = it; level = it } }
        }
        rule.onNodeWithContentDescription("Mai tare").performClick()
        rule.waitForIdle()
        assertEquals(6, level)
        rule.onNodeWithContentDescription("Mai încet").performClick()
        rule.onNodeWithContentDescription("Mai încet").performClick()
        rule.waitForIdle()
        assertEquals(4, level)
    }

    @Test
    fun quieterIsOffAtZeroAndLouderAtMax() {
        rule.setContent { KaraokeTheme { VolumeBar(VolumeLevel(0, 15)) {} } }
        rule.onNodeWithContentDescription("Mai încet").assertIsNotEnabled()
    }

    @Test
    fun louderIsOffAtMax() {
        rule.setContent { KaraokeTheme { VolumeBar(VolumeLevel(15, 15)) {} } }
        rule.onNodeWithContentDescription("Mai tare").assertIsNotEnabled()
    }
}
