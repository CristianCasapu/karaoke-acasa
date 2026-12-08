package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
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
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

/** Owner, 2026-12-08: the player's ⋮ sends the lyrics and the audio of the song that plays. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w1280dp-h800dp-land")
class PlayerShareMenuTest {
    @get:Rule val rule = createComposeRule()
    private val sent = mutableListOf<String>()

    private fun menu(lyrics: Boolean, audio: Boolean, label: Int = R.string.share_song) {
        rule.setContent {
            KaraokeTheme {
                PlayerMenu(
                    fontSp = 32, onFontChange = {}, karaoke = false, synced = false, onKaraokeChange = {},
                    lyricsActions = LyricsActions(), onSettings = {}, onStop = {},
                    onShareLyrics = if (lyrics) { { sent += "lyrics" } } else null,
                    onShareAudio = if (audio) { { sent += "audio" } } else null,
                    shareAudioLabel = label,
                )
            }
        }
        rule.onNodeWithContentDescription("Meniu").performClick()
    }

    @Test
    fun bothAreSentFromTheMenu() {
        menu(lyrics = true, audio = true, label = R.string.share_negative)
        rule.onNodeWithText("Trimite versurile").performScrollTo().assertHeightIsAtLeast(56.dp).performClick()
        rule.onNodeWithContentDescription("Meniu").performClick()
        rule.onNodeWithText("Trimite negativul").performScrollTo().assertHeightIsAtLeast(56.dp).performClick()
        assertEquals(listOf("lyrics", "audio"), sent)
    }

    @Test
    fun whatCannotBeSentIsNotOffered() {
        menu(lyrics = false, audio = false)
        rule.onNodeWithText("Trimite versurile").assertDoesNotExist()
        rule.onNodeWithText("Trimite melodia").assertDoesNotExist()
        rule.onNodeWithText("Trimite negativul").assertDoesNotExist()
    }

    @Test
    fun aSongIsSentAsASong() {
        menu(lyrics = false, audio = true)
        rule.onNodeWithText("Trimite melodia").assertExists()
    }
}
