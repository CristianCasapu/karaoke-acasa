package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assert
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

/** Spec „Favorite și stele”: „Îmi place” = 4, „O iubesc” = 5, a lit button removes, manual 1–5 in „Stele…”. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RatingUiTest {
    @get:Rule val rule = createComposeRule()
    private val got = mutableListOf<Int?>()

    @Test
    fun likeGivesFourLoveGivesFive() {
        rule.setContent { KaraokeTheme { RatingButtons(null) { got.add(it) } } }
        rule.onNodeWithText("Îmi place").performClick()
        rule.onNodeWithText("O iubesc").performClick()
        assertEquals(listOf<Int?>(4, 5), got)
        rule.assertAllClickablesAtLeast()
    }

    @Test
    fun tapLitRemoves() {
        rule.setContent { KaraokeTheme { RatingButtons(5) { got.add(it) } } }
        rule.onNodeWithText("O iubesc").performClick()
        rule.onNodeWithText("Îmi place").performClick()
        assertEquals(listOf<Int?>(null, 4), got)
    }

    @Test @Config(qualifiers = "ro")
    fun starsLineReadsOneInRomanian() {
        rule.setContent { KaraokeTheme { StarsLine(1) } }
        rule.onNodeWithContentDescription("o stea din 5").assertExists()
    }

    @Test @Config(qualifiers = "ro")
    fun starsLineReadsFourInRomanian() {
        rule.setContent { KaraokeTheme { StarsLine(4) } }
        rule.onNodeWithContentDescription("4 stele din 5").assertExists()
    }

    @Test @Config(qualifiers = "ro")
    fun dialogSavesChosenAndClears() {
        rule.setContent { KaraokeTheme { StarsDialog("Câte stele are „Melodia Unu”?", 2, onSave = { got.add(it) }, onDismiss = {}) } }
        rule.onNodeWithText("Câte stele are „Melodia Unu”?").assertExists()
        rule.onNodeWithContentDescription("4 stele din 5").performClick()
        rule.onNodeWithText("Apare în „Muzică favorită”").assertExists()
        rule.onNodeWithText("Salvează").performClick()
        rule.onNodeWithText("Fără stele").performClick()
        assertEquals(listOf<Int?>(4, null), got)
    }

    private val names = listOf("o stea din 5", "2 stele din 5", "3 stele din 5", "4 stele din 5", "5 stele din 5")

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun dialogStarsAre64dpOnTablet() {
        rule.setContent { KaraokeTheme { StarsDialog("Melodia Unu", null, onSave = {}, onDismiss = {}) } }
        for (n in names) rule.onNodeWithContentDescription(n).assertWidthIsAtLeast(64.dp).assertHeightIsAtLeast(64.dp)
    }

    @Test @Config(qualifiers = "ro-w320dp-h480dp-port")
    fun dialogStarsAre56dpOnTheSmallestPhone() {
        rule.setContent { KaraokeTheme { StarsDialog("Melodia Unu", null, onSave = {}, onDismiss = {}) } }
        for (n in names) rule.onNodeWithContentDescription(n).assertIsDisplayed().assertWidthIsAtLeast(56.dp).assertHeightIsAtLeast(56.dp)
        rule.assertAllClickablesAtLeast()
    }

    /** Plan reparații B6: on a 320 dp phone the five stars stay on one row, each at least 56 dp. */
    @Test @Config(qualifiers = "ro-w320dp-h640dp-port")
    fun fiveStarsOnOneRowOnANarrowPhone() {
        rule.setContent { KaraokeTheme { StarsDialog("Câte stele are „Melodia Unu”?", null, onSave = {}, onDismiss = {}) } }
        val tops = (1..5).map { n ->
            val label = if (n == 1) "o stea din 5" else "$n stele din 5"
            val node = rule.onNodeWithContentDescription(label)
            node.assertWidthIsAtLeast(56.dp).assertHeightIsAtLeast(56.dp)
            node.fetchSemanticsNode().boundsInRoot.top
        }
        assertEquals("one row: $tops", 1, tops.distinct().size)
    }

    /** Plan reparații B6: the heart is as big as the buttons next to it at „Foarte mari”. */
    @Test @Config(qualifiers = "ro")
    fun loveToggleFollowsTheButtonSize() {
        rule.setContent {
            KaraokeTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    ro.cristiancasapu.karaoke.ui.theme.LocalUiSize provides ro.cristiancasapu.karaoke.ui.theme.UiSize.of(ro.cristiancasapu.karaoke.ui.theme.UiStep.XLARGE),
                ) { LoveToggle(null) {} }
            }
        }
        rule.onNodeWithContentDescription("O iubesc").assertWidthIsAtLeast(72.dp)
    }

    /** Plan reparații B8: a song without a title is named by its file; with neither, the question has no empty quotes. */
    @Test @Config(qualifiers = "ro")
    fun starsTitleNeverHasEmptyQuotes() {
        assertEquals("Artistul Unu - Melodia Unu", ro.cristiancasapu.karaoke.player.NowPlaying(path = "/m/Artistul Unu - Melodia Unu.mp3").label)
        rule.setContent { KaraokeTheme { androidx.compose.material3.Text(starsTitle("  ")) } }
        rule.onNodeWithText("Câte stele are piesa?").assertExists()
    }

    /** Final review (#16): on the narrowest Android phone (320 dp) at a density with fractional pixels, one row. */
    @Test @Config(qualifiers = "ro-w320dp-h640dp-port-420dpi")
    fun fiveStarsOnOneRowAtAnOddWidth() {
        rule.setContent { KaraokeTheme { StarsDialog("Câte stele are „Melodia Unu”?", null, onSave = {}, onDismiss = {}) } }
        val tops = (1..5).map { n ->
            rule.onNodeWithContentDescription(if (n == 1) "o stea din 5" else "$n stele din 5").fetchSemanticsNode().boundsInRoot.top
        }
        assertEquals("one row: $tops", 1, tops.distinct().size)
    }

    /** Final review (#16): with a large font on a phone held sideways, „Salvează” can still be reached. */
    @Test @Config(qualifiers = "ro-w640dp-h320dp-land", fontScale = 2.0f)
    fun saveStaysReachableWithALargeFont() {
        rule.setContent { KaraokeTheme { StarsDialog("Câte stele are „Melodia Unu”?", 5, onSave = {}, onDismiss = {}) } }
        rule.onNodeWithText("Salvează").performScrollTo().assertIsDisplayed()
    }

    /** Final review (#16): TalkBack reads the dialog's question as its heading. */
    @Test @Config(qualifiers = "ro")
    fun theQuestionIsAHeading() {
        rule.setContent { KaraokeTheme { StarsDialog("Câte stele are „Melodia Unu”?", null, onSave = {}, onDismiss = {}) } }
        rule.onNodeWithText("Câte stele are „Melodia Unu”?").assert(androidx.compose.ui.test.isHeading())
    }
}
