package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasSetTextAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.lyrics.TitleGuess
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import java.io.File

/** #49: "Caută informațiile" from a song's Detalii, with its names filled in and correctable. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w1280dp-h800dp-land")
class InfoSearchTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun detailsOfferTheInfoSearchWithTheNamesFilledIn() {
        var asked: TitleGuess? = null
        val t = Track(File("/m/Orizont - Norii tai.mp3"), "Norii tai", "Orizont", 200_000, 0)
        rule.setContent { KaraokeTheme { SongDetailsDialog(t, null, onDismiss = {}, onSearchInfo = { asked = it }) } }
        rule.onNodeWithText("Caută informațiile").performClick()
        rule.onNodeWithText("Orizont").assertIsDisplayed()
        rule.onAllNodes(hasSetTextAction())[1].performTextReplacement("Norii tăi")
        rule.onNodeWithText("Caută").performClick()
        assertEquals(TitleGuess("Orizont", "Norii tăi"), asked)
    }
}
