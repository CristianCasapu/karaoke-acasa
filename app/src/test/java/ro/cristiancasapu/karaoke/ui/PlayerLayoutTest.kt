package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.onRoot
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.lyrics.Lyrics
import ro.cristiancasapu.karaoke.lyrics.LrcLine
import ro.cristiancasapu.karaoke.player.NowPlaying
import ro.cristiancasapu.karaoke.player.PlayerConnection
import ro.cristiancasapu.karaoke.player.VolumeLevel
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import ro.cristiancasapu.karaoke.ui.theme.LocalUiSize
import ro.cristiancasapu.karaoke.ui.theme.UiSize
import ro.cristiancasapu.karaoke.ui.theme.UiStep

/** Spec 5.3: the lyrics get 60% (top or left) with nothing over them; the rest of the actions live in ⋮. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PlayerLayoutTest {
    @get:Rule val rule = createComposeRule()

    private val synced = Lyrics(true, listOf(LrcLine(0, "Primul vers"), LrcLine(1000, "Al doilea vers")), "Primul vers\nAl doilea vers")
    private val now = NowPlaying("/s/a.mp3", "Melodia numărul 1", "Artistul 1", true, 200_000)

    private var font = 0
    private var stopped = false
    private var searched = false
    private var edited = false
    private var settings = false
    private var asked = false

    private var rated = mutableListOf<Int?>()

    private fun player(state: LyricsUi = LyricsUi.Shown(synced, false), step: UiStep = UiStep.SMALL, share: Int = 60, stars: Int? = null) = rule.setContent {
        CompositionLocalProvider(LocalUiSize provides UiSize.of(step)) {
            KaraokeTheme {
                PlayerScreen(
                    now, PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false), state, 32, false,
                    onBack = {}, onFontChange = { font = it }, onKaraokeChange = {},
                    onSearchAgain = { searched = true }, onEdit = { edited = true }, onSettings = { settings = true },
                    volume = VolumeLevel(9, 15), lyricsShare = share, onStop = { stopped = true },
                    manualGuess = { ro.cristiancasapu.karaoke.lyrics.TitleGuess(null, "Zefirul") }, onManualSearch = { _, _ -> asked = true },
                    stars = stars, onRate = { rated.add(it) },
                )
            }
        }
    }

    private fun assertLyricsShare(axis: Axis) {
        val f = rule.fraction("lyrics-area", axis)
        assertTrue("lyrics $f", f >= 0.59f)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun lyricsGet60PercentOnPhoneUpright() {
        player()
        assertLyricsShare(Axis.Vertical)
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "w640dp-h360dp-land")
    fun lyricsGet60PercentOnPhoneSideways() {
        player()
        assertLyricsShare(Axis.Horizontal)
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land")
    fun lyricsGet60PercentOnTablet() {
        player()
        assertLyricsShare(Axis.Horizontal)
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "w800dp-h1280dp-port")
    fun lyricsGet60PercentOnTabletUpright() {
        player()
        assertLyricsShare(Axis.Vertical)
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun nothingClickableOverTheShownLyrics() {
        player()
        rule.onNodeWithText("Primul vers").assertIsDisplayed()
        rule.assertNoClickableInside("lyrics-area")
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun menuHoldsTextSizeKaraokeLyricsActionsSettingsStop() {
        player()
        rule.onNodeWithContentDescription("Meniu").performClick()
        rule.onNodeWithContentDescription("Text mai mare").performClick()
        assertEquals(36, font)
        rule.onNodeWithText("Activare mod karaoke").assertExists()
        listOf("Caută din nou versurile", "Alte variante", "Caută manual", "Editează versurile", "Setări", "Oprește redarea")
            .forEach { rule.onNodeWithText(it).assertExists() }
        rule.assertAllClickablesAtLeast()
        rule.onNodeWithText("Editează versurile").performClick()
        assertTrue(edited)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun karaokeIsOffByDefaultAndOnlyForSyncedLyrics() {
        // Replaces ScreensTest.syncedLyricsOfferKaraokeOffByDefault, from before the switch moved into ⋮.
        assertEquals(false, ro.cristiancasapu.karaoke.settings.Prefs().karaoke)
        player()
        rule.onNodeWithContentDescription("Meniu").performClick()
        rule.onNodeWithTag("karaoke").assertIsOff()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun plainLyricsHaveNoKaraokeInTheMenu() {
        player(LyricsUi.Shown(Lyrics(false, emptyList(), "Primul vers"), false))
        rule.onNodeWithContentDescription("Meniu").performClick()
        rule.onNodeWithText("Activare mod karaoke").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun searchAgainFromTheMenuAsksFirstOverEditedLyrics() {
        player(LyricsUi.Shown(synced, edited = true))
        rule.onNodeWithContentDescription("Meniu").performClick()
        rule.onNodeWithText("Caută din nou versurile").performClick()
        rule.onNodeWithText("Înlocuiești versurile?").assertIsDisplayed()
        assertEquals(false, searched)
        rule.onNodeWithText("Înlocuiește").performClick()
        assertTrue(searched)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun volumeAndTransportAlwaysVisible() {
        player(step = UiStep.XLARGE)
        listOf("Piesa anterioară", "Înapoi 10 secunde", "Pauză", "Înainte 10 secunde", "Piesa următoare", "Mai încet", "Mai tare")
            .forEach { rule.onNodeWithContentDescription(it).assertExists() }
        rule.assertAllClickablesAtLeast()
    }

    /** Final review #3: with two rows of transport the whole player is on screen, not scrolled away (spec 5.6). */
    private fun allControlsOnScreen(step: UiStep) {
        player(step = step)
        listOf("Piesa anterioară", "Înapoi 10 secunde", "Pauză", "Înainte 10 secunde", "Piesa următoare", "Mai încet", "Mai tare")
            .forEach { rule.onNodeWithContentDescription(it).assertIsDisplayed() }
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        listOf("Mai încet", "Mai tare").forEach {
            val b = rule.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot
            assertTrue("$it $b in $root", b.bottom <= root.bottom + 1f)
        }
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun allControlsOnScreenAtLargeOnASmallPhone() = allControlsOnScreen(UiStep.LARGE)

    @Test @Config(qualifiers = "w390dp-h844dp-port")
    fun allControlsOnScreenAtXLargeOnAPhone() = allControlsOnScreen(UiStep.XLARGE)

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun allControlsOnScreenAtMediumOnASmallPhone() = allControlsOnScreen(UiStep.MEDIUM)

    /** Final review #6 (Review Focus 3): every lyrics state keeps the share and only 56 dp targets. */
    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun everyLyricsStateKeepsTheShareAndTargets() {
        val version = ro.cristiancasapu.karaoke.lyrics.ApiVersion("1", "Artistul unu", "Melodia unu", true, "Un vers\nAlt vers",
            ro.cristiancasapu.karaoke.lyrics.ApiLyrics(source = "lrclib", synced = true, text = "x"))
        val states = listOf(
            LyricsUi.Loading, LyricsUi.NoServer, LyricsUi.Message("Nu am găsit versurile acestei melodii."),
            LyricsUi.Suggest(ro.cristiancasapu.karaoke.lyrics.TitleGuess("Artistul unu", "Melodia unu")),
            LyricsUi.Versions(listOf(version), null, open = false),
            LyricsUi.Versions(listOf(version), null),
        )
        val current = androidx.compose.runtime.mutableStateOf<LyricsUi>(states.first())
        rule.setContent {
            KaraokeTheme {
                PlayerScreen(
                    now, PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false), current.value, 32, false,
                    onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
                    volume = VolumeLevel(9, 15), lyricsShare = 60,
                )
            }
        }
        for (st in states) {
            current.value = st
            rule.waitForIdle()
            assertTrue("$st", rule.fraction("lyrics-area", Axis.Vertical) >= 0.59f)
            rule.assertAllClickablesAtLeast()
        }
    }

    @Test
    fun effectiveShareShrinksWhenThePlayerDoesNotFit() {
        assertEquals(0.5f, effectiveShare(80, 200.dp, 360.dp), 0.001f)
        assertEquals(0.6f, effectiveShare(60, 200.dp, 640.dp), 0.001f)
        assertEquals(0.8f, effectiveShare(80, 100.dp, 1280.dp), 0.001f)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun contentStatesKeepTheirButtonsInsideTheLyricsArea() {
        player(LyricsUi.Message("Nu am găsit versurile acestei melodii."))
        val area = rule.onNodeWithTag("lyrics-area").fetchSemanticsNode().boundsInRoot
        listOf("Caută din nou versurile", "Caută manual").forEach {
            val b = rule.onNodeWithText(it).fetchSemanticsNode().boundsInRoot
            assertTrue("$it $b in $area", b.top >= area.top - 1f && b.bottom <= area.bottom + 1f)
        }
        rule.onNodeWithText("Caută din nou versurile").performClick()
        assertTrue(searched)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun stopFromPlayerMenuReturnsToLibraryWithoutBar() {
        player()
        rule.onNodeWithContentDescription("Meniu").performClick()
        rule.onNodeWithText("Oprește redarea").performClick()
        assertTrue(stopped)
    }

    /** Owner's ruling after the final review (#10): no activity band over the player; what runs is in ⋮. */
    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun activityIsInThePlayerMenuWhileSomethingRuns() {
        var opened = false
        rule.setContent {
            KaraokeTheme {
                PlayerScreen(
                    now, PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false), LyricsUi.Shown(synced, false), 32, false,
                    onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
                    volume = VolumeLevel(9, 15), activity = "Activitate · Organizez biblioteca · 3/40", onActivity = { opened = true },
                )
            }
        }
        rule.onNodeWithContentDescription("Meniu").performClick()
        rule.onNodeWithText("Organizez biblioteca", substring = true).performClick()
        assertTrue(opened)
    }

    /** Visual test 2026-12-07: TalkBack names the position bar. */
    @Test @Config(qualifiers = "w1280dp-h800dp-land")
    fun seekBarHasALabel() {
        player()
        rule.onNodeWithContentDescription("Poziția în piesă").assertExists()
    }

    // ---- Favorite și stele (spec 2026-12-07) ----

    @Test @Config(qualifiers = "ro-w1280dp-h800dp-land")
    fun ratingButtonsShowUnderTitleOnTablet() {
        player(stars = 4)
        rule.onNodeWithText("Îmi place").assertIsDisplayed()
        rule.onNodeWithText("O iubesc").performClick()
        assertEquals(listOf<Int?>(5), rated)
        rule.onNodeWithContentDescription("4 stele din 5").assertExists()
        assertLyricsShare(Axis.Horizontal)
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "w800dp-h1280dp-port")
    fun ratingButtonsShowOnTabletUpright() {
        player()
        rule.onNodeWithText("Îmi place").assertIsDisplayed()
        rule.onNodeWithText("O iubesc").assertIsDisplayed()
        assertLyricsShare(Axis.Vertical)
        rule.assertAllClickablesAtLeast()
    }

    /** No room for a row of buttons without taking the lyrics' 60 %: the heart sits in the top row. */
    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun ratingHeartOnSmallPhoneKeepsTheLyricsShare() {
        player(stars = 5)
        rule.onNodeWithContentDescription("O iubesc").performClick()
        assertEquals(listOf<Int?>(null), rated)
        assertLyricsShare(Axis.Vertical)
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun ratingHeartFitsSmallPhoneXLarge() {
        player(step = UiStep.XLARGE)
        rule.onNodeWithContentDescription("O iubesc").assertIsDisplayed()
        rule.onNodeWithText("Melodia numărul 1").assertIsDisplayed()
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "w640dp-h360dp-land")
    fun ratingHeartFitsPhoneSideways() {
        player()
        rule.onNodeWithContentDescription("O iubesc").assertIsDisplayed()
        rule.assertAllClickablesAtLeast()
    }

    @Test @Config(qualifiers = "ro-w360dp-h640dp-port")
    fun starsMenuOpensTheDialog() {
        player(stars = 3)
        rule.onNodeWithContentDescription("Meniu").performClick()
        rule.onNodeWithText("Stele…").performClick()
        rule.onNodeWithText("Câte stele are „Melodia numărul 1”?").assertExists()
        rule.onNodeWithContentDescription("5 stele din 5").performClick()
        rule.onNodeWithText("Salvează").performClick()
        assertEquals(listOf<Int?>(5), rated)
    }
}
