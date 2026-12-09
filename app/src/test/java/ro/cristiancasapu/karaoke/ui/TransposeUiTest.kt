package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.settings.Prefs
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

/** Plan #41 Task 3: steps as numbers in the player's ⋮ and a general step in Settings (owner, 2026-12-07). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w1280dp-h800dp-land")
class TransposeUiTest {
    @get:Rule val rule = createComposeRule()
    private var set: Int? = null
    private var reset = false

    private fun menu(now: Int, own: Boolean = false, general: Int = 0) {
        rule.setContent {
            KaraokeTheme {
                PlayerMenu(
                    fontSp = 32, onFontChange = {}, karaoke = false, synced = false, onKaraokeChange = {},
                    lyricsActions = LyricsActions(), onSettings = {}, onStop = {},
                    transpose = now, transposeOwn = own, transposeGeneral = general,
                    onTranspose = { set = it }, onTransposeReset = { reset = true },
                )
            }
        }
        rule.onNodeWithContentDescription("Meniu").performClick()
    }

    @Test
    fun stepsShowAsNumbers() {
        menu(-2)
        rule.onNodeWithText("Ton: −2").assertExists()
        rule.onNodeWithContentDescription("Mai sus").performClick()
        assertEquals(-1, set)
    }

    @Test
    fun zeroIsOriginal() {
        menu(0)
        rule.onNodeWithText("Ton: Original").assertExists()
    }

    @Test
    fun plusIsOffAtTheTop() {
        menu(4, own = true)
        rule.onNodeWithText("Ton: +4").assertExists()
        rule.onNodeWithContentDescription("Mai sus").assertIsNotEnabled()
    }

    @Test
    fun resetNamesTheGeneralStep() {
        menu(1, own = true, general = -2)
        rule.onNodeWithText("Tonul general (−2)").performClick()
        assertTrue(reset)
    }

    @Test
    fun resetIsOffWithoutOwnStep() {
        menu(0)
        rule.onNodeWithText("Tonul original").assertIsNotEnabled()
    }

    @Test
    fun generalInSettings() {
        rule.setContent {
            KaraokeTheme {
                SettingsScreen(Prefs(), onBack = {}, onSaveServer = { _, _ -> }, onCheck = { _, _ -> "" }, onFont = {}, onAddRoot = {}, onRemoveRoot = {},
                    onTransposeGeneral = { set = it }, start = SettingsSection.PLAYBACK)
            }
        }
        rule.onNodeWithText("Tonul general: Original").performScrollTo()
        rule.onNodeWithContentDescription("Tonul general mai jos").performClick()
        assertEquals(-1, set)
    }

    /** Emulator 2026-12-07: "+" moved when "Original" became "−2"; it must stay under the finger. */
    @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun plusStaysInPlace() {
        var now by androidx.compose.runtime.mutableStateOf(0)
        rule.setContent {
            KaraokeTheme {
                PlayerMenu(
                    fontSp = 32, onFontChange = {}, karaoke = false, synced = false, onKaraokeChange = {},
                    lyricsActions = LyricsActions(), onSettings = {}, onStop = {},
                    transpose = now, onTranspose = { now = it },
                )
            }
        }
        rule.onNodeWithContentDescription("Meniu").performClick()
        val before = rule.onNodeWithContentDescription("Mai sus").fetchSemanticsNode().positionInRoot
        rule.onNodeWithContentDescription("Mai jos").performClick()
        rule.onNodeWithContentDescription("Mai jos").performClick()
        rule.onNodeWithText("Ton: −2").assertExists()
        assertEquals(before, rule.onNodeWithContentDescription("Mai sus").fetchSemanticsNode().positionInRoot)
    }
}

