package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.library.Entry
import ro.cristiancasapu.karaoke.library.KindFilter
import ro.cristiancasapu.karaoke.library.Roots
import ro.cristiancasapu.karaoke.library.Sort
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.player.NowPlaying
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import ro.cristiancasapu.karaoke.ui.theme.LocalUiSize
import ro.cristiancasapu.karaoke.ui.theme.UiSize
import ro.cristiancasapu.karaoke.ui.theme.UiStep
import java.io.File
import androidx.compose.ui.unit.dp

/** Spec 5.2: the list has at least 78% of the window; one row on top; Stop; the ⋮ menu holds the moved actions. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class LibraryLayoutTest {
    @get:Rule val rule = createComposeRule()

    private val music = File("/s/Music")
    private val pop = File("/s/Music/Pop românesc")
    private fun song(name: String, artist: String) = Entry.Song(Track(File("${pop.path}/$name.mp3"), name, artist, 200_000, 0))
    private val songs = (1..12).map { song("Melodia numărul $it", "Artistul $it") }
    private val playing = NowPlaying("${pop.path}/Melodia numărul 1.mp3", "Melodia numărul 1", "Artistul 1", true, 200_000)

    private var stopped = false
    private var filterSet: KindFilter? = null
    private var deleted: List<Track>? = null
    private var findAll: List<Track>? = null

    private fun library(
        now: NowPlaying = playing,
        filter: KindFilter = KindFilter.ALL,
        step: UiStep = UiStep.SMALL,
        root: File = pop,
    ) = rule.setContent {
        CompositionLocalProvider(LocalUiSize provides UiSize.of(step)) {
            KaraokeTheme(dark = false) {
                LibraryScreen(
                    root = root, roots = listOf(music), sort = Sort.AZ,
                    entriesOf = { d, _, _ -> if (d == Roots.HOME) listOf(Entry.Folder(music, 12, 0, 0)) else if (d == music) listOf(Entry.Folder(pop, 12, 0, 0)) else songs },
                    nowPlaying = now,
                    onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0,
                    filter = filter, onFilter = { filterSet = it },
                    onOrganize = {}, onStop = { stopped = true },
                    onDelete = { deleted = it }, onFindAll = { findAll = it },
                )
            }
        }
    }

    /** Final review #2: inside a folder (back arrow) with a filter on, the row must still hold ⋮ at 56 dp. */
    private fun crowdedTopRow(step: UiStep) {
        library(filter = KindFilter.NEGATIVES, step = step, root = music)
        rule.onNodeWithText("Pop românesc").performClick()
        rule.onNodeWithContentDescription("Înapoi").assertIsDisplayed()
        listOf("Caută", "Arată și ordonează", "Meniu").forEach { rule.onNodeWithContentDescription(it).assertIsDisplayed() }
        rule.assertAllClickablesAtLeast()
        // The filter can always be cleared: in the row, or from ⋮ when the row is full.
        val tag = rule.onAllNodesWithTag("filter-chip").fetchSemanticsNodes()
        if (tag.isNotEmpty()) rule.onNodeWithTag("filter-chip").performClick()
        else { rule.onNodeWithContentDescription("Meniu").performClick(); rule.onNodeWithText("Arată toate", substring = true).performClick() }
        assertEquals(KindFilter.ALL, filterSet)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun crowdedTopRowAtXLargeOnASmallPhone() = crowdedTopRow(UiStep.XLARGE)

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun crowdedTopRowAtLargeOnASmallPhone() = crowdedTopRow(UiStep.LARGE)

    @Test @Config(qualifiers = "w411dp-h891dp-port")
    fun crowdedTopRowAtXLargeOnAMidPhone() = crowdedTopRow(UiStep.XLARGE)

    @Test @Config(qualifiers = "w740dp-h360dp-land")
    fun crowdedTopRowAtXLargeSidewaysWhilePlaying() {
        crowdedTopRow(UiStep.XLARGE)
        rule.onNodeWithTag("now-bar").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun listTakesAtLeast78PercentOnSmallPhone() {
        library()
        rule.fraction("library-list").let { assertTrue("list $it", it >= 0.78f) }
        rule.onNodeWithTag("now-bar").assertIsDisplayed()
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "w640dp-h360dp-land")
    fun listTakesAtLeast80PercentOnPhoneSideways() {
        library()
        assertTrue(rule.fraction("library-list") >= 0.80f)
        val bar = rule.onNodeWithTag("now-bar").fetchSemanticsNode().boundsInRoot
        val top = rule.onNodeWithTag("top-row").fetchSemanticsNode().boundsInRoot
        assertTrue("the now-playing pill sits in the top row", bar.bottom <= top.bottom + 1f)
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land")
    fun listTakesAtLeast78PercentOnTablet() {
        library(root = Roots.HOME)
        rule.fraction("library-list").let { assertTrue("list $it", it >= 0.78f) }
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "w800dp-h1280dp-port")
    fun listTakesAtLeast78PercentOnTabletUpright() {
        library(root = Roots.HOME)
        rule.fraction("library-list").let { assertTrue("list $it", it >= 0.78f) }
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun activeFilterAddsNoRow() {
        library(filter = KindFilter.NEGATIVES)
        val chip = rule.onNodeWithTag("filter-chip").fetchSemanticsNode().boundsInRoot
        val top = rule.onNodeWithTag("top-row").fetchSemanticsNode().boundsInRoot
        assertTrue("chip $chip top $top", chip.top >= top.top - 1f && chip.bottom <= top.bottom + 1f)
        rule.fraction("library-list").let { assertTrue("list $it", it >= 0.78f) }
        rule.onNodeWithTag("filter-chip").performClick()
        assertEquals(KindFilter.ALL, filterSet)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun moreMenuHasNegativeOrganizeFolderSettingsAbout() {
        library()
        rule.onNodeWithContentDescription("Meniu").performClick()
        val order = listOf("Creează negativ", "Organizează biblioteca", "Dosar nou", "Setări", "Despre")
            .map { rule.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.top }
        assertEquals(order.sorted(), order)
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun noFloatingButtonAndNoSettingsGearInTheTopRow() {
        library()
        assertEquals(0, rule.onAllNodesWithText("Creează negativ").fetchSemanticsNodes().size)
        assertEquals(0, rule.onAllNodesWithContentDescription("Setări").fetchSemanticsNodes().size)
        assertEquals(0, rule.onAllNodesWithText("Toate").fetchSemanticsNodes().size)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun stopHidesTheNowBar() {
        library()
        rule.onNodeWithContentDescription("Oprește").performClick()
        assertTrue(stopped)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun noNowBarWhenNothingPlays() {
        library(now = NowPlaying())
        assertTrue(rule.onAllNodes(androidx.compose.ui.test.hasTestTag("now-bar")).fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodesWithContentDescription("Oprește").fetchSemanticsNodes().isEmpty())
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun songRowsFollowTheSizeStep() {
        library(step = UiStep.SMALL)
        val row = rule.onAllNodes(androidx.compose.ui.test.hasClickAction() and androidx.compose.ui.test.hasText("Artistul 2"))
            .fetchSemanticsNodes().first().size.height
        with(rule.density) {
            assertTrue("row ${row.toDp()}", row.toDp() < 72.dp)
        }
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun theStartingFolderIsCalledMuzica() {
        library(root = pop)
        rule.onNodeWithText("Muzică").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun topRowKeepsIconsWithLongNamesAtXLarge() {
        val deep = File("/s/Music/Un dosar cu un nume foarte foarte lung de tot/Încă unul la fel de lung")
        rule.setContent {
            CompositionLocalProvider(LocalUiSize provides UiSize.of(UiStep.XLARGE)) {
                KaraokeTheme(dark = false) {
                    LibraryScreen(
                        root = deep, roots = listOf(music), sort = Sort.AZ, entriesOf = { _, _, _ -> songs },
                        nowPlaying = playing, onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                        onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                        onSettings = {}, onAbout = {}, refreshKey = 0, onOrganize = {}, onStop = {},
                    )
                }
            }
        }
        listOf("Caută", "Arată și ordonează", "Meniu").forEach { rule.onNodeWithContentDescription(it).assertIsDisplayed() }
        rule.assertAllClickablesAtLeast()
    }

    /** Visual test 2026-12-07: the "sounding" mark shows only while the song plays, not when paused. */
    @Test @Config(qualifiers = "w1280dp-h800dp-land")
    fun soundingMarkOnlyWhilePlaying() {
        library(now = playing.copy(playing = false))
        assertEquals(0, rule.onAllNodesWithContentDescription("Se cântă acum").fetchSemanticsNodes().size)
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land")
    fun soundingMarkWhilePlaying() {
        library()
        rule.onNodeWithContentDescription("Se cântă acum").assertExists()
    }

    /** Visual test 2026-12-07: "1 selectate" read wrong; Romanian plurals for the selection count. */
    /** Emulator 2026-12-07: on a phone the selection actions wrap below, all in sight, none behind a sideways scroll. */
    @Test @Config(qualifiers = "ro-w411dp-h891dp-port-420dpi") @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun everySelectionActionIsInSightOnAPhone() {
        library(step = UiStep.LARGE)
        rule.onNodeWithText("Melodia numărul 2").performTouchInput { longClick() }
        val width = rule.onRoot().fetchSemanticsNode().size.width
        (listOf("Selectează tot", "Mută în…", "Stele…", "Marchează ca negativ", "Redenumește", "Șterge…", "Caută informații și versuri").map { rule.onNodeWithText(it) } + rule.onNodeWithContentDescription("Renunță")).forEach { n ->
            // Unclipped: boundsInRoot is cut at the parent's edge and would hide a button pushed off screen.
            val node = n.fetchSemanticsNode()
            val left = node.positionInRoot.x
            assertTrue("$left + ${node.size.width} în afara lățimii $width", left >= 0f && left + node.size.width <= width)
        }
        rule.assertAllClickablesAtLeast()
    }

    /** Plan #44/#45 Task 4: every song listed is selected at once. */
    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun selectAllPicksEverySongShown() {
        library()
        rule.onNodeWithText("Melodia numărul 2").performTouchInput { longClick() }
        rule.onNodeWithText("Selectează tot").performClick()
        rule.onNodeWithText("12 piese selectate").assertExists()
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun deleteAsksFirst() {
        library()
        rule.onNodeWithText("Melodia numărul 2").performTouchInput { longClick() }
        rule.onNodeWithText("Melodia numărul 3").performClick()
        rule.onNodeWithText("Șterge…").performClick()
        assertEquals(null, deleted)
        rule.onNodeWithText("Mută în coș").performClick()
        assertEquals(listOf("Melodia numărul 2", "Melodia numărul 3"), deleted!!.map { it.label }.sorted())
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun findAllSendsTheSelection() {
        library()
        rule.onNodeWithText("Melodia numărul 2").performTouchInput { longClick() }
        rule.onNodeWithText("Caută informații și versuri").performClick()
        assertEquals(listOf("Melodia numărul 2"), findAll!!.map { it.label })
        rule.onNodeWithText("o piesă selectată").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun selectionCountUsesRomanianPlurals() {
        library()
        rule.onNodeWithText("Melodia numărul 2").performTouchInput { longClick() }
        rule.onNodeWithText("o piesă selectată").assertExists()
        rule.onNodeWithText("Melodia numărul 3").performClick()
        rule.onNodeWithText("2 piese selectate").assertExists()
    }

    /** Spec „Favorite și stele”: the first row opens the favourites, 5 stars first, each with a small heart. */
    @Test @Config(qualifiers = "w1280dp-h800dp-land")
    fun favoritesRowOpensOrderedSongs() {
        val tracks = songs.map { it.track }
        val ratings = mapOf(tracks[2].file.path to 4, tracks[0].file.path to 4, tracks[4].file.path to 5, tracks[5].file.path to 2)
        val favs = ro.cristiancasapu.karaoke.library.Favorites.of(tracks, ratings).map { Entry.Song(it) }
        rule.setContent {
            KaraokeTheme(dark = false) {
                LibraryScreen(
                    root = music, roots = listOf(music), sort = Sort.AZ,
                    entriesOf = { d, _, _ ->
                        when (d) {
                            Roots.HOME, music -> listOf(Entry.Folder(Roots.FAVORITES, favs.size, 0, 0), Entry.Folder(pop, 12, 0, 0))
                            Roots.FAVORITES -> favs
                            else -> songs
                        }
                    },
                    nowPlaying = NowPlaying(),
                    onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0,
                    ratings = ratings,
                )
            }
        }
        rule.onAllNodesWithText("Muzică favorită")[0].performClick()
        rule.waitForIdle()
        val order = listOf("Melodia numărul 5", "Melodia numărul 1", "Melodia numărul 3")
            .map { rule.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.top }
        assertEquals(order.sorted(), order)
        assertEquals(3, rule.onAllNodesWithContentDescription("Favorită").fetchSemanticsNodes().size)
        rule.onNodeWithText("Melodia numărul 6").assertDoesNotExist()
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun selectionHasStars() {
        var rated: Pair<List<String>, Int?>? = null
        rule.setContent {
            KaraokeTheme(dark = false) {
                LibraryScreen(
                    root = pop, roots = listOf(music), sort = Sort.AZ, entriesOf = { _, _, _ -> songs }, nowPlaying = NowPlaying(),
                    onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0,
                    onRate = { ts, s -> rated = ts.map { it.file.name } to s },
                )
            }
        }
        rule.onNodeWithText("Melodia numărul 2").performTouchInput { longClick() }
        rule.onNodeWithText("Stele…").performClick()
        rule.onNodeWithText("Câte stele are „Melodia numărul 2”?").assertExists()
        rule.onNodeWithContentDescription("4 stele din 5").performClick()
        rule.onNodeWithText("Salvează").performClick()
        assertEquals(listOf("Melodia numărul 2.mp3") to 4, rated)
        rule.onNodeWithText("Stele…").assertDoesNotExist()
    }

    /** Emulator test 2026-12-07: after rating more songs the tree still said „o piesă”; the listing follows the ratings. */
    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun favoritesCountFollowsNewRatings() {
        val tracks = songs.map { it.track }
        var ratings by androidx.compose.runtime.mutableStateOf(mapOf(tracks[0].file.path to 5))
        rule.setContent {
            KaraokeTheme(dark = false) {
                LibraryScreen(
                    root = music, roots = listOf(music), sort = Sort.AZ,
                    entriesOf = { d, _, _ ->
                        val favs = ro.cristiancasapu.karaoke.library.Favorites.of(tracks, ratings).map { Entry.Song(it) }
                        when (d) {
                            Roots.HOME, music -> listOf(Entry.Folder(Roots.FAVORITES, favs.size, 0, 0), Entry.Folder(pop, 12, 0, 0))
                            Roots.FAVORITES -> favs
                            else -> songs
                        }
                    },
                    nowPlaying = NowPlaying(),
                    onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0,
                    ratings = ratings,
                )
            }
        }
        rule.onAllNodesWithText("o piesă")[0].assertExists()
        ratings = ratings + (tracks[1].file.path to 4) + (tracks[2].file.path to 4)
        rule.waitForIdle()
        assertEquals(0, rule.onAllNodesWithText("o piesă").fetchSemanticsNodes().size)
        assertTrue(rule.onAllNodesWithText("3 piese").fetchSemanticsNodes().isNotEmpty())
    }

    private fun reopened(start: File?, emptied: File? = null, roots: List<File> = listOf(music), ratings: Map<String, Int> = emptyMap()) = rule.setContent {
        KaraokeTheme(dark = false) {
            LibraryScreen(
                root = roots.first(), roots = roots, sort = Sort.AZ, ratings = ratings,
                entriesOf = { d, _, _ -> if (d == music) listOf(Entry.Folder(pop, 12, 0, 0)) else if (d == emptied) emptyList() else songs },
                nowPlaying = NowPlaying(),
                onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                onSettings = {}, onAbout = {}, refreshKey = 0,
                startDir = start,
            )
        }
    }

    /** Emulator test 2026-12-07: back from the player the library jumped to the first folder; it reopens where it was. */
    @Test
    fun reopensInTheFolderItWasIn() {
        reopened(pop)
        rule.onNodeWithText("Melodia numărul 1").assertIsDisplayed()
        rule.onNodeWithContentDescription("Înapoi").assertIsDisplayed()
    }

    /** A remembered folder outside the music folders (removed, or never one) is not opened. */
    @Test
    fun rememberedFolderOutsideTheRootsIsIgnored() {
        reopened(File("/s/Altceva"))
        rule.onNodeWithText("Pop românesc").assertIsDisplayed()
        assertEquals(0, rule.onAllNodesWithText("Melodia numărul 1").fetchSemanticsNodes().size)
    }

    /** Plan reparații B5: a remembered folder that was deleted or emptied is not reopened: the first music folder is. */
    @Test
    fun aRememberedFolderThatIsGoneIsNotReopened() {
        val gone = File("/s/Music/Șters")
        reopened(gone, emptied = gone)
        rule.onNodeWithText("Pop românesc").assertIsDisplayed()
        assertEquals(0, rule.onAllNodesWithText("Dosarul e gol.").fetchSemanticsNodes().size)
    }

    /** Plan reparații B5: an empty „Muzică favorită” (all ratings removed) is not reopened. */
    @Test
    fun anEmptyFavoritesIsNotReopened() {
        reopened(ro.cristiancasapu.karaoke.library.Roots.FAVORITES, emptied = ro.cristiancasapu.karaoke.library.Roots.FAVORITES)
        rule.onNodeWithText("Pop românesc").assertIsDisplayed()
    }

    /**
     * Final review (#15): a folder still on disk is reopened even when the list is empty for now (the library still
     * loading, or only songs of the other kind under the filter).
     */
    @Test
    fun aFolderStillOnDiskIsReopenedEvenIfTheListIsEmptyForNow() {
        val disk = java.nio.file.Files.createTempDirectory("muzica").toFile()
        val sub = File(disk, "Petrecere").apply { mkdirs() }
        try {
            reopened(sub, emptied = sub, roots = listOf(disk))
            rule.onNodeWithContentDescription("Înapoi").assertIsDisplayed()
        } finally {
            disk.deleteRecursively()
        }
    }

    /** Final review (#15): „Muzică favorită” with favourites in the ratings is reopened before its list is ready. */
    @Test
    fun favoritesWithRatingsAreReopened() {
        reopened(ro.cristiancasapu.karaoke.library.Roots.FAVORITES, emptied = ro.cristiancasapu.karaoke.library.Roots.FAVORITES, ratings = mapOf("/s/Music/Pop românesc/a.mp3" to 5))
        rule.onNodeWithContentDescription("Înapoi").assertIsDisplayed()
    }

    // ---- #54, D-0009: "alege versurile" ----

    private fun libraryOf(list: List<Entry.Song>, choose: Set<String>) = rule.setContent {
        KaraokeTheme(dark = false) {
            LibraryScreen(
                root = pop, roots = listOf(music), sort = Sort.AZ, entriesOf = { _, _, _ -> list },
                nowPlaying = NowPlaying(null, "", "", false, 0),
                onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                onSettings = {}, onAbout = {}, refreshKey = 0, chooseLyrics = choose,
            )
        }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land")
    fun aSongToChooseShowsItsBadge() {
        libraryOf(songs.take(3), setOf(songs[1].track.file.path))
        assertEquals(1, rule.onAllNodesWithText("alege versurile").fetchSemanticsNodes().size)
        assertEquals(0, rule.onAllNodesWithText("versuri").fetchSemanticsNodes().size)
    }

    /** A mark left behind on a song that got lyrics some other way never hides them. */
    @Test @Config(qualifiers = "w1280dp-h800dp-land")
    fun aSongWithLyricsShowsOnlyVersuri() {
        val dir = java.nio.file.Files.createTempDirectory("biblioteca").toFile()
        try {
            val audio = File(dir, "Melodia cu versuri.mp3").apply { writeText("a") }
            File(dir, "Melodia cu versuri.txt").writeText("Un vers")
            libraryOf(listOf(Entry.Song(Track(audio, "Melodia cu versuri", "Artistul", 200_000, 0))), setOf(audio.path))
            assertEquals(1, rule.onAllNodesWithText("versuri").fetchSemanticsNodes().size)
            assertEquals(0, rule.onAllNodesWithText("alege versurile").fetchSemanticsNodes().size)
        } finally {
            dir.deleteRecursively()
        }
    }

    /**
     * Emulator, 2026-12-08: after a search on several songs the rows kept saying nothing until the folder was opened
     * again. Lyrics saved while the list is on screen show their mark at once.
     */
    @Test @Config(qualifiers = "w1280dp-h800dp-land")
    fun lyricsSavedMeanwhileShowTheirMark() {
        val dir = java.nio.file.Files.createTempDirectory("biblioteca").toFile()
        try {
            val audio = File(dir, "Melodia fara versuri.mp3").apply { writeText("a") }
            val list = listOf(Entry.Song(Track(audio, "Melodia fara versuri", "Artistul", 200_000, 0)))
            val saved = androidx.compose.runtime.mutableIntStateOf(0)
            rule.setContent {
                KaraokeTheme(dark = false) {
                    LibraryScreen(
                        root = pop, roots = listOf(music), sort = Sort.AZ, entriesOf = { _, _, _ -> list },
                        nowPlaying = NowPlaying(null, "", "", false, 0),
                        onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                        onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                        onSettings = {}, onAbout = {}, refreshKey = 0, lyricsKey = saved.intValue,
                    )
                }
            }
            assertEquals(0, rule.onAllNodesWithText("versuri").fetchSemanticsNodes().size)
            File(dir, "Melodia fara versuri.txt").writeText("Un vers")
            saved.intValue++
            rule.waitForIdle()
            assertEquals(1, rule.onAllNodesWithText("versuri").fetchSemanticsNodes().size)
        } finally {
            dir.deleteRecursively()
        }
    }
}
