package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.library.Entry
import ro.cristiancasapu.karaoke.library.Kind
import ro.cristiancasapu.karaoke.library.KindFilter
import ro.cristiancasapu.karaoke.library.Sort
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.player.NowPlaying
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land")
class KindFilterUiTest {
    @get:Rule val rule = createComposeRule()

    private val dir = File("/s/Music")
    private val neg = Track(File(dir, "Lumenar - Zefirul (negativ).mp3"), "Zefirul (negativ)", "Lumenar", 1000, 0)
    private val song = Track(File(dir, "Lumenar - Zefirul.mp3"), "Zefirul", "Lumenar", 1000, 0)

    @Test
    fun negativesHaveABadgeTheFilterChangesAndTheKindCanBeSetByHand() {
        var filter: KindFilter? = null
        var set: Pair<List<Track>, Kind>? = null
        rule.setContent {
            KaraokeTheme {
                LibraryScreen(
                    root = dir, roots = listOf(dir), sort = Sort.AZ,
                    entriesOf = { _, _, _ -> listOf(Entry.Song(neg), Entry.Song(song)) },
                    nowPlaying = NowPlaying(null, "", null, false, 0),
                    onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0,
                    onFilter = { filter = it }, onSetKind = { ts, k -> set = ts to k },
                )
            }
        }
        rule.onNodeWithText("negativ").assertIsDisplayed()
        // "Arată" lives in the show/sort menu now, so the list keeps the room of a chip row.
        rule.onNodeWithContentDescription("Arată și ordonează").performClick()
        rule.onNodeWithText("Negative").performClick()
        assertEquals(KindFilter.NEGATIVES, filter)
        rule.onNodeWithText("Zefirul (negativ)").performTouchInput { longClick() }
        rule.onNodeWithText("Marchează ca melodie").performClick()
        assertEquals(listOf(neg) to Kind.SONG, set)
    }
}
