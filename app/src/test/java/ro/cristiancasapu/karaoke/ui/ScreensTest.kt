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
    fun lyricsButtonsHideWhenTheScreenIsNotTouchedAndComeBackOnATouch() {
        rule.mainClock.autoAdvance = false
        panel(plain)
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithText("Caută din nou versurile").assertIsDisplayed()
        rule.onNodeWithContentDescription("Text mai mare").assertIsDisplayed()
        rule.mainClock.advanceTimeBy(LYRICS_CONTROLS_HIDE_MS + 1_000)
        rule.onNodeWithText("Caută din nou versurile").assertDoesNotExist()
        rule.onNodeWithContentDescription("Text mai mare").assertDoesNotExist()
        rule.onNodeWithText("Primul vers").assertIsDisplayed()
        rule.onNodeWithText("Primul vers").performTouchInput { click() }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Caută din nou versurile").assertIsDisplayed()
        rule.onNodeWithContentDescription("Text mai mare").assertIsDisplayed()
    }

    @Test
    fun aTouchKeepsTheLyricsButtonsUp() {
        rule.mainClock.autoAdvance = false
        panel(plain)
        rule.mainClock.advanceTimeBy(LYRICS_CONTROLS_HIDE_MS - 1_000)
        rule.onNodeWithText("Primul vers").performTouchInput { click() }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(LYRICS_CONTROLS_HIDE_MS - 1_000)
        rule.onNodeWithText("Caută din nou versurile").assertIsDisplayed()
    }

    @Test
    fun buttonsStayWhenTheLyricsWereNotFound() {
        rule.mainClock.autoAdvance = false
        rule.setContent { KaraokeTheme { LyricsPanel(LyricsUi.Message("Nu am găsit versurile acestei melodii."), 32, false, -1, {}, {}, {}, {}) } }
        rule.mainClock.advanceTimeBy(LYRICS_CONTROLS_HIDE_MS + 1_000)
        rule.onNodeWithText("Caută manual").assertIsDisplayed()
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
        val g = ro.cristiancasapu.karaoke.lyrics.TitleGuess("Constantin Enache", "Hora ca la Craiova")
        rule.setContent {
            KaraokeTheme {
                LyricsPanel(
                    LyricsUi.Suggest(g), 32, false, -1, {}, {}, {}, {},
                    onManualSearch = { a, t -> asked = a to t },
                    versions = VersionActions(search = { searched = it }),
                )
            }
        }
        rule.onNodeWithText("Constantin Enache – Hora ca la Craiova").assertIsDisplayed()
        rule.onNodeWithText("Caută versurile").performClick()
        assertEquals(g, searched)
        rule.onNodeWithText("Corectează").performClick()
        rule.onNodeWithText("Hora ca la Craiova").performTextReplacement("Hora de la Dobrosloveni")
        rule.onNodeWithText("Caută").performClick()
        assertEquals("Constantin Enache" to "Hora de la Dobrosloveni", asked)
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

    @Test
    fun spinnerShowsCurrentTaskText() {
        var opened = false
        val t = ro.cristiancasapu.karaoke.ui.activity.Task(1, ro.cristiancasapu.karaoke.ui.activity.TaskKind.LYRICS, "Caut versurile · Cargo - Ploaia", null, null, null)
        rule.setContent { KaraokeTheme { ro.cristiancasapu.karaoke.ui.activity.ActivityBar(listOf(t)) { opened = true } } }
        rule.onNodeWithText("Caut versurile · Cargo - Ploaia").assertIsDisplayed().performClick()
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
            ro.cristiancasapu.karaoke.library.cleanup.ReportLine("track 01.mp3", "Cargo - Ploaia - melodie.mp3", ro.cristiancasapu.karaoke.library.cleanup.LineStatus.RENAMED, source = "PROVIDER"),
            ro.cristiancasapu.karaoke.library.cleanup.ReportLine("hora veche.mp3", "Taraf - Hora veche - negativ.mp3", ro.cristiancasapu.karaoke.library.cleanup.LineStatus.UNSURE, source = "AI"),
            ro.cristiancasapu.karaoke.library.cleanup.ReportLine("xyz.mp3", null, ro.cristiancasapu.karaoke.library.cleanup.LineStatus.UNCHANGED, "numele nu poate fi citit"),
        ),
    )

    @Test
    fun bannerStartsManualCleanup() {
        var started = false
        rule.setContent { KaraokeTheme { ro.cristiancasapu.karaoke.ui.cleanup.CleanupBanner(412) { started = true } } }
        rule.onNodeWithText("Curăță numele: 412 fișiere de pus în ordine").assertIsDisplayed()
        rule.onNodeWithText("Pornește").performClick()
        assertTrue(started)
    }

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
        rule.onNodeWithTag("choose_title").performTextReplacement("Ploaia în luna lui marte")
        rule.onNodeWithText("Salvează").performClick()
        assertEquals("Zdob" to "Ploaia în luna lui marte", saved)
    }

    @Test
    fun undoAsksFirstThenUndoes() {
        var undone = 0
        rule.setContent { KaraokeTheme { ro.cristiancasapu.karaoke.ui.cleanup.CleanupReportScreen(sampleReport, onUndo = { undone++ }, onBack = {}) } }
        rule.onNodeWithText("Anulează această curățenie").performClick()
        assertEquals(0, undone)
        rule.onNodeWithText("Da, anulează").performClick()
        assertEquals(1, undone)
    }

    @Test
    fun settingsListsBatchesWithDateAndKind() {
        val t = 1_796_620_200_000L
        val batches = listOf(
            ro.cristiancasapu.karaoke.library.cleanup.JournalSummary("a", true, t, 12, true),
            ro.cristiancasapu.karaoke.library.cleanup.JournalSummary("b", false, t, 3, true),
        )
        var undone: String? = null
        rule.setContent {
            KaraokeTheme { ro.cristiancasapu.karaoke.ui.cleanup.CleanupSettings(true, {}, {}, batches) { undone = it } }
        }
        val date = ro.cristiancasapu.karaoke.ui.cleanup.CleanupFormat.date(t)
        rule.onNodeWithText("$date · 12 fișiere · pornită de tine").assertExists()
        rule.onNodeWithText("$date · 3 fișiere · automată").assertExists()
        rule.onAllNodesWithText("Anulează")[1].performClick()
        rule.onNodeWithText("Da, anulează").performClick()
        assertEquals("b", undone)
    }
}
