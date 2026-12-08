package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

/** #57 (owner, 2026-12-09): "Raportează versurile" in the player's ⋮, with a reason picked from a short list. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w1280dp-h800dp-land")
class ReportLyricsTest {
    @get:Rule val rule = createComposeRule()
    private val got = mutableListOf<String>()

    private fun menu(offered: Boolean, reported: Boolean) {
        rule.setContent {
            KaraokeTheme {
                PlayerMenu(
                    fontSp = 32, onFontChange = {}, karaoke = false, synced = false, onKaraokeChange = {},
                    lyricsActions = LyricsActions(), onSettings = {}, onStop = {},
                    onReport = if (offered) { { got += "open" } } else null, reported = reported,
                )
            }
        }
        rule.onNodeWithContentDescription("Meniu").performClick()
    }

    private fun dialog(synced: Boolean) = rule.setContent {
        KaraokeTheme { ReportDialog(synced, onReason = { got += it }, onDismiss = { got += "closed" }) }
    }

    @Test
    fun theMenuOffersTheReport() {
        menu(offered = true, reported = false)
        rule.onNodeWithText("Raportează versurile").performScrollTo().assertHeightIsAtLeast(56.dp).performClick()
        assertEquals(listOf("open"), got)
        rule.onNodeWithText("Versuri raportate").assertDoesNotExist()
    }

    /** Once reported, the row says so and does nothing: one report for the lyrics the song has. */
    @Test
    fun reportedLyricsAreNotReportedTwice() {
        menu(offered = true, reported = true)
        rule.onNodeWithText("Raportează versurile").assertDoesNotExist()
        rule.onNodeWithText("Versuri raportate").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun nothingToReportNothingOffered() {
        menu(offered = false, reported = true)
        rule.onNodeWithText("Raportează versurile").assertDoesNotExist()
        rule.onNodeWithText("Versuri raportate").assertDoesNotExist()
    }

    @Test
    fun oneTapSendsTheReason() {
        dialog(synced = true)
        rule.onNodeWithText("Ce e în neregulă cu versurile?").assertExists()
        for (label in listOf("E altă piesă", "Au greșeli", "Lipsesc versuri", "Nu se potrivesc cu muzica", "Renunță")) {
            rule.onNodeWithText(label).assertHeightIsAtLeast(56.dp)
        }
        rule.onNodeWithText("E altă piesă").performClick()
        rule.onNodeWithText("Au greșeli").performClick()
        rule.onNodeWithText("Lipsesc versuri").performClick()
        rule.onNodeWithText("Nu se potrivesc cu muzica").performClick()
        rule.onNodeWithText("Renunță").performClick()
        assertEquals(listOf("wrong_song", "wrong_text", "incomplete", "bad_timing", "closed"), got)
    }

    /** Lyrics without times cannot be out of step with the music. */
    @Test
    fun timingIsAskedOnlyOfTimedLyrics() {
        dialog(synced = false)
        rule.onNodeWithText("Au greșeli").assertExists()
        rule.onNodeWithText("Nu se potrivesc cu muzica").assertDoesNotExist()
    }
}
