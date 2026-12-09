package ro.cristiancasapu.karaoke.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.library.Entry
import ro.cristiancasapu.karaoke.library.Sort
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.lyrics.LrcLine
import ro.cristiancasapu.karaoke.lyrics.Lyrics
import ro.cristiancasapu.karaoke.player.NowPlaying
import ro.cristiancasapu.karaoke.settings.Prefs
import ro.cristiancasapu.karaoke.ui.activity.Task
import ro.cristiancasapu.karaoke.ui.activity.TaskKind
import ro.cristiancasapu.karaoke.ui.cleanup.OrganizeScreen
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import ro.cristiancasapu.karaoke.ui.theme.LocalUiSize
import ro.cristiancasapu.karaoke.ui.theme.UiSize
import ro.cristiancasapu.karaoke.ui.theme.UiStep
import java.io.File

/** Spec 5.5: every other screen has the same margins, 24 dp between sections, at most 640 dp wide, actions docked. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ScreenLayoutTest {
    @get:Rule val rule = createComposeRule()

    private val screens: Map<String, @Composable () -> Unit> = mapOf(
        "settings" to { SettingsScreen(Prefs(), onBack = {}, onSaveServer = { _, _ -> }, onCheck = { _, _ -> "" }, onFont = {}, onAddRoot = {}, onRemoveRoot = {}) },
        "about" to { AboutScreen(firstTime = false, onClose = {}) },
        "negative" to { NegativeScreen("", null, true, File("/s/Music"), listOf(File("/s/Music")), { _, _ -> }, {}, {}) },
        "organize" to { OrganizeScreen(12, false, true, {}, {}, emptyList(), {}, {}, {}) },
    )

    private fun show(name: String) = rule.setContent { KaraokeTheme { screens.getValue(name)() } }

    private fun contentWidth() = with(rule.density) {
        rule.onNodeWithTag("screen-content", useUnmergedTree = true).fetchSemanticsNode().size.width.toDp()
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land")
    fun settingsUseAtMost640dpOnTablet() { show("settings"); assertTrue("${contentWidth()}", contentWidth() <= 640.dp) }

    @Test @Config(qualifiers = "w1280dp-h800dp-land")
    fun aboutUsesAtMost640dpOnTablet() { show("about"); assertTrue("${contentWidth()}", contentWidth() <= 640.dp) }

    @Test @Config(qualifiers = "w1280dp-h800dp-land")
    fun negativeUsesAtMost640dpOnTablet() { show("negative"); assertTrue("${contentWidth()}", contentWidth() <= 640.dp) }

    @Test @Config(qualifiers = "w1280dp-h800dp-land")
    fun organizeUsesAtMost640dpOnTablet() { show("organize"); assertTrue("${contentWidth()}", contentWidth() <= 640.dp) }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun settingsTargetsAt56() { show("settings"); rule.assertAllClickablesAtLeast() }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun aboutTargetsAt56() { show("about"); rule.assertAllClickablesAtLeast() }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun negativeTargetsAt56() { show("negative"); rule.assertAllClickablesAtLeast() }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun organizeTargetsAt56() { show("organize"); rule.assertAllClickablesAtLeast() }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun editorSaveIsDockedAtTheBottom() {
        rule.setContent { KaraokeTheme { EditorScreen(Lyrics(true, listOf(LrcLine(1000, "Unu")), "Unu"), 32, {}, {}) } }
        rule.onNode(hasText("Salvează") and hasAnyAncestor(hasTestTag("screen-bottom"))).assertExists()
        rule.assertAllClickablesAtLeast()
    }

    /** Final review #5: with the keyboard up while a line is edited, find/replace and the hint make room for the lines. */
    private fun editorWithKeyboard() = rule.setContent {
        KaraokeTheme { EditorScreen(Lyrics(true, listOf(LrcLine(1000, "Unu"), LrcLine(2000, "Doi")), "Unu\nDoi"), 32, {}, {}, keyboardOpen = true) }
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun editingALineWithTheKeyboardUpHidesFindAndReplace() {
        editorWithKeyboard()
        rule.onNodeWithText("Unu").performClick()
        rule.onNodeWithText("Înlocuiește peste tot").assertDoesNotExist()
        rule.onNodeWithText("Ș").assertExists()
        rule.onNode(hasText("Salvează") and hasAnyAncestor(hasTestTag("screen-bottom"))).assertExists()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun typingInFindKeepsFindAndReplace() {
        editorWithKeyboard()
        rule.onNodeWithText("Caută").performClick()
        rule.onNodeWithText("Înlocuiește peste tot").assertExists()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun negativeStartIsDockedAtTheBottom() {
        show("negative")
        rule.onNode(hasText("Fă negativul") and hasAnyAncestor(hasTestTag("screen-bottom"))).assertExists()
    }

    /** Final review #4 (spec 5.1): when the player cannot give the lyrics the chosen share, Settings says what they get. */
    private fun settingsAt(step: UiStep, share: Int) = rule.setContent {
        CompositionLocalProvider(LocalUiSize provides UiSize.of(step)) {
            KaraokeTheme { SettingsScreen(Prefs(lyricsShare = share, uiSize = step), onBack = {}, onSaveServer = { _, _ -> }, onCheck = { _, _ -> "" }, onFont = {}, onAddRoot = {}, onRemoveRoot = {}, start = SettingsSection.LOOK) }
        }
    }

    @Test @Config(qualifiers = "w844dp-h390dp-land")
    fun settingsShowTheEffectiveShareWhenThePlayerNeedsRoom() {
        settingsAt(UiStep.XLARGE, 80)
        val expected = (playerShare(80, maxOf(TOUCH, UiSize.of(UiStep.XLARGE).button), 844.dp, 390.dp) * 100).toInt()
        assertTrue(expected < 80)
        rule.onNodeWithText("versurile primesc $expected%", substring = true).assertExists()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun settingsShowNoNoteWhenTheChosenShareFits() {
        // 2026-12-09: "De la început" by the seek bar makes that row a button tall (+8 dp): 59% fits here, not 60%.
        settingsAt(UiStep.SMALL, 55)
        rule.onNodeWithText("versurile primesc", substring = true).assertDoesNotExist()
    }

    private val tasks = listOf(Task(1, TaskKind.CLEANUP, "Organizez librăria", 3, 40, null))

    private fun library(step: UiStep, onActivity: () -> Unit = {}) = rule.setContent {
        CompositionLocalProvider(LocalUiSize provides UiSize.of(step)) {
            KaraokeTheme {
                LibraryScreen(
                    root = File("/s/Music"), roots = listOf(File("/s/Music")), sort = Sort.AZ,
                    entriesOf = { _, _, _ -> listOf(Entry.Song(Track(File("/s/Music/a.mp3"), "Melodia unu", "Artistul unu", 1000, 0))) },
                    nowPlaying = NowPlaying(), onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0, running = tasks, onActivity = onActivity,
                )
            }
        }
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun activityIndicatorSitsInTheTopRow() {
        var opened = false
        library(UiStep.SMALL) { opened = true }
        rule.onNode(hasContentDescription("Activitate", substring = true) and hasAnyAncestor(hasTestTag("top-row"))).performClick()
        assertTrue(opened)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun activityIndicatorMovesIntoMenuAtXLargeOnNarrowPhone() {
        var opened = false
        library(UiStep.XLARGE) { opened = true }
        assertEquals(0, rule.onAllNodes(hasContentDescription("Activitate", substring = true) and hasAnyAncestor(hasTestTag("top-row"))).fetchSemanticsNodes().size)
        rule.onNodeWithContentDescription("Meniu").performClick()
        rule.onNodeWithText("Activitate", substring = true).performClick()
        assertTrue(opened)
    }
}
