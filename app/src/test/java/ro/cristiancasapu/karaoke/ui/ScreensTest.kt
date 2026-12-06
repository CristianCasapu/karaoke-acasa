package ro.cristiancasapu.karaoke.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.lyrics.LrcLine
import ro.cristiancasapu.karaoke.lyrics.Lyrics
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land")
class ScreensTest {
    @get:Rule val rule = createComposeRule()

    private val plain = Lyrics(false, emptyList(), "Primul vers\n\nAl doilea vers")
    private val synced = Lyrics(true, listOf(LrcLine(0, "Unu"), LrcLine(1000, "Doi")), "Unu\nDoi")

    private fun panel(l: Lyrics, font: Int = 32, onFont: (Int) -> Unit = {}, onSearch: () -> Unit = {}, edited: Boolean = false) =
        rule.setContent {
            KaraokeTheme { LyricsPanel(LyricsUi.Shown(l, edited), font, false, -1, onFont, {}, onSearch, {}) }
        }

    @Test
    fun plainLyricsHaveNoKaraokeSwitch() {
        panel(plain)
        rule.onNodeWithText("Primul vers").assertIsDisplayed()
        rule.onNodeWithText("Activare mod karaoke").assertDoesNotExist()
    }

    @Test
    fun syncedLyricsOfferKaraokeOffByDefault() {
        panel(synced)
        rule.onNodeWithText("Activare mod karaoke").assertIsDisplayed()
        rule.onNodeWithTag("karaoke").assertIsDisplayed()
    }

    @Test
    fun biggerTextButtonStepsByFour() {
        var font = 0
        panel(plain, font = 32, onFont = { font = it })
        rule.onNodeWithContentDescription("Text mai mare").performClick()
        assertEquals(36, font)
    }

    @Test
    fun searchAgainOnEditedLyricsAsksFirst() {
        var searched = false
        panel(plain, onSearch = { searched = true }, edited = true)
        rule.onNodeWithText("Caută din nou versurile").performClick()
        rule.onNodeWithText("Înlocuiești versurile?").assertIsDisplayed()
        assertEquals(false, searched)
        rule.onNodeWithText("Înlocuiește").performClick()
        assertTrue(searched)
    }

