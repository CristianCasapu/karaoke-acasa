package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.lyrics.Lyrics
import ro.cristiancasapu.karaoke.lyrics.TitleGuess
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

/** Owner, 2026-12-08: a song whose lyrics are not there and cannot be found gets them written by hand. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w1280dp-h800dp-land")
class WriteLyricsTest {
    @get:Rule val rule = createComposeRule()
    private val guess = TitleGuess("Orizont", "Norii tăi")
    private var written = false

    @Test
    fun writingIsOfferedOnlyWhereLyricsAreMissing() {
        val d = LyricsDialogs()
        fun write(s: LyricsUi) = lyricsActions(s, d, {}, {}, { guess }, VersionActions(), onWrite = {}).write
        assertNotNull(write(LyricsUi.Suggest(guess)))
        assertNotNull(write(LyricsUi.Message("Serverul nu răspunde.")))
        assertNotNull(write(LyricsUi.NoServer))
        assertNull(write(LyricsUi.Loading))
        assertNull(write(LyricsUi.Shown(Lyrics(false, emptyList(), "un vers"), false)))
        // A song from a link has no file to write next to: nothing is offered.
        assertNull(lyricsActions(LyricsUi.Suggest(guess), d, {}, {}, { guess }, VersionActions()).write)
    }

    @Test
    fun theWaysOnScreenOffersWriting() {
        rule.setContent { KaraokeTheme { LyricsPanel(LyricsUi.Suggest(guess), 32, false, -1, {}, {}, {}, {}, onWrite = { written = true }) } }
        rule.onNodeWithText("Corectează numele").assertIsDisplayed()
        rule.onNodeWithText("Scrie versurile").assertIsDisplayed().assertHeightIsAtLeast(56.dp).performClick()
        assertTrue(written)
    }

    @Test
    fun aFailedSearchOffersWriting() {
        rule.setContent { KaraokeTheme { LyricsPanel(LyricsUi.Message("Serverul nu răspunde."), 32, false, -1, {}, {}, {}, {}, onWrite = { written = true }) } }
        rule.onNodeWithText("Scrie versurile").assertIsDisplayed().assertHeightIsAtLeast(56.dp).performClick()
        assertTrue(written)
    }

    @Test
    fun shownLyricsAreEditedNotWritten() {
        rule.setContent {
            KaraokeTheme { LyricsPanel(LyricsUi.Shown(Lyrics(false, emptyList(), "un vers"), false), 32, false, -1, {}, {}, {}, {}, onWrite = { written = true }) }
        }
        rule.onNodeWithText("Scrie versurile").assertDoesNotExist()
    }

    @Test
    fun thePlayerMenuOffersWriting() {
        rule.setContent {
            KaraokeTheme {
                PlayerMenu(
                    fontSp = 32, onFontChange = {}, karaoke = false, synced = false, onKaraokeChange = {},
                    lyricsActions = LyricsActions(write = { written = true }), onSettings = {}, onStop = {},
                )
            }
        }
        rule.onNodeWithContentDescription("Meniu").performClick()
        rule.onNodeWithText("Scrie versurile").performScrollTo().assertHeightIsAtLeast(56.dp).performClick()
        assertTrue(written)
    }

    @Test
    fun aNewTextIsSavedAsPlainLyrics() {
        var saved: Lyrics? = null
        rule.setContent { KaraokeTheme { EditorScreen(Lyrics(false, emptyList(), ""), 32, { saved = it }, {}) } }
        rule.onNodeWithText("Scrie versurile").assertIsDisplayed()
        rule.onNodeWithText("Editează versurile").assertDoesNotExist()
        rule.onNodeWithText("Salvează").assertIsNotEnabled()
        // Nothing to find or replace in a text that is not written yet: the screen keeps to the writing.
        rule.onNodeWithText("Înlocuiește peste tot").assertDoesNotExist()
        rule.onNodeWithText("Scrie sau lipește versurile aici. Lasă un rând gol între strofe.").assertIsDisplayed()
        // Spaces and empty rows are not lyrics: nothing to save yet.
        rule.onNodeWithTag("editor-text").performTextInput("  \n ")
        rule.onNodeWithText("Salvează").assertIsNotEnabled()
        rule.onNodeWithTag("editor-text").performTextReplacement("Primul vers\nAl doilea vers\n\nAltă strofă")
        rule.onNodeWithText("Salvează").assertIsEnabled().performClick()
        assertFalse(saved!!.synced)
        assertEquals("Primul vers\nAl doilea vers\n\nAltă strofă", saved!!.text)
    }

    @Test
    fun lyricsThatExistKeepTheEditorsName() {
        rule.setContent { KaraokeTheme { EditorScreen(Lyrics(false, emptyList(), "un vers"), 32, {}, {}) } }
        rule.onNodeWithText("Editează versurile").assertIsDisplayed()
        rule.onNodeWithText("Scrie versurile").assertDoesNotExist()
        rule.onNodeWithText("Înlocuiește peste tot").assertIsDisplayed()
    }

    /** Review 2026-12-08: lyrics that a search brought while the owner typed are never covered or lost without asking. */
    @Test
    fun lyricsFoundMeanwhileAreTheOwnersChoice() {
        val picked = mutableListOf<String>()
        rule.setContent { KaraokeTheme { WrittenMeanwhileDialog(onMine = { picked += "mine" }, onFound = { picked += "found" }, onDismiss = { picked += "back" }) } }
        rule.onNodeWithText("Între timp au apărut versuri").assertIsDisplayed()
        rule.onNodeWithText("Cât ai scris, căutarea a adus versuri pentru piesa asta. Pe care le păstrezi?").assertIsDisplayed()
        rule.onNodeWithText("Pe cele găsite").assertHeightIsAtLeast(56.dp).performClick()
        rule.onNodeWithText("Pe ale mele").assertHeightIsAtLeast(56.dp).performClick()
        assertEquals(listOf("found", "mine"), picked)
    }
}
