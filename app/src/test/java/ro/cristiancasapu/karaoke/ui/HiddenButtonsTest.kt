package ro.cristiancasapu.karaoke.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.player.NowPlaying
import ro.cristiancasapu.karaoke.player.PlayMode
import ro.cristiancasapu.karaoke.player.PlayerButton
import ro.cristiancasapu.karaoke.player.PlayerConnection
import ro.cristiancasapu.karaoke.player.VolumeLevel
import ro.cristiancasapu.karaoke.settings.Prefs
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import ro.cristiancasapu.karaoke.ui.theme.LocalUiSize
import ro.cristiancasapu.karaoke.ui.theme.UiSize
import ro.cristiancasapu.karaoke.ui.theme.UiStep

/** Owner, 2026-12-09: the player's buttons are shown or hidden from Setări → Redare; Play and the seek bar stay. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w1280dp-h800dp-land")
class HiddenButtonsTest {
    @get:Rule val rule = createComposeRule()

    private fun player(hidden: Set<PlayerButton>) = rule.setContent {
        CompositionLocalProvider(LocalUiSize provides UiSize.of(UiStep.SMALL)) { KaraokeTheme {
            PlayerScreen(
                NowPlaying("/s/Music/Lumenar - Zefirul.mp3", "Zefirul", "Lumenar", false, 200_000, hasPrevious = false, hasNext = false),
                PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false),
                LyricsUi.Loading, 32, false, onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
                volume = VolumeLevel(5, 10), onRate = {},
                playback = PlaybackUi(false, PlayMode.NEXT, onAutoPlay = {}, onMode = {}),
                hidden = hidden,
            )
        } }
    }

    @Test
    fun hiddenButtonsAreGone() {
        player(setOf(PlayerButton.BACK10, PlayerButton.FWD10, PlayerButton.VOLUME, PlayerButton.AUTOPLAY))
        rule.onNodeWithContentDescription("Înapoi 10 secunde").assertDoesNotExist()
        rule.onNodeWithContentDescription("Înainte 10 secunde").assertDoesNotExist()
        rule.onNodeWithContentDescription("Mai tare").assertDoesNotExist()
        rule.onNodeWithText("Cu Play").assertDoesNotExist()
        rule.onNodeWithText("Următoarea").assertIsDisplayed()
        rule.onNodeWithContentDescription("Piesa următoare").assertIsDisplayed()
    }

    @Test
    fun everythingHiddenLeavesPlayAndSeek() {
        player(PlayerButton.entries.toSet())
        listOf("Piesa anterioară", "De la început", "Înapoi 10 secunde", "Înainte 10 secunde", "Piesa următoare", "Mai tare")
            .forEach { rule.onNodeWithContentDescription(it).assertDoesNotExist() }
        rule.onNodeWithText("Cu Play").assertDoesNotExist()
        rule.onNodeWithText("Următoarea").assertDoesNotExist()
        rule.onNodeWithText("Îmi place").assertDoesNotExist()
        rule.onNodeWithContentDescription("Pornește").assertIsDisplayed()
        rule.onNodeWithContentDescription("Poziția în piesă", substring = true).assertIsDisplayed()
    }

    @Test
    fun hiddenButtonsGiveTheLyricsTheirRoom() {
        val all = PlayerButton.entries.toSet()
        val w = 360.dp; val h = 640.dp; val btn = 72.dp
        assertTrue(uprightControlsNeed(btn, w, hasVolume = false, hidden = all) < uprightControlsNeed(btn, w, hasVolume = true))
        assertTrue(playerShare(85, btn, w, h, hasVolume = false, hidden = all) > playerShare(85, btn, w, h, hasVolume = true))
    }

    @Test
    fun settingsShowOrHideAButton() {
        var asked: Pair<PlayerButton, Boolean>? = null
        rule.setContent {
            KaraokeTheme {
                SettingsScreen(
                    Prefs(hiddenButtons = setOf(PlayerButton.BACK10)), onBack = {}, onSaveServer = { _, _ -> }, onCheck = { _, _ -> "" },
                    onFont = {}, onAddRoot = {}, onRemoveRoot = {}, start = SettingsSection.PLAYBACK,
                    onButton = { b, shown -> asked = b to shown },
                )
            }
        }
        rule.onNodeWithText("Butoanele playerului").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("btn-VOLUME").performScrollTo().performClick()
        assertEquals(PlayerButton.VOLUME to false, asked)
        rule.onNodeWithTag("btn-BACK10").performScrollTo().performClick()
        assertEquals(PlayerButton.BACK10 to true, asked)
    }
}
