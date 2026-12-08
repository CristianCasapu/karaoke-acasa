package ro.cristiancasapu.karaoke.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ro.cristiancasapu.karaoke.library.Entry
import ro.cristiancasapu.karaoke.library.Roots
import ro.cristiancasapu.karaoke.library.Sort
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.meta.SongInfo
import ro.cristiancasapu.karaoke.player.NowPlaying
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import ro.cristiancasapu.karaoke.ui.theme.LocalUiSize
import ro.cristiancasapu.karaoke.ui.theme.UiSize
import ro.cristiancasapu.karaoke.ui.theme.UiStep
import java.io.File

/** Plan #44/#45 Task 3: every song in the library has its own ⋮ menu (owner, 2026-12-07). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SongMenuTest {
    @get:Rule val rule = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()

    private val music = File("/s/Music")
    private val pop = File("/s/Music/Pop românesc")
    private fun song(n: Int, file: File = File(pop, "Melodia numărul $n.mp3")) = Track(file, "Melodia numărul $n", "Artistul $n", 200_000, 0)
    private var deleted: List<Track>? = null
    private var again: Track? = null
    private var marks: Map<String, ro.cristiancasapu.karaoke.library.Kind> = emptyMap()
    private var karaokeOn = false
    private var karaoke: Boolean? = null
    private var sharedLyrics: Track? = null
    private var sharedAudio: Track? = null
    private var wrote: Track? = null
    private fun onDisk(n: Int) = song(n, File(tmp.root, "Melodia numărul $n.mp3").apply { writeText("audio") })

    private fun library(songs: List<Track>, playing: String? = null, step: UiStep = UiStep.SMALL, info: SongInfo? = null) = rule.setContent {
        CompositionLocalProvider(LocalUiSize provides UiSize.of(step)) {
            KaraokeTheme(dark = false) {
                LibraryScreen(
                    root = pop, roots = listOf(music), sort = Sort.AZ,
                    entriesOf = { d, _, _ -> if (d == Roots.HOME) listOf(Entry.Folder(music, songs.size, 0, 0)) else songs.map { Entry.Song(it) } },
                    nowPlaying = NowPlaying(playing, if (playing != null) "Melodia" else "", null, true, 200_000),
                    onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0,
                    onDelete = { deleted = it }, onLyricsAgain = { again = it }, infoOf = { info },
                    marks = marks, karaoke = karaokeOn, onKaraoke = { karaoke = it },
                    onShareLyrics = { sharedLyrics = it }, onShareAudio = { sharedAudio = it },
                    onWriteLyrics = { wrote = it },
                )
            }
        }
    }

    private fun openMenu(n: Int) = rule.onNodeWithContentDescription("Acțiuni pentru „Melodia numărul $n”").performClick()

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun everySongHasItsMenu() {
        library(listOf(song(1), song(2)))
        openMenu(2)
        listOf("Mută în…", "Stele…", "Marchează ca negativ", "Redenumește", "Șterge…", "Selectează", "Caută versurile din nou", "Detalii")
            .forEach { rule.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun selectStartsTheSelection() {
        library(listOf(song(1), song(2)))
        openMenu(2)
        rule.onNodeWithText("Selectează").performClick()
        rule.onNodeWithText("o piesă selectată").assertExists()
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun deleteIsOffForThePlayingSong() {
        val s = song(1)
        library(listOf(s), playing = s.file.path)
        openMenu(1)
        rule.onNode(hasText("Șterge…")).assertIsNotEnabled()
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun deleteFromTheMenuAsksFirst() {
        val s = song(1)
        library(listOf(s))
        openMenu(1)
        rule.onNodeWithText("Șterge…").performClick()
        assertEquals(null, deleted)
        rule.onNodeWithText("Mută în coș").performClick()
        assertEquals(listOf(s), deleted)
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun lyricsAgainForThisSong() {
        val s = song(1)
        library(listOf(s))
        openMenu(1)
        rule.onNodeWithText("Caută versurile din nou").performClick()
        assertEquals(s, again)
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun detailsShowSizeFolderAndAlbum() {
        val f = File(tmp.newFolder("Pop românesc"), "Melodia numărul 1.mp3").apply { writeBytes(ByteArray(1_572_864)) }
        library(listOf(song(1, f)), info = SongInfo(album = "Albumul verii", year = 1998))
        openMenu(1)
        rule.onNodeWithText("Detalii").performClick()
        rule.onNodeWithText("1,5 MB", substring = true).assertExists()
        rule.onNodeWithText("Pop românesc", substring = true).assertExists()
        rule.onNodeWithText("Albumul verii", substring = true).assertExists()
        rule.onNodeWithText("1998", substring = true).assertExists()
        rule.onNodeWithText("Durata: 3:20").assertExists()
    }

    // ---- #54: who wrote the song, in "Detalii" ----

    private fun details(credits: ro.cristiancasapu.karaoke.meta.ShownCredits?) = rule.setContent {
        KaraokeTheme(dark = false) { SongDetailsDialog(song(1), SongInfo(album = "Albumul verii", year = 1998), onDismiss = {}, credits = credits) }
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun detailsShowTheCredits() {
        details(ro.cristiancasapu.karaoke.meta.ShownCredits("Ion Pădureanu, Ana Vale", "Dan Munte", "Formația Veche", lyricistGuessed = false, composerGuessed = false))
        rule.onNodeWithText("Versuri: Ion Pădureanu, Ana Vale").assertIsDisplayed()
        rule.onNodeWithText("Muzica: Dan Munte").assertIsDisplayed()
        rule.onNodeWithText("Interpret original: Formația Veche").assertIsDisplayed()
        rule.onNodeWithText("Albumul: Albumul verii").assertIsDisplayed()
    }

    /** D-0010: a name the AI guessed says so. */
    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun anAiCreditSaysProbabil() {
        details(ro.cristiancasapu.karaoke.meta.ShownCredits("Poate Cineva", "Dan Munte", null, lyricistGuessed = true, composerGuessed = false))
        rule.onNodeWithText("Versuri: Poate Cineva (probabil)").assertIsDisplayed()
        rule.onNodeWithText("Muzica: Dan Munte").assertIsDisplayed()
        rule.onNodeWithText("Interpret original", substring = true).assertDoesNotExist()
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun withoutCreditsDetailsStayAsTheyWere() {
        details(null)
        rule.onNodeWithText("Albumul: Albumul verii").assertIsDisplayed()
        rule.onNodeWithText("Versuri:", substring = true).assertDoesNotExist()
        rule.onNodeWithText("Muzica:", substring = true).assertDoesNotExist()
    }

    /** The longest credits the server may send (five names of a hundred letters, twice) still leave "Închide" in reach. */
    @Test @Config(qualifiers = "ro-w360dp-h640dp-port")
    fun longCreditsStillLeaveTheButtons() {
        val names = (1..5).joinToString(", ") { n -> "Nume$n " + "a".repeat(94) }
        details(ro.cristiancasapu.karaoke.meta.ShownCredits(names, names, "Formația Veche", lyricistGuessed = false, composerGuessed = true))
        rule.onNodeWithText("Închide").assertIsDisplayed()
        rule.assertAllClickablesAtLeast()
    }

    /** The library asks for a song's credits when its "Detalii" opens (the file's tag is read then). */
    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun detailsAskForTheSongsCredits() {
        val s = song(1)
        var asked: String? = null
        rule.setContent {
            KaraokeTheme(dark = false) {
                LibraryScreen(
                    root = pop, roots = listOf(music), sort = Sort.AZ, entriesOf = { _, _, _ -> listOf(Entry.Song(s)) },
                    nowPlaying = NowPlaying(null, "", null, false, 0),
                    onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0,
                    creditsOf = { p -> asked = p; ro.cristiancasapu.karaoke.meta.ShownCredits("Ion Pădureanu", null, null, lyricistGuessed = false, composerGuessed = false) },
                )
            }
        }
        openMenu(1)
        rule.onNodeWithText("Detalii").performClick()
        rule.onNodeWithText("Versuri: Ion Pădureanu").assertIsDisplayed()
        assertEquals(s.file.path, asked)
    }

    @Test @Config(qualifiers = "ro-w360dp-h640dp-port-420dpi") @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun songRowFitsAtXLargeOnASmallPhone() {
        library(listOf(song(1)), step = UiStep.XLARGE)
        val width = rule.onRoot().fetchSemanticsNode().size.width
        val b = rule.onNodeWithContentDescription("Acțiuni pentru „Melodia numărul 1”").fetchSemanticsNode()
        val minPx = with(rule.density) { TOUCH.toPx() }
        assertTrue("⋮ ${b.size}", b.size.width >= minPx - 1 && b.size.height >= minPx - 1)
        assertTrue("⋮ în afara ecranului", b.positionInRoot.x + b.size.width <= width)
        rule.onNodeWithText("Melodia numărul 1").assertIsDisplayed()
        rule.onNodeWithText("3:20").assertIsDisplayed()
    }

    /** Emulator 2026-12-07: with ⋮ on a phone the title shrank to "Belie…"; there the badges and time go under it. */
    @Test @Config(qualifiers = "ro-w411dp-h891dp-port-420dpi") @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theTitleKeepsItsRoomOnAPhone() {
        val dir = tmp.newFolder("Pop românesc")
        // A short title, as on the emulator (8 letters); a long one is cut at this size whatever the layout.
        val f = File(dir, "Melodia unu.mp3").apply { writeText("a") }
        File(dir, "Melodia unu.lrc").writeText("[00:01]a")
        library(listOf(Track(f, "Melodia unu", "Artistul 1", 200_000, 0)), step = UiStep.LARGE)
        val title = rule.onNodeWithText("Melodia unu", useUnmergedTree = true).fetchSemanticsNode()
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        title.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        val lay = layouts.first()
        val menu = rule.onNodeWithContentDescription("Acțiuni pentru „Melodia unu”").fetchSemanticsNode()
        assertTrue("titlul e tăiat: ${title.size} la x=${title.positionInRoot.x}, text ${lay.multiParagraph.width}/${lay.size}, ⋮ la ${menu.positionInRoot.x}", !lay.isLineEllipsized(0))
        rule.onNodeWithText("versuri").assertIsDisplayed()
        rule.onNodeWithText("3:20").assertIsDisplayed()
    }

    /** Owner, 2026-12-08: karaoke is offered on a song that has timed lyrics; it is the one switch of the whole app. */
    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun aSongWithTimedLyricsOffersKaraoke() {
        val timed = onDisk(1)
        ro.cristiancasapu.karaoke.lyrics.Sidecar.lrc(timed.file).writeText("[00:01.00]Un vers\n")
        val plain = onDisk(2)
        ro.cristiancasapu.karaoke.lyrics.Sidecar.txt(plain.file).writeText("Un vers\n")
        library(listOf(timed, plain, song(3)))
        openMenu(2)
        rule.onNodeWithText("Activare mod karaoke").assertDoesNotExist()
        rule.onNodeWithText("Detalii").performClick()
        rule.onNodeWithText("Închide").performClick()
        openMenu(1)
        rule.onNodeWithTag("song-karaoke").assertIsOff().assertHeightIsAtLeast(56.dp).performClick()
        assertEquals(true, karaoke)
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun lyricsAreSharedOnlyWhenThereAreSome() {
        val with = onDisk(1)
        ro.cristiancasapu.karaoke.lyrics.Sidecar.txt(with.file).writeText("Un vers\n")
        library(listOf(with, onDisk(2)))
        openMenu(2)
        rule.onNodeWithText("Trimite versurile").assertDoesNotExist()
        rule.onNodeWithText("Detalii").performClick()
        rule.onNodeWithText("Închide").performClick()
        openMenu(1)
        rule.onNodeWithText("Trimite versurile").performClick()
        assertEquals(with, sharedLyrics)
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun theAudioIsSharedWithItsName() {
        val s = song(1)
        library(listOf(s))
        openMenu(1)
        rule.onNodeWithText("Trimite negativul").assertDoesNotExist()
        rule.onNodeWithText("Trimite melodia").performClick()
        assertEquals(s, sharedAudio)
    }

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun aNegativeIsSharedAsANegative() {
        val s = song(1)
        marks = mapOf(s.file.path to ro.cristiancasapu.karaoke.library.Kind.NEGATIVE)
        library(listOf(s))
        openMenu(1)
        rule.onNodeWithText("Trimite melodia").assertDoesNotExist()
        rule.onNodeWithText("Trimite negativul").performClick()
        assertEquals(s, sharedAudio)
    }

    /** Owner, 2026-12-08: lyrics that are not there and cannot be found are written by hand. */
    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun aSongWithoutLyricsCanGetThemWritten() {
        val with = onDisk(1)
        ro.cristiancasapu.karaoke.lyrics.Sidecar.txt(with.file).writeText("Un vers\n")
        val without = onDisk(2)
        library(listOf(with, without))
        openMenu(1)
        rule.onNodeWithText("Scrie versurile").assertDoesNotExist()
        rule.onNodeWithText("Detalii").performClick()
        rule.onNodeWithText("Închide").performClick()
        openMenu(2)
        rule.onNodeWithText("Scrie versurile").performClick()
        assertEquals(without, wrote)
    }
}
