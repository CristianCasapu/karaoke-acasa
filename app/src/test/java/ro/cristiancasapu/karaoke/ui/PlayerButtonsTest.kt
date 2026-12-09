package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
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
import ro.cristiancasapu.karaoke.ui.theme.LocalUiSize
import ro.cristiancasapu.karaoke.ui.theme.UiSize
import ro.cristiancasapu.karaoke.ui.theme.UiStep
import androidx.compose.runtime.CompositionLocalProvider

/**
 * Owner, 2026-12-09: "De la început", previous and next always active, and at the top, next to ⋮, "Redare automată"
 * (Automat / Cu Play) and "La finalul piesei" (Următoarea → Repetă → Aleatoriu → Doar asta).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w1280dp-h800dp-land")
class PlayerButtonsTest {
    private val STARS = "Stele…"
    @get:Rule val rule = createComposeRule()
    private var autoAsked = 0
    private var modeAsked = 0

    private fun screen(autoPlay: Boolean = false, mode: PlayMode = PlayMode.NEXT, step: UiStep = UiStep.SMALL) = rule.setContent {
        CompositionLocalProvider(LocalUiSize provides UiSize.of(step)) { KaraokeTheme {
            PlayerScreen(
                // The first and only song of its queue: before, previous and next were both off.
                NowPlaying("/s/Music/Lumenar - Zefirul.mp3", "Zefirul", "Lumenar", false, 200_000, hasPrevious = false, hasNext = false),
                PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false),
                LyricsUi.Loading, 32, false, onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
                playback = PlaybackUi(autoPlay, mode, onAutoPlay = { autoAsked++ }, onMode = { modeAsked++ }),
            )
        } }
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

    /** The button lies whole on the screen and keeps its 56 dp. */
    private fun wholeOnScreen(desc: String) {
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val b = rule.onNodeWithContentDescription(desc).assertIsDisplayed().getUnclippedBoundsInRoot()
        org.junit.Assert.assertTrue("$desc: $b in $root", b.left >= root.left && b.right <= root.right && b.top >= root.top && b.bottom <= root.bottom)
        org.junit.Assert.assertTrue("$desc: $b", (b.right - b.left) >= 56.dp && (b.bottom - b.top) >= 56.dp)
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

    /**
     * Review 2026-12-09: the two buttons must never push ⋮ (text size, karaoke, Settings, stop) off the top row; where
     * the row is short they get a row of their own.
     */
    @Test
    @Config(qualifiers = "ro-w360dp-h780dp-port")
    fun aPhoneWithLargeButtonsKeepsTheMenu() {
        screen(step = UiStep.XLARGE)
        for (d in listOf("Meniu", "Redare automată: Cu Play", "La finalul piesei: Începe următoarea piesă")) wholeOnScreen(d)
    }

    @Test
    @Config(qualifiers = "ro-w1006dp-h600dp-land")
    fun aSmallTabletSidewaysKeepsTheMenu() {
        screen(step = UiStep.XLARGE)
        for (d in listOf("Meniu", "Redare automată: Cu Play", "La finalul piesei: Începe următoarea piesă")) wholeOnScreen(d)
    }

    /** Review 2026-12-09: the sentence after a tap lets taps through to the buttons under it, and is read out. */
    @Test
    fun theSentenceDoesNotBlockTheButtonsUnderIt() {
        var tapped = 0
        rule.setContent {
            KaraokeTheme {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                    androidx.compose.material3.Button(onClick = { tapped++ }, modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
                        androidx.compose.material3.Text("Dedesubt")
                    }
                    SaidBanner("La finalul piesei: Repetă aceeași piesă", androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.Center))
                }
            }
        }
        rule.onNodeWithText("Dedesubt").performClick()
        assertEquals(1, tapped)
        rule.onNodeWithText("La finalul piesei: Repetă aceeași piesă")
            .assert(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.LiveRegion))
    }

    /** Owner, 2026-12-09: on a small phone the heart gives way to the two buttons; the stars stay in ⋮. */
    @Test
    @Config(qualifiers = "ro-w360dp-h640dp-port")
    fun onASmallPhoneTheHeartGoesToTheMenu() {
        screen()
        for (d in listOf("Meniu", "Redare automată: Cu Play", "La finalul piesei: Începe următoarea piesă")) wholeOnScreen(d)
        rule.onNodeWithContentDescription("O iubesc").assertDoesNotExist()
        rule.onNodeWithContentDescription("Meniu").performClick()
        rule.onNodeWithText(STARS).assertIsDisplayed()
    }
}
