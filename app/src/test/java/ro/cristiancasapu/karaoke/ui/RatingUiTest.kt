package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
}
