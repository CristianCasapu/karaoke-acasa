package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.player.NowPlaying
import ro.cristiancasapu.karaoke.player.PlayMode
import ro.cristiancasapu.karaoke.player.PlayerConnection
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

/**
 * Owner, 2026-12-09: "De la început", previous and next always active, and at the top, next to ⋮, "Redare automată"
 * (Automat / Cu Play) and "La finalul piesei" (Următoarea → Repetă → Aleatoriu → Doar asta).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w1280dp-h800dp-land")
class PlayerButtonsTest {
    @get:Rule val rule = createComposeRule()
    private var autoAsked = 0
    private var modeAsked = 0

    private fun screen(autoPlay: Boolean = false, mode: PlayMode = PlayMode.NEXT) = rule.setContent {
        KaraokeTheme {
            PlayerScreen(
                // The first and only song of its queue: before, previous and next were both off.
                NowPlaying("/s/Music/Lumenar - Zefirul.mp3", "Zefirul", "Lumenar", false, 200_000, hasPrevious = false, hasNext = false),
                PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false),
                LyricsUi.Loading, 32, false, onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
                playback = PlaybackUi(autoPlay, mode, onAutoPlay = { autoAsked++ }, onMode = { modeAsked++ }),
            )
        }
    }

    @Test
    fun previousAndNextAreAlwaysActiveAndTheSongCanStartAgain() {
        screen()
        rule.onNodeWithContentDescription("Piesa anterioară").assertIsEnabled()
        rule.onNodeWithContentDescription("Piesa următoare").assertIsEnabled()
        rule.onNodeWithContentDescription("De la început").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun theTwoSettingsAreAtTheTopWithTheirWords() {
        screen()
        rule.onNodeWithText("Cu Play").assertIsDisplayed().performClick()
        rule.onNodeWithText("Următoarea").assertIsDisplayed().performClick()
        assertEquals(1, autoAsked)
        assertEquals(1, modeAsked)
    }

    @Test
    fun eachStateHasItsWord() {
        screen(autoPlay = true, mode = PlayMode.REPEAT_ONE)
        rule.onNodeWithText("Automat").assertIsDisplayed()
        rule.onNodeWithText("Repetă").assertIsDisplayed()
    }

    @Test
    fun theOtherModes() {
        screen(mode = PlayMode.SHUFFLE)
        rule.onNodeWithText("Aleatoriu").assertIsDisplayed()
    }

    @Test
    fun onlyThisOne() {
        screen(mode = PlayMode.CURRENT_ONLY)
        rule.onNodeWithText("Doar asta").assertIsDisplayed()
    }

    /** Without a song on screen there is nothing to jump from. */
    @Test
    fun nothingPlayingNothingToJump() {
        rule.setContent {
            KaraokeTheme {
                PlayerScreen(
                    NowPlaying(), PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false),
                    LyricsUi.Loading, 32, false, onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
                )
            }
        }
        rule.onNodeWithContentDescription("Piesa următoare").assertIsDisplayed()
        rule.onNodeWithContentDescription("Piesa următoare").assertIsNotEnabled()
    }

    /** Each tap says the new state in a sentence. */
    @Test
    fun aTapSaysTheNewState() {
        screen()
        rule.onNodeWithText("Următoarea").performClick()
        rule.onNodeWithText("La finalul piesei: Repetă aceeași piesă").assertIsDisplayed()
        rule.onNodeWithText("Cu Play").performClick()
        rule.onNodeWithText("Redare automată pornită: piesele încep singure.").assertIsDisplayed()
    }

    /** A phone held upright: the icons alone, each with its whole name for a screen reader. */
    @Test
    @Config(qualifiers = "ro-w360dp-h780dp-port")
    fun aNarrowScreenKeepsTheIconsWithTheirNames() {
        screen(mode = PlayMode.SHUFFLE)
        rule.onNodeWithText("Aleatoriu").assertDoesNotExist()
        rule.onNodeWithContentDescription("La finalul piesei: Aleatoriu").assertIsDisplayed().performClick()
        rule.onNodeWithContentDescription("Redare automată: Cu Play").assertIsDisplayed()
        assertEquals(1, modeAsked)
        rule.onNodeWithContentDescription("De la început").assertIsDisplayed()
    }
}
