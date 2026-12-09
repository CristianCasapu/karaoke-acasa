package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithTag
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
                prefs, onBack = { backs++ }, onCheck = { "" }, onFont = {},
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
                SettingsScreen(Prefs(), onBack = {}, onCheck = { "" }, onFont = {},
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

    /** Owner, 2026-12-09: the address is built in and not shown; the key can be typed, and the check tries it. */
    @Test
    @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun noAddressButAKeyAndACheckThatTriesIt() {
        var checkedWith: String? = null
        var saved: String? = null
        rule.setContent {
            KaraokeTheme {
                SettingsScreen(Prefs(hasToken = true), onBack = {}, onCheck = { checkedWith = it; "Cheia e bună" }, onFont = {},
                    onAddRoot = {}, onRemoveRoot = {}, start = SettingsSection.SERVER,
                    onSaveKey = { saved = it; if (it == "premium-123") KeySaveUi(true, "Cheia premium e salvată") else KeySaveUi(false, "Cheia nu e bună") })
            }
        }
        rule.onNodeWithText("Adresa serverului", substring = true).assertDoesNotExist()
        // With only the built-in key (hasToken in a release build), nothing says "premium".
        rule.onNodeWithText("Folosești o cheie premium", substring = true).assertDoesNotExist()
        rule.onNodeWithTag("api-key").performTextInput("premium-123")
        rule.onNodeWithText("Verifică legătura").performClick()
        rule.waitUntil(3000) { checkedWith != null }
        assertEquals("premium-123", checkedWith)
        rule.onNodeWithText("Cheia e bună").assertIsDisplayed()
        rule.onNodeWithText("Salvează").performClick()
        rule.waitUntil(3000) { saved != null }
        assertEquals("premium-123", saved)
        rule.onNodeWithText("Cheia premium e salvată").assertIsDisplayed()
    }

    /** Owner, 2026-12-09: a key the server refuses is not saved; it stays in the field, to be corrected. */
    @Test
    @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun aRefusedKeyStaysInTheFieldWithTheReason() {
        rule.setContent {
            KaraokeTheme {
                SettingsScreen(Prefs(), onBack = {}, onCheck = { "" }, onFont = {}, onAddRoot = {}, onRemoveRoot = {},
                    start = SettingsSection.SERVER, onSaveKey = { KeySaveUi(false, "Cheia nu e bună. N-am salvat-o.") })
            }
        }
        rule.onNodeWithTag("api-key").performTextInput("gresita")
        rule.onNodeWithText("Salvează").performClick()
        rule.waitUntil(3000) { rule.onAllNodesWithText("Cheia nu e bună. N-am salvat-o.").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Salvează").assertIsEnabled()
    }
}
