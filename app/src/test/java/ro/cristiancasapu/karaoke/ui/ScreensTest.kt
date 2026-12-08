package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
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
    fun shownLyricsHaveTheWholePanelWithoutButtons() {
        panel(plain)
        rule.onNodeWithText("Primul vers").assertIsDisplayed()
        rule.onNodeWithText("Caută din nou versurile").assertDoesNotExist()
        rule.onNodeWithContentDescription("Text mai mare").assertDoesNotExist()
    }

    @Test
    fun buttonsStayWhenTheLyricsWereNotFound() {
        rule.setContent { KaraokeTheme { LyricsPanel(LyricsUi.Message("Nu am găsit versurile acestei melodii."), 32, false, -1, {}, {}, {}, {}) } }
        rule.onNodeWithText("Caută manual").assertIsDisplayed()
        rule.onNodeWithText("Caută din nou versurile").assertIsDisplayed()
    }

    /** Owner: every song gets lyrics; the app never ends on "Nu am găsit", it shows the ways on (#47). */
    @Test
    fun aSearchWithoutResultShowsTheWaysOnNotANotFound() {
        rule.setContent { KaraokeTheme { LyricsPanel(LyricsUi.Suggest(ro.cristiancasapu.karaoke.lyrics.TitleGuess("Orizont", "Norii tăi")), 32, false, -1, {}, {}, {}, {}) } }
        rule.onNodeWithText("Nu am găsit", substring = true).assertDoesNotExist()
        rule.onNodeWithText("Hai să le căutăm altfel").assertIsDisplayed()
        rule.onNodeWithText("Orizont – Norii tăi").assertIsDisplayed()
        // The names shown were already searched: correcting them leads, searching again is the second way.
        rule.onNodeWithText("Corectează numele").assertIsDisplayed()
        rule.onNodeWithText("Caută din nou").assertIsDisplayed()
        assertTrue(rule.onNodeWithText("Corectează numele").fetchSemanticsNode().boundsInRoot.top <
            rule.onNodeWithText("Caută din nou").fetchSemanticsNode().boundsInRoot.top)
    }

    /** Owner, 2026-12-07: a long verse continues on the next row at the same size; no "…", nothing shrunk. */
    @Test
    @org.robolectric.annotation.Config(qualifiers = "ro-w411dp-h891dp-port-420dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun aLongVerseWrapsAtTheSameSize() {
        val verse = "Am mers pe drumul lung din vale până sus la casa noastră de pe deal"
        rule.setContent { KaraokeTheme { LyricsPanel(LyricsUi.Shown(Lyrics(false, emptyList(), "Scurt\n$verse"), false), 40, false, -1, {}, {}, {}, {}) } }
        fun layout(text: String): androidx.compose.ui.text.TextLayoutResult {
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            rule.onNodeWithText(text).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
            return layouts.first()
        }
        rule.waitForIdle()
        val long = layout(verse)
        assertTrue("rânduri: ${long.lineCount}", long.lineCount >= 2)
        assertTrue("tăiat", !long.hasVisualOverflow)
        assertEquals(layout("Scurt").layoutInput.style.fontSize, long.layoutInput.style.fontSize)
    }

    @Test
    @org.robolectric.annotation.Config(qualifiers = "w360dp-h640dp-port")
    fun textPreviewLinesDoNotOverlapAtTheLargestSize() {
        rule.setContent {
            KaraokeTheme {
                SettingsScreen(
                    ro.cristiancasapu.karaoke.settings.Prefs(fontSp = 64), onBack = {}, onSaveServer = { _, _ -> }, onCheck = { _, _ -> "" },
                    onFont = {}, onAddRoot = {}, onRemoveRoot = {},
                )
            }
        }
        // Each line of the preview needs at least 64 x 1.2 dp, or wrapped lines are drawn over each other.
        val node = rule.onNodeWithText("Așa arată versurile").fetchSemanticsNode()
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        node.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        val lines = layouts.first().lineCount
        val h = node.size.height
        with(rule.density) { assertTrue("preview ${h.toDp()} for $lines lines", h.toDp() >= (lines * 64 * 1.2f).dp) }
    }

    @Test
    fun aspectSectionComesFirstWithSizeShareAndTextSize() {
        var step: ro.cristiancasapu.karaoke.ui.theme.UiStep? = null
        rule.setContent {
            KaraokeTheme {
                SettingsScreen(
                    ro.cristiancasapu.karaoke.settings.Prefs(), onBack = {}, onSaveServer = { _, _ -> }, onCheck = { _, _ -> "" },
                    onFont = {}, onAddRoot = {}, onRemoveRoot = {}, onUiSize = { step = it },
                )
            }
        }
        rule.onNodeWithText("Aspect").assertIsDisplayed()
        rule.onNodeWithText("Mărimea butoanelor").assertIsDisplayed()
        listOf("Mici", "Medii", "Mari", "Foarte mari").forEach { rule.onNodeWithText(it).assertExists() }
        rule.onNodeWithText("Spațiul versurilor: 60%").assertExists()
        rule.onNodeWithText("Mărimea textului versurilor", substring = true).assertExists()
        // "Aspect" sits above the server section.
        val aspect = rule.onNodeWithText("Aspect").fetchSemanticsNode().boundsInRoot.top
        val server = rule.onNodeWithText("Adresa serverului", substring = true).fetchSemanticsNode().boundsInRoot.top
        assertTrue(aspect < server)
        rule.onNodeWithText("Mari").performClick()
        assertEquals(ro.cristiancasapu.karaoke.ui.theme.UiStep.LARGE, step)
    }

    @Test
    fun manualSearchFromTheMenuOnEditedLyricsOnlyOpensTheVersions() {
        // The ⋮ menu's "Caută manual" opens the panel's dialog through the shared LyricsDialogs. (A text field in a
        // dialog over the whole player never idles under Robolectric, before this change too: tested at panel level.)
        var asked = false
        val dialogs = LyricsDialogs()
        val state = LyricsUi.Shown(plain, true)
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(state, 32, false, -1, {}, {}, {}, {},
                    manualGuess = { ro.cristiancasapu.karaoke.lyrics.TitleGuess(null, "Zefirul") },
                    onManualSearch = { _, _ -> asked = true }, dialogs = dialogs)
            }
        }
        val actions = lyricsActions(state, dialogs, {}, {}, { ro.cristiancasapu.karaoke.lyrics.TitleGuess(null, "Zefirul") }, VersionActions())
        rule.runOnIdle { actions.manual!!.invoke() }
        rule.onNodeWithText("Caută").performClick()
        assertTrue(asked) // nothing is replaced yet: the owner still picks a version
    }

    // ---- #54: stanzas on screen, the chorus marked ----

    private val V = ro.cristiancasapu.karaoke.lyrics.StanzaKind.VERSE
    private val C = ro.cristiancasapu.karaoke.lyrics.StanzaKind.CHORUS
    private fun stanza(kind: ro.cristiancasapu.karaoke.lyrics.StanzaKind, first: Int, count: Int) = ro.cristiancasapu.karaoke.lyrics.Stanza(kind, first, count)
    private val withChorus = Lyrics(
        false, emptyList(), "Strofa unu\nMerge mai departe\n\nCântă cu mine\nPână în zori\n\nStrofa doi\nSe apropie seara\n\nCântă cu mine\nPână în zori",
        stanzas = listOf(stanza(V, 0, 2), stanza(C, 2, 2), stanza(V, 4, 2), stanza(C, 6, 2)),
    )
    private val syncedWithChorus = Lyrics(
        true, listOf("Unu", "Doi", "Trei", "Patru", "Refrenul începe", "Refrenul se termină").mapIndexed { i, t -> LrcLine(i * 2000L, t) },
        "Unu\nDoi\nTrei\nPatru\nRefrenul începe\nRefrenul se termină", stanzas = listOf(stanza(V, 0, 4), stanza(C, 4, 2)),
    )

    private fun styleOf(text: String): androidx.compose.ui.text.TextStyle {
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        rule.onAllNodesWithText(text)[0].fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        return layouts.first().layoutInput.style
    }

    @Test
    fun theChorusHasItsLabel() {
        panel(withChorus)
        assertEquals(2, rule.onAllNodesWithText("Refren").fetchSemanticsNodes().size)
        // The chorus is written out each time it is sung.
        assertEquals(2, rule.onAllNodesWithText("Cântă cu mine").fetchSemanticsNodes().size)
        rule.onNodeWithText("Strofa doi").assertIsDisplayed()
    }

    @Test
    fun lyricsWithoutStructureHaveNoLabel() {
        panel(plain)
        rule.onNodeWithText("Primul vers").assertIsDisplayed()
        assertEquals(0, rule.onAllNodesWithText("Refren").fetchSemanticsNodes().size)
    }

    /** The chorus stands apart: its verses start 12 dp further in, beside the bar. */
    @Test
    fun chorusVersesStandApartFromTheOthers() {
        panel(withChorus)
        val verse = rule.onNodeWithText("Strofa unu").fetchSemanticsNode().boundsInRoot.left
        val chorus = rule.onAllNodesWithText("Cântă cu mine")[0].fetchSemanticsNode().boundsInRoot.left
        assertEquals(with(rule.density) { 12.dp.toPx() }, chorus - verse, 1f)
    }

    /** The label follows the size of the lyrics, but is never smaller than the smallest lyrics (18 sp). */
    @Test
    fun theChorusLabelIsNeverSmallerThan18sp() {
        panel(withChorus, font = 18)
        assertEquals(18f, styleOf("Refren").fontSize.value, 0.01f)
    }

    @Test
    fun theChorusLabelGrowsWithTheLyrics() {
        panel(withChorus, font = 40)
        assertEquals(24f, styleOf("Refren").fontSize.value, 0.01f)
    }

    /** Karaoke counts verses, the screen has more rows (labels, gaps): the lit one is still the verse being sung. */
    @Test
    fun karaokeHighlightsTheRightVerseAfterALabel() {
        rule.setContent { KaraokeTheme { LyricsPanel(LyricsUi.Shown(syncedWithChorus, false), 32, true, 4, {}, {}, {}, {}) } }
        assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, styleOf("Refrenul începe").fontWeight)
        assertEquals(androidx.compose.ui.text.font.FontWeight.Normal, styleOf("Refrenul se termină").fontWeight)
        assertEquals(androidx.compose.ui.text.font.FontWeight.Normal, styleOf("Patru").fontWeight)
    }

    @Test
    fun plainLyricsHaveNoKaraokeSwitch() {
        panel(plain)
        rule.onNodeWithText("Primul vers").assertIsDisplayed()
        rule.onNodeWithText("Activare mod karaoke").assertDoesNotExist()
    }

    @Test
    fun lyricsNotFoundCanBeSearchedByHand() {
        var asked: Pair<String?, String>? = null
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(
                    LyricsUi.Message("Nu am găsit versurile acestei melodii."), 32, false, -1, {}, {}, {}, {},
                    manualGuess = { ro.cristiancasapu.karaoke.lyrics.TitleGuess("Lumenar", "Zefirul (live)") },
                    onManualSearch = { a, t -> asked = a to t },
                )
            }
        }
        rule.onNodeWithText("Caută manual").performClick()
        rule.onNodeWithText("Zefirul (live)").performTextReplacement("Daca zefirul s-ar opri")
        rule.onNodeWithText("Caută").performClick()
        assertEquals("Lumenar" to "Daca zefirul s-ar opri", asked)
    }

    private fun version(id: String, artist: String?, synced: Boolean, text: String) = ro.cristiancasapu.karaoke.lyrics.ApiVersion(
        id = id, artist = artist, title = "Zefirul", same_artist = artist == "Lumenar",
        preview = text.lines().take(4).joinToString("\n"),
        lyrics = ro.cristiancasapu.karaoke.lyrics.ApiLyrics(source = if (synced) "lrclib" else "versuri_org", synced = synced, text = text),
    )

    @Test
    fun versionsArePreviewedAndTheChosenOneSaved() {
        var chosen: String? = null
        var closed = false
        val list = listOf(version("1", "Lumenar", true, "Dacă zefirul s-ar opri\nȘi cerul"), version("2", null, false, "Altă variantă\ncântată"))
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(
                    LyricsUi.Versions(list, LyricsUi.Shown(plain, false)), 32, false, -1, {}, {}, {}, {},
                    versions = VersionActions(choose = { chosen = it.id }, close = { closed = true }),
                )
            }
        }
        rule.onNodeWithText("Alege versurile").assertIsDisplayed()
        rule.onNodeWithText("Zefirul – Artist necunoscut").assertIsDisplayed()
        rule.onNodeWithText("cu timpi · același artist · LRCLIB").assertIsDisplayed()
        rule.onNodeWithText("Zefirul – Artist necunoscut").performClick()
        rule.onNodeWithText("Salvează aceste versuri").performClick()
        assertEquals("2", chosen)
        // The panel's state is the view model's to change: here the window stays, on the version just read.
        rule.onNodeWithText("Înapoi la listă").performClick()
        rule.onNodeWithText("Renunță").performClick()
        assertTrue(closed)
    }

    @Test
    fun choosingAVersionOverEditedLyricsAsksFirst() {
        var chosen = false
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(
                    LyricsUi.Versions(listOf(version("1", "Lumenar", false, "Un vers")), LyricsUi.Shown(plain, true)),
                    32, false, -1, {}, {}, {}, {}, versions = VersionActions(choose = { chosen = true }),
                )
            }
        }
        rule.onNodeWithText("Zefirul – Lumenar").performClick()
        rule.onNodeWithText("Salvează aceste versuri").performClick()
        rule.onNodeWithText("Înlocuiești versurile?").assertIsDisplayed()
        assertEquals(false, chosen)
        rule.onNodeWithText("Înlocuiește").performClick()
        assertTrue(chosen)
    }

    /** #54: "Renunță" on a song without lyrics keeps what was found: a message and the way back to the window. */
    @Test
    @Config(sdk = [35], qualifiers = "ro-w1280dp-h800dp-land") // the count is said by the Romanian rules, as in the app
    fun closedVersionsShowTheReopenButton() {
        var reopened = false
        val list = listOf(version("1", "Lumenar", true, "Dacă zefirul s-ar opri"), version("2", null, false, "Altă variantă"))
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(
                    LyricsUi.Versions(list, null, open = false), 32, false, -1, {}, {}, {}, {},
                    versions = VersionActions(reopen = { reopened = true }),
                )
            }
        }
        rule.onNodeWithTag("versions_window").assertDoesNotExist()
        rule.onNodeWithText("Am găsit 2 variante de versuri.").assertIsDisplayed()
        rule.onNodeWithText("Caută manual").assertIsDisplayed()
        rule.onNodeWithText("Alege versurile (2)").performClick()
        assertTrue(reopened)
    }

    @Test
    fun nothingFoundSuggestsAnArtistAndATitle() {
        var searched: ro.cristiancasapu.karaoke.lyrics.TitleGuess? = null
        var asked: Pair<String?, String>? = null
        val g = ro.cristiancasapu.karaoke.lyrics.TitleGuess("Costel Vlăsceanu", "Hora din Vale")
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(
                    LyricsUi.Suggest(g), 32, false, -1, {}, {}, {}, {},
                    onManualSearch = { a, t -> asked = a to t },
                    versions = VersionActions(search = { searched = it }),
                )
            }
        }
        rule.onNodeWithText("Costel Vlăsceanu – Hora din Vale").assertIsDisplayed()
        rule.onNodeWithText("Caută din nou").performClick()
        assertEquals(g, searched)
        rule.onNodeWithText("Corectează numele").performClick()
        rule.onNodeWithText("Hora din Vale").performTextReplacement("Hora de la Dobrosloveni")
        rule.onNodeWithText("Caută").performClick()
        assertEquals("Costel Vlăsceanu" to "Hora de la Dobrosloveni", asked)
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
        stage = ro.cristiancasapu.karaoke.negative.NegStage.Done(java.io.File("/m/Negative/Lumenar - Zefirul (negativ).m4a"))
        rule.onNodeWithText("Cântă acum").assertIsDisplayed()
    }

    @Test
    fun negativeNeedsTheServer() {
        rule.setContent { KaraokeTheme { NegativeScreen("x", null, hasServer = false, dest = java.io.File("/s/Music"), roots = emptyList(), onStart = { _, _ -> }, onPlay = {}, onBack = {}) } }
        rule.onNodeWithText("Fă negativul").assertIsNotEnabled()
    }

    /** Visual test 2026-12-07: the negative screen spoke of lyrics ("ca să caut versuri"). */
    @Test
    fun negativeWithoutServerTalksAboutNegatives() {
        rule.setContent { KaraokeTheme { NegativeScreen("x", null, hasServer = false, dest = java.io.File("/s/Music"), roots = emptyList(), onStart = { _, _ -> }, onPlay = {}, onBack = {}) } }
        rule.onNodeWithText("Adaugă adresa serverului și tokenul în Setări ca să pot face negativul.").assertIsDisplayed()
    }

    /** Visual test 2026-12-07: "Rezultate: 1 piese". */
    @Test
    @Config(sdk = [35], qualifiers = "ro-w1280dp-h800dp-land")
    fun searchResultsUseRomanianPlurals() {
        val res = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().resources
        assertEquals("Rezultate: o piesă", res.getQuantityString(ro.cristiancasapu.karaoke.R.plurals.search_results, 1, 1))
        assertEquals("Rezultate: 3 piese", res.getQuantityString(ro.cristiancasapu.karaoke.R.plurals.search_results, 3, 3))
        assertEquals("Rezultate: 25 de piese", res.getQuantityString(ro.cristiancasapu.karaoke.R.plurals.search_results, 25, 25))
    }

    @Test
    fun spinnerShowsCurrentTaskText() {
        var opened = false
        val t = ro.cristiancasapu.karaoke.ui.activity.Task(1, ro.cristiancasapu.karaoke.ui.activity.TaskKind.LYRICS, "Caut versurile · Lumenar - Zefirul", null, null, null)
        rule.setContent { KaraokeTheme { ro.cristiancasapu.karaoke.ui.activity.ActivityBar(listOf(t)) { opened = true } } }
        rule.onNodeWithText("Caut versurile · Lumenar - Zefirul").assertIsDisplayed().performClick()
        assertTrue(opened)
    }

    @Test
    fun toastShowsResultAndAction() {
        var action: ro.cristiancasapu.karaoke.ui.activity.DoneAction? = null
        val d = ro.cristiancasapu.karaoke.ui.activity.Done(
            ro.cristiancasapu.karaoke.ui.activity.TaskKind.CLEANUP, "Am redenumit 3 · 0 nesigure · 1 neschimbate", true,
            ro.cristiancasapu.karaoke.ui.activity.DoneAction.Report("b1"),
        )
        rule.setContent { KaraokeTheme { ro.cristiancasapu.karaoke.ui.activity.DoneToast(d, onAction = { action = it }, onDismiss = {}) } }
        rule.onNodeWithText("Am redenumit 3 · 0 nesigure · 1 neschimbate").assertIsDisplayed()
        rule.onNodeWithText("Raport").performClick()
        assertEquals(ro.cristiancasapu.karaoke.ui.activity.DoneAction.Report("b1"), action)
    }

    private val sampleReport = ro.cristiancasapu.karaoke.library.cleanup.Report(
        renamed = 2, unsure = 1, unchanged = 1, tagFailures = 0,
        lines = listOf(
            ro.cristiancasapu.karaoke.library.cleanup.ReportLine("track 01.mp3", "Lumenar - Zefirul - melodie.mp3", ro.cristiancasapu.karaoke.library.cleanup.LineStatus.RENAMED, source = "PROVIDER"),
            ro.cristiancasapu.karaoke.library.cleanup.ReportLine("hora veche.mp3", "Taraf - Hora veche - negativ.mp3", ro.cristiancasapu.karaoke.library.cleanup.LineStatus.UNSURE, source = "AI"),
            ro.cristiancasapu.karaoke.library.cleanup.ReportLine("xyz.mp3", null, ro.cristiancasapu.karaoke.library.cleanup.LineStatus.UNCHANGED, "numele nu poate fi citit"),
        ),
    )


    @Test
    fun reportFiltersUnsure() {
        rule.setContent { KaraokeTheme { ro.cristiancasapu.karaoke.ui.cleanup.CleanupReportScreen(sampleReport, onUndo = {}, onBack = {}) } }
        rule.onNodeWithText("track 01.mp3").assertExists()
        rule.onNodeWithText("Nesigure").performClick()
        rule.onNodeWithText("hora veche.mp3").assertExists()
        rule.onNodeWithText("track 01.mp3").assertDoesNotExist()
        rule.onNodeWithText("xyz.mp3").assertDoesNotExist()
    }

    @Test
    fun reportReasonsAreInRomanianNotCodes() {
        val C = ro.cristiancasapu.karaoke.library.cleanup.Reasons
        val lines = listOf(
            ro.cristiancasapu.karaoke.library.cleanup.ReportLine("lipsa.mp3", null, ro.cristiancasapu.karaoke.library.cleanup.LineStatus.UNCHANGED, C.MISSING, "AI", error = C.MISSING),
            ro.cristiancasapu.karaoke.library.cleanup.ReportLine("x.mp3", "A - B - melodie.mp3", ro.cristiancasapu.karaoke.library.cleanup.LineStatus.RENAMED, C.TAGS_FAILED, "AI", error = "tags: CannotReadException: boom"),
        )
        val r = ro.cristiancasapu.karaoke.library.cleanup.Report(1, 0, 1, 1, lines)
        rule.setContent { KaraokeTheme { ro.cristiancasapu.karaoke.ui.cleanup.CleanupReportScreen(r, onUndo = {}, onBack = {}) } }
        rule.onNodeWithText("Fișierul nu mai există", substring = true).assertExists()
        rule.onNodeWithText("Tag-urile nu au putut fi scrise", substring = true).assertExists()
        rule.onNodeWithText("CannotReadException", substring = true).assertDoesNotExist()
        rule.onNodeWithText("missing", substring = true).assertDoesNotExist()
    }

    private val unsureLine = ro.cristiancasapu.karaoke.library.cleanup.ReportLine(
        "zdob alt cantec.mp3", "Zdob - Alt cantec - melodie.mp3", ro.cristiancasapu.karaoke.library.cleanup.LineStatus.UNSURE, null, "RULES",
        path = "/m/Zdob - Alt cantec - melodie.mp3",
        choices = listOf(
            ro.cristiancasapu.karaoke.library.cleanup.Choice("Zdob", "Alt cantec", "RULES"),
            ro.cristiancasapu.karaoke.library.cleanup.Choice("Altcineva", "Altceva", "AI"),
        ),
    )

    @Test
    fun unsureLineOffersListenAndChoose() {
        var chosen = -1
        val r = ro.cristiancasapu.karaoke.library.cleanup.Report(1, 1, 0, 0, listOf(sampleReport.lines.first(), unsureLine))
        rule.setContent { KaraokeTheme { ro.cristiancasapu.karaoke.ui.cleanup.CleanupReportScreen(r, onUndo = {}, onBack = {}, onChoose = { chosen = it }) } }
        rule.onNodeWithText("Ascultă și alege").performClick()
        assertEquals(1, chosen)
    }

    @Test
    fun chooserPlaysAndSavesThePickedReading() {
        var played = 0
        var saved: Pair<String, String>? = null
        rule.setContent {
            KaraokeTheme {
                ro.cristiancasapu.karaoke.ui.cleanup.ChooseTitleScreen(unsureLine, playing = false, onPlay = { played++ },
                    onSave = { a, t -> saved = a to t }, onBack = {})
            }
        }
        rule.onNodeWithContentDescription("Ascultă").performClick()
        assertEquals(1, played)
        rule.onNodeWithText("Altcineva – Altceva", substring = true).performClick()
        rule.onNodeWithText("Salvează").performClick()
        assertEquals("Altcineva" to "Altceva", saved)
    }

    @Test
    fun chooserLetsTheOwnerTypeTheTitle() {
        var saved: Pair<String, String>? = null
        rule.setContent {
            KaraokeTheme {
                ro.cristiancasapu.karaoke.ui.cleanup.ChooseTitleScreen(unsureLine, playing = true, onPlay = {},
                    onSave = { a, t -> saved = a to t }, onBack = {})
            }
        }
        rule.onNodeWithTag("choose_title").performTextReplacement("Zefirul în luna lui marte")
        rule.onNodeWithText("Salvează").performClick()
        assertEquals("Zdob" to "Zefirul în luna lui marte", saved)
    }

    @Test
    fun undoAsksFirstThenUndoes() {
        var undone = 0
        rule.setContent { KaraokeTheme { ro.cristiancasapu.karaoke.ui.cleanup.CleanupReportScreen(sampleReport, onUndo = { undone++ }, onBack = {}) } }
        rule.onNodeWithText("Anulează această organizare").performClick()
        assertEquals(0, undone)
        rule.onNodeWithText("Da, anulează").performClick()
        assertEquals(1, undone)
    }

    /** Visual test 2026-12-07: on a tablet the ten letters ă…Ț stay on one row (Ț used to wrap alone). */
    @Test @Config(sdk = [35], qualifiers = "w1280dp-h800dp-land")
    fun editorLettersFitOneRowOnTablet() {
        rule.setContent { KaraokeTheme { EditorScreen(Lyrics(false, emptyList(), "un vers"), 32, {}, {}) } }
        val tops = listOf("ă", "â", "î", "ș", "ț", "Ă", "Â", "Î", "Ș", "Ț").map {
            rule.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.top
        }.toSet()
        assertEquals("rows: $tops", 1, tops.size)
    }

    /** Visual test 2026-12-07: the server fields have a section title, like the other sections. */
    @Test
    fun settingsServerHasSectionTitle() {
        rule.setContent {
            KaraokeTheme {
                SettingsScreen(
                    ro.cristiancasapu.karaoke.settings.Prefs(), onBack = {}, onSaveServer = { _, _ -> }, onCheck = { _, _ -> "" },
                    onFont = {}, onAddRoot = {}, onRemoveRoot = {},
                )
            }
        }
        rule.onNodeWithText("Serverul de versuri").assertExists()
    }

    /** Visual test 2026-12-07: the whole "Actualizări automate" row toggles, at least 56 dp high. */
    @Test
    fun autoUpdateRowTogglesAndIsTall() {
        var auto = true
        rule.setContent { KaraokeTheme { AutoUpdateRow(auto) { auto = it } } }
        rule.onNodeWithText("Actualizări automate").performClick()
        assertEquals(false, auto)
        rule.assertAllClickablesAtLeast()
    }


    /** Owner, 2026-12-08: one version waiting is counted as one, in good Romanian. */
    @Test
    fun oneClosedVersionIsCountedAsOne() {
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(
                    LyricsUi.Versions(listOf(version("1", "Lumenar", true, "Dacă zefirul s-ar opri")), null, open = false), 32, false, -1, {}, {}, {}, {},
                    versions = VersionActions(reopen = {}),
                )
            }
        }
        rule.onNodeWithText("Am găsit o variantă de versuri.").assertIsDisplayed()
        rule.onNodeWithText("Alege versurile (1)").assertIsDisplayed()
    }
}
