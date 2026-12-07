package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

/** Bug 2026-12-07: with no music found the screen was a dead end; it must lead to a folder and to Settings. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land")
class EmptyLibraryTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun noMusicOffersRescanFolderAndSettings() {
        val did = mutableListOf<String>()
        rule.setContent { KaraokeTheme { EmptyLibrary(onRescan = { did += "rescan" }, onPickFolder = { did += "folder" }, onSettings = { did += "settings" }) } }
        rule.onNodeWithText("Caută din nou").performClick()
        rule.onNodeWithText("Alege dosarul").performClick()
        rule.onNodeWithText("Setări").performClick()
        assertEquals(listOf("rescan", "folder", "settings"), did)
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun fitsOnASmallPhone() {
        rule.setContent { KaraokeTheme { EmptyLibrary({}, {}, {}) } }
        rule.assertAllClickablesAtLeast()
    }
}
