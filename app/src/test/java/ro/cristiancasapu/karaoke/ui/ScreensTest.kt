package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.lyrics.LrcLine
import ro.cristiancasapu.karaoke.lyrics.Lyrics
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land")
class ScreensTest {
    @get:Rule val rule = createComposeRule()

    private val plain = Lyrics(false, emptyList(), "Primul vers\n\nAl doilea vers")
    private val synced = Lyrics(true, listOf(LrcLine(0, "Unu"), LrcLine(1000, "Doi")), "Unu\nDoi")

    private fun panel(l: Lyrics, font: Int = 32, onFont: (Int) -> Unit = {}, onSearch: () -> Unit = {}, edited: Boolean = false) =
        rule.setContent {
            KaraokeTheme { LyricsPanel(LyricsUi.Shown(l, edited), font, false, -1, onFont, {}, onSearch, {}) }
        }

    @Test
    fun plainLyricsHaveNoKaraokeSwitch() {
        panel(plain)
        rule.onNodeWithText("Primul vers").assertIsDisplayed()
        rule.onNodeWithText("Activare mod karaoke").assertDoesNotExist()
    }

    @Test
    fun syncedLyricsOfferKaraokeOffByDefault() {
        panel(synced)
        rule.onNodeWithText("Activare mod karaoke").assertIsDisplayed()
        rule.onNodeWithTag("karaoke").assertIsDisplayed()
    }

    @Test
    fun biggerTextButtonStepsByFour() {
        var font = 0
        panel(plain, font = 32, onFont = { font = it })
        rule.onNodeWithContentDescription("Text mai mare").performClick()
        assertEquals(36, font)
    }

    @Test
    fun searchAgainOnEditedLyricsAsksFirst() {
        var searched = false
        panel(plain, onSearch = { searched = true }, edited = true)
        rule.onNodeWithText("Caută din nou versurile").performClick()
        rule.onNodeWithText("Înlocuiești versurile?").assertIsDisplayed()
        assertEquals(false, searched)
        rule.onNodeWithText("Înlocuiește").performClick()
        assertTrue(searched)
    }

    @Test
    fun aboutShowsTheDedication() {
        rule.setContent { KaraokeTheme { AboutScreen(firstTime = true, onClose = {}) } }
        rule.onNodeWithText("Dedicată lui Paul Untaru").assertIsDisplayed()
        rule.onNodeWithText("Cu drag, Cristian").assertExists()
    }

    @Test
    fun editorSavesFixedLineAndKeepsTimes() {
        var saved: Lyrics? = null
        rule.setContent { KaraokeTheme { EditorScreen(Lyrics(true, listOf(LrcLine(1000, "Esti"), LrcLine(2000, "aici")), "Esti\naici"), 32, { saved = it }, {}) } }
        rule.onNodeWithText("Esti").performTextReplacement("Ești")
        rule.onNodeWithText("Salvează").performClick()
        assertEquals(listOf("Ești", "aici"), saved!!.lines.map { it.text })
        assertEquals(listOf(1000L, 2000L), saved!!.lines.map { it.timeMs })
    }
}
