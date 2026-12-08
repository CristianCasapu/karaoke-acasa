package ro.cristiancasapu.karaoke.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.lyrics.ApiLine
import ro.cristiancasapu.karaoke.lyrics.ApiLyrics
import ro.cristiancasapu.karaoke.lyrics.ApiVersion
import ro.cristiancasapu.karaoke.lyrics.Lyrics
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

/** #54, D-0007: the window "Alege versurile": a few verses of each version, with title and author; one is chosen. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land")
class VersionsWindowTest {
    @get:Rule val rule = createComposeRule()

    private val long = (1..12).joinToString("\n") { "Versul numărul $it" }

    private fun version(
        id: String, title: String?, artist: String?, text: String, synced: Boolean = false, same: Boolean = false,
        lyricist: List<String> = emptyList(), creditsSource: String? = "page", stanzas: String? = null, source: String = "genius",
    ) = ApiVersion(
        id = id, artist = artist, title = title, same_artist = same,
        preview = text.lines().filter { it.isNotBlank() }.take(4).joinToString("\n"),
        lyrics = ApiLyrics(
            source = source, synced = synced,
            lines = if (synced) text.lines().filter { it.isNotBlank() }.mapIndexed { i, l -> ApiLine(i * 2.0, i * 2.0 + 1.5, l) } else emptyList(),
            text = text,
            stanzas = stanzas?.let { Json.parseToJsonElement(it) },
            lyricist = lyricist.takeIf { it.isNotEmpty() }?.let { l -> JsonArray(l.map { JsonPrimitive(it) }) },
            credits_source = creditsSource?.let { JsonPrimitive(it) },
        ),
    )

    private val first = version("1", "Zefirul", "Lumenar", long, synced = true, same = true, lyricist = listOf("Ion Pădureanu", "Ana Vale"), source = "lrclib")
    private val second = version(
        "2", "Zefirul (altă variantă)", null, "Un vers\nAlt vers\n\nCântă cu mine\nPână în zori",
        stanzas = """[{"kind":"verse","lines":["Un vers","Alt vers"]},{"kind":"chorus","lines":["Cântă cu mine","Până în zori"]}]""",
    )

    private var chosen: String? = null
    private var dismissed = false

    private fun window(list: List<ApiVersion> = listOf(first, second), replacesEdited: Boolean = false) = rule.setContent {
        KaraokeTheme { VersionsWindow(list, replacesEdited, onChoose = { chosen = it.id }, onDismiss = { dismissed = true }) }
    }

    @Test
    fun eachVersionShowsTitleArtistLyricistAndPreview() {
        window()
        rule.onNodeWithText("Alege versurile").assertIsDisplayed()
        rule.onNodeWithText("Zefirul – Lumenar").assertIsDisplayed()
        rule.onNodeWithText("Versuri: Ion Pădureanu, Ana Vale").assertIsDisplayed()
        rule.onNodeWithText("cu timpi · același artist · LRCLIB").assertIsDisplayed()
        rule.onNodeWithText("Versul numărul 1\nVersul numărul 2\nVersul numărul 3\nVersul numărul 4").assertIsDisplayed()
        rule.onNodeWithText("Zefirul (altă variantă) – Artist necunoscut").assertExists()
        rule.onNodeWithText("Genius").assertExists()
        // Only the version that names who wrote the verses has the row.
        assertEquals(1, rule.onAllNodesWithText("Versuri:", substring = true).fetchSemanticsNodes().size)
    }

    /** D-0010: a name the AI guessed is shown only in "Detalii", marked as probable: never here as a fact. */
    @Test
    fun aGuessedLyricistIsNotShown() {
        window(listOf(version("1", "Zefirul", "Lumenar", "Un vers", lyricist = listOf("Poate Cineva"), creditsSource = "ai"), second))
        rule.onNodeWithText("Zefirul – Lumenar").assertIsDisplayed()
        rule.onNodeWithText("Poate Cineva", substring = true).assertDoesNotExist()
    }

    @Test
    fun aTapShowsTheWholeVersionAndSaveChoosesIt() {
        window()
        rule.onNodeWithText("Zefirul – Lumenar").performClick()
        rule.onNodeWithTag("version_full").assertIsDisplayed()
        rule.onNodeWithTag("version_full").performScrollToNode(hasText("Versul numărul 12"))
        rule.onNodeWithText("Versul numărul 12").assertIsDisplayed()
        rule.onNodeWithText("Salvează aceste versuri").performClick()
        assertEquals("1", chosen)
    }

    @Test
    fun theWholeVersionMarksTheChorus() {
        window()
        rule.onNodeWithText("Zefirul (altă variantă) – Artist necunoscut").performClick()
        rule.onNodeWithText("Refren").assertIsDisplayed()
        rule.onNodeWithText("Cântă cu mine").assertIsDisplayed()
    }

    @Test
    fun backToTheListFromAWholeVersion() {
        window()
        rule.onNodeWithText("Zefirul – Lumenar").performClick()
        rule.onNodeWithText("Înapoi la listă").performClick()
        rule.onNodeWithTag("versions").assertIsDisplayed()
        rule.onNodeWithTag("version_full").assertDoesNotExist()
        assertEquals(null, chosen)
        assertEquals(false, dismissed)
    }

    @Test
    fun renuntaDismisses() {
        window()
        rule.onNodeWithText("Renunță").performClick()
        assertTrue(dismissed)
        assertEquals(null, chosen)
    }

    @Test
    fun savingOverEditedLyricsAsksFirst() {
        window(replacesEdited = true)
        rule.onNodeWithText("Zefirul – Lumenar").performClick()
        rule.onNodeWithText("Salvează aceste versuri").performClick()
        rule.onNodeWithText("Înlocuiești versurile?").assertIsDisplayed()
        assertEquals(null, chosen)
        rule.onNodeWithText("Înlocuiește").performClick()
        assertEquals("1", chosen)
    }

    /** The server's limit: five names of a hundred letters. The card grows; the row is whole, inside the window. */
    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun aLongLyricistWraps() {
        val names = (1..5).map { n -> "Nume$n " + "a".repeat(94) }
        window(listOf(version("1", "Un titlu destul de lung ca să nu încapă pe un singur rând de telefon", "Formația cu un nume foarte lung", "Un vers", lyricist = names), second))
        val row = rule.onNodeWithText("Versuri: " + names.joinToString(", ")).fetchSemanticsNode()
        val win = rule.onNodeWithTag("versions_window").fetchSemanticsNode().boundsInRoot
        val line = with(rule.density) { 24.dp.toPx() }
        assertTrue("rândul nu s-a rupt: ${row.size}", row.size.height > 3 * line)
        assertTrue("iese din fereastră: ${row.boundsInRoot} / $win", row.boundsInRoot.left >= win.left && row.boundsInRoot.right <= win.right)
        val title = rule.onNodeWithText("Un titlu destul de lung", substring = true).fetchSemanticsNode()
        assertTrue("titlul nu s-a rupt", title.size.height > 1.5f * line)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun buttonsAreAtLeast56dp() {
        window()
        rule.assertAllClickablesAtLeast()
        rule.onNodeWithText("Zefirul – Lumenar").performClick()
        rule.assertAllClickablesAtLeast()
    }

    /** A narrow screen gives the window everything; a tablet keeps it a window, at most 720 dp wide. */
    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun onAPhoneTheWindowTakesTheScreen() {
        window()
        val w = rule.onNodeWithTag("versions_window").fetchSemanticsNode().size
        assertEquals(with(rule.density) { 360.dp.roundToPx() }, w.width)
    }

    @Test
    fun onATabletTheWindowIsAtMost720Wide() {
        window()
        val w = rule.onNodeWithTag("versions_window").fetchSemanticsNode().size
        assertEquals(with(rule.density) { 720.dp.roundToPx() }, w.width)
        assertEquals(with(rule.density) { 720.dp.roundToPx() }, w.height) // 90% of 800
    }

    private val plain = Lyrics(false, emptyList(), "Primul vers\n\nAl doilea vers")

    @Test
    fun theWindowGoesWhenTheStateLeavesVersions() {
        val state = mutableStateOf<LyricsUi>(LyricsUi.Versions(listOf(first, second), LyricsUi.Shown(plain, false), open = true))
        rule.setContent { KaraokeTheme { LyricsPanel(state.value, 32, false, -1, {}, {}, {}, {}) } }
        rule.onNodeWithTag("versions_window").assertIsDisplayed()
        rule.runOnIdle { state.value = LyricsUi.Loading }
        rule.onNodeWithTag("versions_window").assertDoesNotExist()
    }

    /** The lyrics the song has stay on screen under the window, and come back when it closes. */
    @Test
    fun theSongsLyricsStayUnderTheWindow() {
        var closed = false
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(
                    LyricsUi.Versions(listOf(first, second), LyricsUi.Shown(plain, false)), 32, false, -1, {}, {}, {}, {},
                    versions = VersionActions(close = { closed = true }),
                )
            }
        }
        rule.onNodeWithText("Primul vers").assertExists()
        rule.onNodeWithText("Renunță").performClick()
        assertTrue(closed)
    }

    /** Owner, 2026-12-08: a lone version found only by its title is chosen too; the window says it is the only one. */
    @Test
    fun aLoneVersionSaysItIsTheOnlyOne() {
        window(listOf(second))
        rule.onNodeWithText("Alege versurile").assertIsDisplayed()
        rule.onNodeWithText("Am găsit o singură variantă. Atinge-o ca s-o vezi întreagă și salveaz-o dacă e a negativului tău.").assertIsDisplayed()
        rule.onNodeWithText("Zefirul (altă variantă) – Artist necunoscut").performClick()
        rule.onNodeWithText("Salvează aceste versuri").performClick()
        assertEquals("2", chosen)
    }
}
