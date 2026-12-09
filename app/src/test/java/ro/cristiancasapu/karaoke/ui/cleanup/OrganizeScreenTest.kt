package ro.cristiancasapu.karaoke.ui.cleanup

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.library.cleanup.JournalSummary
import ro.cristiancasapu.karaoke.ui.assertAllClickablesAtLeast
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import java.io.File

/** Spec 5.4: "Organizează biblioteca" is its own screen, opened from ⋮; no banner, no section in Settings. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w360dp-h640dp-port")
class OrganizeScreenTest {
    @get:Rule val rule = createComposeRule()

    private val t = 1_796_620_200_000L
    private val batches = listOf(JournalSummary("a", true, t, 12, true), JournalSummary("b", false, t, 3, true))

    private var started = false
    private var starts = 0
    private var auto: Boolean? = null
    private var report: String? = null
    private var undone: String? = null

    private fun screen(toClean: Int = 240, running: Boolean = false, list: List<JournalSummary> = batches, progress: Pair<Int, Int>? = null) = rule.setContent {
        KaraokeTheme {
            OrganizeScreen(
                toClean = toClean, running = running, auto = true, onAuto = { auto = it }, onStart = { started = true; starts++ },
                batches = list, onReport = { report = it }, onUndo = { undone = it }, onBack = {}, progress = progress,
            )
        }
    }

    @Test
    fun showsCountAndStart() {
        screen()
        rule.onNodeWithText("Organizează biblioteca").assertIsDisplayed()
        rule.onNodeWithText("240 de fișiere de pus în ordine").assertIsDisplayed()
        rule.onNodeWithText("Doar în dosarele alese în Setări", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Pornește").performClick()
        assertTrue(started)
        rule.assertAllClickablesAtLeast()
    }

    @Test
    fun nothingToDoSaysAllInOrder() {
        screen(toClean = 0, list = emptyList())
        rule.onNodeWithText("Totul e în ordine", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Pornește").assertDoesNotExist()
    }

    @Test
    fun startIsDisabledWhileABatchRuns() {
        screen(toClean = 12, running = true)
        rule.onNodeWithText("Pornește").assertIsNotEnabled()
        rule.onNodeWithText("Organizarea rulează acum", substring = true).assertIsDisplayed()
    }

    @Test
    fun autoSwitchAndPastBatchesWithReportAndUndo() {
        screen()
        rule.onNodeWithTag("organize-auto").performClick()
        assertEquals(false, auto)
        val date = CleanupFormat.date(t)
        rule.onNodeWithText("$date · 12 fișiere · pornită de tine").assertExists()
        rule.onNodeWithText("$date · 3 fișiere · automată").assertExists()
        rule.onAllNodesWithText("Raport")[1].performClick()
        assertEquals("b", report)
        rule.onAllNodesWithText("Anulează")[1].performClick()
        rule.onNodeWithText("Da, anulează").performClick()
        assertEquals("b", undone)
        rule.assertAllClickablesAtLeast()
    }

    /** Deferred minor #12: a quick double tap on "Pornește" starts one batch, not two. */
    @Test
    fun doubleTapOnStartStartsOnce() {
        screen()
        rule.onNodeWithText("Pornește").performClick()
        rule.onNodeWithText("Pornește").performClick()
        assertEquals(1, starts)
    }

    /** Final review #6 (Review Focus 4): while a batch runs, the screen shows how far it got. */
    @Test
    fun runningBatchShowsItsProgress() {
        screen(toClean = 12, running = true, progress = 3 to 40)
        rule.onNodeWithText("3 din 40", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Pornește").assertIsNotEnabled()
    }

    private val strings = File("src/main/res/values/strings.xml").readText()

    @Test
    fun noBannerInLibraryAndNoSectionInSettings() {
        // The banner and the Settings section are gone with their texts; the screen is reached from ⋮ only.
        listOf("cleanup_banner", "cleanup_settings_title", "cleanup_start").forEach {
            assertTrue("string $it still there", "name=\"$it\"" !in strings)
        }
        assertTrue(File("src/main/java/ro/cristiancasapu/karaoke/ui/cleanup/CleanupBanner.kt").exists().not())
    }

    @Test
    fun noVisibleTextSaysCuratenie() {
        // "Curăță", "curățenie", "Curăț": every visible text says "organizare" now.
        val bad = Regex("<string name=\"([^\"]+)\">([^<]*)</string>").findAll(strings)
            .filter { "urăț" in it.groupValues[2].lowercase() }.map { it.groupValues[1] }.toList()
        assertEquals(emptyList<String>(), bad)
    }
}
