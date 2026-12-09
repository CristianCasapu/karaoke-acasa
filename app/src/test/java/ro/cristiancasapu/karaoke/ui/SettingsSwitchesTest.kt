package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.settings.Prefs
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

/** Owner, 2026-12-08: Settings has the switches "Mod karaoke" and "Redare automată", both off by default. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SettingsSwitchesTest {
    @get:Rule val rule = createComposeRule()
    private var karaoke: Boolean? = null
    private var autoPlay: Boolean? = null

    private fun show(prefs: Prefs) = rule.setContent {
        KaraokeTheme {
            SettingsScreen(
                prefs, onBack = {}, onSaveServer = { _, _ -> }, onCheck = { _, _ -> "" },
                onFont = {}, onAddRoot = {}, onRemoveRoot = {},
                onKaraoke = { karaoke = it }, onAutoPlay = { autoPlay = it }, start = SettingsSection.PLAYBACK,
            )
        }
    }

    @Test
    fun bothSwitchesAreOffAndTurnOn() {
        show(Prefs())
        rule.onNodeWithText("Mod karaoke").assertExists()
        rule.onNodeWithText("Redare automată").assertExists()
        rule.onNodeWithTag("set-karaoke").performScrollTo().assertIsOff().assertHeightIsAtLeast(56.dp).performClick()
        rule.onNodeWithTag("set-autoplay").performScrollTo().assertIsOff().assertHeightIsAtLeast(56.dp).performClick()
        assertEquals(true, karaoke)
        assertEquals(true, autoPlay)
    }

    @Test
    fun whatIsStoredIsShown() {
        show(Prefs(karaoke = true, autoPlay = true))
        rule.onNodeWithTag("set-karaoke").assertIsOn().performScrollTo().performClick()
        rule.onNodeWithTag("set-autoplay").assertIsOn().performScrollTo().performClick()
        assertEquals(false, karaoke)
        assertEquals(false, autoPlay)
    }
}