    @Test
    fun lyricsNotFoundCanBeSearchedByHand() {
        var asked: Pair<String?, String>? = null
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(
                    LyricsUi.Message("Nu am găsit versurile acestei melodii."), 32, false, -1, {}, {}, {}, {},
                    manualGuess = { ro.cristiancasapu.karaoke.lyrics.TitleGuess("Cargo", "Ploaia (live)") },
                    onManualSearch = { a, t -> asked = a to t },
                )
            }
        }
        rule.onNodeWithText("Caută manual").performClick()
        rule.onNodeWithText("Ploaia (live)").performTextReplacement("Daca ploaia s-ar opri")
        rule.onNodeWithText("Caută").performClick()
        assertEquals("Cargo" to "Daca ploaia s-ar opri", asked)
    }

    @Test
    fun manualSearchOnEditedLyricsOnlyOpensTheVersions() {
        var asked = false
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(LyricsUi.Shown(plain, true), 32, false, -1, {}, {}, {}, {},
                    manualGuess = { ro.cristiancasapu.karaoke.lyrics.TitleGuess(null, "Ploaia") },
                    onManualSearch = { _, _ -> asked = true })
            }
        }
        rule.onNodeWithText("Caută manual").performClick()
        rule.onNodeWithText("Caută").performClick()
        assertTrue(asked) // nothing is replaced yet: the owner still picks a version
    }

    private fun version(id: String, artist: String?, synced: Boolean, text: String) = ro.cristiancasapu.karaoke.lyrics.ApiVersion(
        id = id, artist = artist, title = "Ploaia", same_artist = artist == "Cargo",
        preview = text.lines().take(4).joinToString("\n"),
        lyrics = ro.cristiancasapu.karaoke.lyrics.ApiLyrics(source = if (synced) "lrclib" else "versuri_org", synced = synced, text = text),
    )

    @Test
    fun versionsArePreviewedAndTheChosenOneSaved() {
        var chosen: String? = null
        var closed = false
        val list = listOf(version("1", "Cargo", true, "Dacă ploaia s-ar opri\nȘi cerul"), version("2", null, false, "Altă variantă\ncântată"))
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(
                    LyricsUi.Versions(list, LyricsUi.Shown(plain, false)), 32, false, -1, {}, {}, {}, {},
                    versions = VersionActions(choose = { chosen = it.id }, close = { closed = true }),
                )
            }
        }
        rule.onNodeWithText("Variante găsite: 2").assertIsDisplayed()
        rule.onNodeWithText("Artist necunoscut").assertIsDisplayed()
        rule.onNodeWithText("LRCLIB · cu timpi · același artist").assertIsDisplayed()
        rule.onNodeWithText("Artist necunoscut").performClick()
        rule.onNodeWithText("Salvează aceste versuri").performClick()
        assertEquals("2", chosen)
        rule.onNodeWithText("Renunță").performClick()
        assertTrue(closed)
    }

    @Test
    fun choosingAVersionOverEditedLyricsAsksFirst() {
        var chosen = false
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(
                    LyricsUi.Versions(listOf(version("1", "Cargo", false, "Un vers")), LyricsUi.Shown(plain, true)),
                    32, false, -1, {}, {}, {}, {}, versions = VersionActions(choose = { chosen = true }),
                )
            }
        }
        rule.onNodeWithText("Cargo").performClick()
        rule.onNodeWithText("Salvează aceste versuri").performClick()
        rule.onNodeWithText("Înlocuiești versurile?").assertIsDisplayed()
        assertEquals(false, chosen)
        rule.onNodeWithText("Înlocuiește").performClick()
        assertTrue(chosen)
    }

    @Test
    fun nothingFoundSuggestsAnArtistAndATitle() {
        var searched: ro.cristiancasapu.karaoke.lyrics.TitleGuess? = null
        var asked: Pair<String?, String>? = null
        val g = ro.cristiancasapu.karaoke.lyrics.TitleGuess("Fadubibi Vepuvisi", "Sazi ca la Volorafi")
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(
                    LyricsUi.Suggest(g), 32, false, -1, {}, {}, {}, {},
                    onManualSearch = { a, t -> asked = a to t },
                    versions = VersionActions(search = { searched = it }),
                )
            }
        }
        rule.onNodeWithText("Fadubibi Vepuvisi – Sazi ca la Volorafi").assertIsDisplayed()
        rule.onNodeWithText("Caută versurile").performClick()
        assertEquals(g, searched)
        rule.onNodeWithText("Corectează").performClick()
        rule.onNodeWithText("Sazi ca la Volorafi").performTextReplacement("Hora de la Romanati")
        rule.onNodeWithText("Caută").performClick()
        assertEquals("Constantin Enceanu" to "Hora de la Romanati", asked)
    }

    @Test
    fun aboutShowsTheDedication() {
        rule.setContent { KaraokeTheme { AboutScreen(firstTime = true, onClose = {}) } }
        rule.onNodeWithText("Dedicată lui Paul Untaru").assertIsDisplayed()
        rule.onNodeWithText("Cu drag, Cristian").assertExists()
    }

    @Test
    fun editorSavesFixedLineAndKeepsTimes() {
        var saved: Lyrics? = null
        rule.setContent { KaraokeTheme { EditorScreen(Lyrics(true, listOf(LrcLine(1000, "Esti"), LrcLine(2000, "aici")), "Esti\naici"), 32, { saved = it }, {}) } }
        rule.onNodeWithText("Esti").performTextReplacement("Ești")
        rule.onNodeWithText("Salvează").performClick()
        assertEquals(listOf("Ești", "aici"), saved!!.lines.map { it.text })
        assertEquals(listOf(1000L, 2000L), saved!!.lines.map { it.timeMs })
    }

    @Test
    fun negativeScreenFollowsTheStages() {
        var started = ""
        var savedIn: java.io.File? = null
        var stage by androidx.compose.runtime.mutableStateOf<ro.cristiancasapu.karaoke.negative.NegStage?>(null)
        rule.setContent {
            KaraokeTheme { NegativeScreen(
                "https://youtu.be/abc", stage, hasServer = true,
                dest = java.io.File("/s/Music/Pop românesc"), roots = listOf(java.io.File("/s/Music")),
                onStart = { link, dir -> started = link; savedIn = dir }, onPlay = {}, onBack = {},
            ) }
        }
        rule.onNodeWithText("Salvez în: Pop românesc").assertIsDisplayed()
        rule.onNodeWithText("Fă negativul").performClick()
        assertEquals("https://youtu.be/abc", started)
        assertEquals(java.io.File("/s/Music/Pop românesc"), savedIn)
        stage = ro.cristiancasapu.karaoke.negative.NegStage.Separating(40)
        rule.onNodeWithText("Scot vocea… 40%").assertIsDisplayed()
        rule.onNodeWithText("Fă negativul").assertIsNotEnabled()
        stage = ro.cristiancasapu.karaoke.negative.NegStage.Done(java.io.File("/m/Negative/Cargo - Ploaia (negativ).m4a"))
        rule.onNodeWithText("Cântă acum").assertIsDisplayed()
    }

    @Test
    fun negativeNeedsTheServer() {
        rule.setContent { KaraokeTheme { NegativeScreen("x", null, hasServer = false, dest = java.io.File("/s/Music"), roots = emptyList(), onStart = { _, _ -> }, onPlay = {}, onBack = {}) } }
        rule.onNodeWithText("Fă negativul").assertIsNotEnabled()
    }
}
