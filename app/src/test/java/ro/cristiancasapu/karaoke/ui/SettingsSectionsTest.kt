package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.library.FoundFolder
import ro.cristiancasapu.karaoke.settings.Prefs
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import java.io.File

/** Owner, 2026-12-09: Settings by theme, in two panes on a tablet, a list then the theme on a phone. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SettingsSectionsTest {
    @get:Rule val rule = createComposeRule()
    private var added: File? = null
    private var backs = 0

    private fun screen(prefs: Prefs = Prefs(musicRoots = listOf("/s/Music")), folders: FoldersUi = FoldersUi()) = rule.setContent {
        KaraokeTheme {
            SettingsScreen(
                prefs, onBack = { backs++ }, onSaveServer = { _, _ -> }, onCheck = { _, _ -> "" }, onFont = {},
                onAddRoot = {}, onRemoveRoot = {}, folders = folders,
            )
        }
    }

    @Test
    @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun tabletShowsSectionsBesideTheChosenOne() {
        screen()
        rule.onNodeWithText("Dosare cu muzică").assertIsDisplayed()
        rule.onNodeWithText("Redare").performClick()
        rule.onNodeWithText("Redare automată").assertIsDisplayed()
        rule.onNodeWithText("Dosare cu muzică").assertDoesNotExist()
        rule.onNodeWithText("Biblioteca").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ro-w360dp-h780dp-port")
    fun phoneShowsTheListThenTheSection() {
        screen()
        rule.onNodeWithText("Aspect").performClick()
        rule.onNodeWithText("Mărimea butoanelor", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Redare").assertDoesNotExist()
        rule.onNodeWithContentDescription("Înapoi").performClick()
        rule.onNodeWithText("Redare").assertIsDisplayed()
        assertEquals(0, backs)
        rule.onNodeWithContentDescription("Înapoi").performClick()
        assertEquals(1, backs)
    }

    @Test
    @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun libraryShowsChosenAndFoundFolders() {
        screen(folders = FoldersUi(
            chosen = listOf(FoundFolder(File("/s/Music"), 12)),
            found = listOf(FoundFolder(File("/s/Music"), 12), FoundFolder(File("/s/Karaoke"), 3)),
            onAdd = { added = it },
        ))
        rule.onNodeWithText("/s/Music · 12 piese").assertIsDisplayed()
        rule.onNodeWithText("Găsite pe tabletă").assertIsDisplayed()
        rule.onNodeWithText("Karaoke").assertIsDisplayed()
        rule.onNodeWithText("Adaugă").performClick()
        assertEquals(File("/s/Karaoke"), added)
        rule.onNodeWithText("Scoate").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun startOpensTheAskedSection() {
        rule.setContent {
            KaraokeTheme {
                SettingsScreen(Prefs(), onBack = {}, onSaveServer = { _, _ -> }, onCheck = { _, _ -> "" }, onFont = {},
                    onAddRoot = {}, onRemoveRoot = {}, start = SettingsSection.PLAYBACK)
            }
        }
        rule.onNodeWithText("Redare automată").assertIsDisplayed()
    }

    @Test
    fun fromThePlayerSettingsOpenOnPlaybackElseOnTheLibrary() {
        assertEquals(SettingsSection.PLAYBACK, settingsStartFor(Screen.Player))
        assertEquals(SettingsSection.LIBRARY, settingsStartFor(Screen.Library))
    }
}
