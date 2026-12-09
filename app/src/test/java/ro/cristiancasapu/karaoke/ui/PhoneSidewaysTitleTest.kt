package ro.cristiancasapu.karaoke.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.player.NowPlaying
import ro.cristiancasapu.karaoke.player.PlayMode
import ro.cristiancasapu.karaoke.player.PlayerConnection
import ro.cristiancasapu.karaoke.player.VolumeLevel
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import ro.cristiancasapu.karaoke.ui.theme.LocalUiSize
import ro.cristiancasapu.karaoke.ui.theme.UiSize
import ro.cristiancasapu.karaoke.ui.theme.UiStep

/**
 * Emulator test 2026-12-09: on a phone held sideways the player's top row left the title four letters („Beli…”),
 * squeezed by the cover and the two playback buttons. The small cover gives way so the title keeps its room.
 */
@RunWith(AndroidJUnit4::class)
class PhoneSidewaysTitleTest {
    @get:Rule val rule = createComposeRule()

    private fun player() = rule.setContent {
        CompositionLocalProvider(LocalUiSize provides UiSize.of(UiStep.SMALL)) { KaraokeTheme {
            PlayerScreen(
                NowPlaying("/s/Music/Lumenar - Zefirul.mp3", "Zefirul de seară pe malul mării", "Lumenar", false, 200_000, hasPrevious = true, hasNext = true),
                PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false),
                LyricsUi.Loading, 32, false, onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
                volume = VolumeLevel(5, 10), onRate = {},
                playback = PlaybackUi(false, PlayMode.NEXT, onAutoPlay = {}, onMode = {}),
            )
        } }
    }

    /** The title's room: from where it starts to the first button after it (Robolectric's text has no real width). */
    private fun titleWidth() = rule.onNodeWithContentDescription("Redare automată", substring = true).getUnclippedBoundsInRoot().left -
        rule.onNodeWithText("Zefirul de seară pe malul mării").getUnclippedBoundsInRoot().left

    @Test
    @Config(sdk = [35], qualifiers = "ro-w914dp-h411dp-land")
    fun sidewaysPhoneKeepsTheTitleReadable() {
        player()
        assertTrue("${titleWidth()}", titleWidth() >= 80.dp)
    }

    @Test
    @Config(sdk = [35], qualifiers = "ro-w411dp-h914dp-port")
    fun uprightPhoneToo() {
        player()
        assertTrue("${titleWidth()}", titleWidth() >= 80.dp)
    }
}
