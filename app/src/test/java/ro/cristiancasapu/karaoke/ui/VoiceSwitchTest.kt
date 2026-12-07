package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.negative.Originals
import ro.cristiancasapu.karaoke.player.NowPlaying
import ro.cristiancasapu.karaoke.player.PlayerConnection
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import java.io.File

/** #42 (owner, 2026-12-07): in the player, Negativ / Original at any moment; the negative by default. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w1280dp-h800dp-land")
class VoiceSwitchTest {
    @get:Rule val rule = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()

    private fun screen(path: String) = rule.setContent {
        KaraokeTheme {
            PlayerScreen(
                NowPlaying(path, "Zefirul", "Lumenar", true, 200_000), PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false),
                LyricsUi.Loading, 32, false, onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
            )
        }
    }

    @Test
    fun aNegativeWithItsOriginalShowsTheSwitchOnNegative() {
        val neg = File(tmp.newFolder("Petrecere"), "Lumenar - Zefirul.mp3").apply { writeText("n") }
        Originals.prepare(neg).writeText("o")
        screen(neg.path)
        rule.onNodeWithText("Negativ").assertIsDisplayed().assertIsSelected()
        rule.onNodeWithText("Original").assertIsDisplayed()
    }

    @Test
    fun withoutAnOriginalThereIsNoSwitch() {
        val neg = File(tmp.newFolder("Petrecere"), "Lumenar - Zefirul.mp3").apply { writeText("n") }
        screen(neg.path)
        rule.onNodeWithText("Original").assertDoesNotExist()
    }

    @Test
    fun tappingAsksForTheOtherOne() {
        var asked: Boolean? = null
        rule.setContent { KaraokeTheme { VoiceSwitch(original = false, onChange = { asked = it }) } }
        rule.onNodeWithText("Original").performClick()
        assertEquals(true, asked)
    }
}
