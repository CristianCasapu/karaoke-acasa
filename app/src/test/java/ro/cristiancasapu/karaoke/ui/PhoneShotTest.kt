package ro.cristiancasapu.karaoke.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ro.cristiancasapu.karaoke.library.Entry
import ro.cristiancasapu.karaoke.library.Sort
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.player.NowPlaying
import ro.cristiancasapu.karaoke.player.PlayerConnection
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import java.io.File

/** The player on a phone held sideways (the owner's screenshot, 2026-12-06), rendered into build/shots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w800dp-h360dp-land-xxhdpi")
class PhoneShotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shot(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val out = File("build/shots").apply { mkdirs() }.resolve(name)
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(out.length() > 0)
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-port-xxhdpi")
    fun renderLibraryOnAPhone() {
        val dir = File("/s/Music/Pop românesc")
        fun song(n: String, a: String, s: Long) = Entry.Song(Track(File(dir, "$n.mp3"), n, a, s * 1000, 0))
        val list = listOf(
            Entry.Folder(File(dir, "Negative"), 12, 0, 0),
            song("Dacă zefirul s-ar opri", "Lumenar", 237), song("Te-am așteptat pe ploaie", "Radu Petrescu", 194),
            song("Pentru un vecin (negativ)", "Mihai Dobrescu", 181), song("Drumul din viața mea", "Cătălin Bălan", 162),
        )
        rule.setContent {
            KaraokeTheme(dark = false) {
                LibraryScreen(
                    root = File("/s/Music"), roots = listOf(File("/s/Music")), sort = Sort.AZ,
                    entriesOf = { _, _, _ -> list },
                    nowPlaying = NowPlaying("/s/x.mp3", "Dacă zefirul s-ar opri", "Lumenar", true, 237_000),
                    onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0,
                )
            }
        }
        shot("library-phone.png")
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-port-xxhdpi")
    fun renderLibraryOnAPhoneAtXLarge() {
        val dir = File("/s/Music/Pop românesc")
        fun song(n: String, a: String, s: Long) = Entry.Song(Track(File(dir, "$n.mp3"), n, a, s * 1000, 0))
        val list = listOf(Entry.Folder(File(dir, "Negative"), 12, 0, 0), song("Dacă zefirul s-ar opri", "Lumenar", 237), song("Drumul din viața mea", "Cătălin Bălan", 162))
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                ro.cristiancasapu.karaoke.ui.theme.LocalUiSize provides ro.cristiancasapu.karaoke.ui.theme.UiSize.of(ro.cristiancasapu.karaoke.ui.theme.UiStep.XLARGE),
            ) {
                KaraokeTheme(dark = true) {
                    LibraryScreen(
                        root = dir, roots = listOf(File("/s/Music")), sort = Sort.AZ, entriesOf = { _, _, _ -> list },
                        nowPlaying = NowPlaying("/s/x.mp3", "Dacă zefirul s-ar opri", "Lumenar", true, 237_000),
                        onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                        onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                        onSettings = {}, onAbout = {}, refreshKey = 0, filter = ro.cristiancasapu.karaoke.library.KindFilter.NEGATIVES,
                    )
                }
            }
        }
        shot("library-phone-xlarge.png")
    }

    @Test
    @Config(qualifiers = "w844dp-h390dp-land-xxhdpi")
    fun renderLibraryOnAPhoneSideways() {
        val dir = File("/s/Music/Pop românesc")
        fun song(n: String, a: String, s: Long) = Entry.Song(Track(File(dir, "$n.mp3"), n, a, s * 1000, 0))
        val list = listOf(
            Entry.Folder(File(dir, "Negative"), 12, 0, 0),
            song("Dacă zefirul s-ar opri", "Lumenar", 237), song("Te-am așteptat pe ploaie", "Radu Petrescu", 194),
            song("Pentru un vecin (negativ)", "Mihai Dobrescu", 181), song("Drumul din viața mea", "Cătălin Bălan", 162),
        )
        rule.setContent {
            KaraokeTheme(dark = false) {
                LibraryScreen(
                    root = File("/s/Music"), roots = listOf(File("/s/Music")), sort = Sort.AZ,
                    entriesOf = { _, _, _ -> list },
                    nowPlaying = NowPlaying("/s/x.mp3", "Dacă zefirul s-ar opri", "Lumenar", true, 237_000),
                    onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0,
                )
            }
        }
        shot("library-phone-land.png")
    }

    @Test
    @Config(qualifiers = "w600dp-h960dp-port-xhdpi")
    fun renderLibraryOnASmallTabletUpright() {
        val dir = File("/s/Music/Pop românesc")
        fun song(n: String, a: String, s: Long) = Entry.Song(Track(File(dir, "$n.mp3"), n, a, s * 1000, 0))
        val list = listOf(
            Entry.Folder(File(dir, "Negative"), 12, 0, 0),
            song("Dacă zefirul s-ar opri", "Lumenar", 237), song("Te-am așteptat pe ploaie", "Radu Petrescu", 194),
            song("Pentru un vecin (negativ)", "Mihai Dobrescu", 181), song("Drumul din viața mea", "Cătălin Bălan", 162),
        )
        rule.setContent {
            KaraokeTheme(dark = false) {
                LibraryScreen(
                    root = File("/s/Music"), roots = listOf(File("/s/Music")), sort = Sort.AZ,
                    entriesOf = { _, _, _ -> list },
                    nowPlaying = NowPlaying("/s/x.mp3", "Dacă zefirul s-ar opri", "Lumenar", true, 237_000),
                    onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0,
                )
            }
        }
        shot("library-tablet-port.png")
    }

    @Test
    @Config(qualifiers = "w673dp-h841dp-port-xhdpi")
    fun renderLibraryOnAnUnfoldedFoldable() {
        val dir = File("/s/Music/Pop românesc")
        fun song(n: String, a: String, s: Long) = Entry.Song(Track(File(dir, "$n.mp3"), n, a, s * 1000, 0))
        val list = listOf(
            Entry.Folder(File(dir, "Negative"), 12, 0, 0),
            song("Dacă zefirul s-ar opri", "Lumenar", 237), song("Te-am așteptat pe ploaie", "Radu Petrescu", 194),
            song("Pentru un vecin (negativ)", "Mihai Dobrescu", 181), song("Drumul din viața mea", "Cătălin Bălan", 162),
        )
        rule.setContent {
            KaraokeTheme(dark = false) {
                LibraryScreen(
                    root = File("/s/Music"), roots = listOf(File("/s/Music")), sort = Sort.AZ,
                    entriesOf = { _, _, _ -> list },
                    nowPlaying = NowPlaying("/s/x.mp3", "Dacă zefirul s-ar opri", "Lumenar", true, 237_000),
                    onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0,
                )
            }
        }
        shot("library-foldable.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun renderLibraryOnASmallPhone() {
        val dir = File("/s/Music/Pop românesc")
        fun song(n: String, a: String, s: Long) = Entry.Song(Track(File(dir, "$n.mp3"), n, a, s * 1000, 0))
        val list = listOf(
            Entry.Folder(File(dir, "Negative"), 12, 0, 0),
            song("Dacă zefirul s-ar opri", "Lumenar", 237), song("Te-am așteptat pe ploaie", "Radu Petrescu", 194),
            song("Pentru un vecin (negativ)", "Mihai Dobrescu", 181), song("Drumul din viața mea", "Cătălin Bălan", 162),
        )
        rule.setContent {
            KaraokeTheme(dark = false) {
                LibraryScreen(
                    root = File("/s/Music"), roots = listOf(File("/s/Music")), sort = Sort.AZ,
                    entriesOf = { _, _, _ -> list },
                    nowPlaying = NowPlaying("/s/x.mp3", "Dacă zefirul s-ar opri", "Lumenar", true, 237_000),
                    onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0,
                )
            }
        }
        shot("library-small-phone.png")
    }

    private val chooseLine = ro.cristiancasapu.karaoke.library.cleanup.ReportLine(
        "AUD-20250101-WA0000 zdob alt cantec negativ.mp3", "Zdob si Zdub - Alt cantec frumos de demult - negativ.mp3",
        ro.cristiancasapu.karaoke.library.cleanup.LineStatus.UNSURE, null, "RULES", path = "/m/x.mp3",
        choices = listOf(
            ro.cristiancasapu.karaoke.library.cleanup.Choice("Zdob si Zdub", "Alt cantec frumos de demult", "RULES"),
            ro.cristiancasapu.karaoke.library.cleanup.Choice("Altcineva", "Altceva", "AI"),
        ),
    )

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun chooseTitleOnASmallPhone() {
        rule.setContent { KaraokeTheme { ro.cristiancasapu.karaoke.ui.cleanup.ChooseTitleScreen(chooseLine, false, {}, { _, _ -> }, {}) } }
        shot("choose-small-phone.png")
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-xxhdpi")
    fun chooseTitleOnAPhoneSideways() {
        rule.setContent { KaraokeTheme { ro.cristiancasapu.karaoke.ui.cleanup.ChooseTitleScreen(chooseLine, true, {}, { _, _ -> }, {}) } }
        shot("choose-phone-sideways.png")
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-port-xxhdpi")
    fun renderPlayerOnAPhoneHeldUpright() {
        val player = PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false)
        val lyrics = ro.cristiancasapu.karaoke.lyrics.Lyrics(false, emptyList(), "Dacă zefirul s-ar opri\nși cerul s-ar deschide\n\nAș rămâne lângă tine")
        rule.setContent {
            KaraokeTheme {
                PlayerScreen(
                    NowPlaying("/s/a.mp3", "Dacă zefirul s-ar opri", "Lumenar", true, 237_000),
                    player, LyricsUi.Shown(lyrics, false), 32, false,
                    onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
                    volume = ro.cristiancasapu.karaoke.player.VolumeLevel(9, 15),
                )
            }
        }
        shot("player-phone-upright.png")
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-port-xxhdpi")
    fun renderPlayerOnAPhoneUprightAtXLarge() {
        val player = PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false)
        val lyrics = ro.cristiancasapu.karaoke.lyrics.Lyrics(false, emptyList(), "Dacă zefirul s-ar opri\nși cerul s-ar deschide\n\nAș rămâne lângă tine")
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                ro.cristiancasapu.karaoke.ui.theme.LocalUiSize provides ro.cristiancasapu.karaoke.ui.theme.UiSize.of(ro.cristiancasapu.karaoke.ui.theme.UiStep.XLARGE),
            ) {
                KaraokeTheme {
                    PlayerScreen(
                        NowPlaying("/s/a.mp3", "Dacă zefirul s-ar opri", "Lumenar", true, 237_000),
                        player, LyricsUi.Shown(lyrics, false), 32, false,
                        onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
                        volume = ro.cristiancasapu.karaoke.player.VolumeLevel(9, 15),
                    )
                }
            }
        }
        shot("player-phone-upright-xlarge.png")
    }

    @Test
    fun renderPlayerOnAPhoneHeldSideways() {
        val player = PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false)
        rule.setContent {
            KaraokeTheme {
                PlayerScreen(
                    NowPlaying("/s/a.mp3", "Movin' To The Sun (Pete Remix)", "Artist", true, 200_000),
                    player, LyricsUi.Message("Nu am găsit versurile acestei melodii."), 32, false,
                    onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
                    volume = ro.cristiancasapu.karaoke.player.VolumeLevel(9, 15),
                )
            }
        }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val out = File("build/shots").apply { mkdirs() }.resolve("player-phone.png")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(out.length() > 0)
    }

    // ---- variante de versuri, propunerea și coperta, pe toate formele de ecran ----

    private fun names(vararg n: String) = kotlinx.serialization.json.JsonArray(n.map { kotlinx.serialization.json.JsonPrimitive(it) })

    private fun versions() = listOf(
        ro.cristiancasapu.karaoke.lyrics.ApiVersion("1", "Lumenar", "Dacă zefirul s-ar opri", true,
            "Dacă zefirul s-ar opri\nși cerul s-ar deschide\nAș rămâne lângă tine\nPână dimineața",
            ro.cristiancasapu.karaoke.lyrics.ApiLyrics(
                source = "genius", synced = false,
                text = "Dacă zefirul s-ar opri\nși cerul s-ar deschide\n\nAș rămâne lângă tine\nPână dimineața, când se face iar lumină peste sat\n\nNe-am întoarce pe cărare\nfără grabă\n\nAș rămâne lângă tine\nPână dimineața, când se face iar lumină peste sat",
                stanzas = kotlinx.serialization.json.Json.parseToJsonElement(
                    """[{"kind":"verse","lines":["Dacă zefirul s-ar opri","și cerul s-ar deschide"]},""" +
                        """{"kind":"chorus","lines":["Aș rămâne lângă tine","Până dimineața, când se face iar lumină peste sat"]},""" +
                        """{"kind":"verse","lines":["Ne-am întoarce pe cărare","fără grabă"]},""" +
                        """{"kind":"chorus","lines":["Aș rămâne lângă tine","Până dimineața, când se face iar lumină peste sat"]}]""",
                ),
                lyricist = names("Ion Pădureanu", "Ana Vale"), credits_source = kotlinx.serialization.json.JsonPrimitive("page"),
            )),
        ro.cristiancasapu.karaoke.lyrics.ApiVersion("2", "Formația Trei Parale și Prietenii Lor de la Nuntă", "Dacă zefirul", false,
            "Un vers foarte lung care nu încape pe un singur rând al telefonului mic și trebuie tăiat frumos\nDoi\nTrei\nPatru\nCinci",
            ro.cristiancasapu.karaoke.lyrics.ApiLyrics(source = "versuri_org", synced = false, text = "y")),
        ro.cristiancasapu.karaoke.lyrics.ApiVersion("3", null, null, false, "Fără artist\nDoar versuri",
            ro.cristiancasapu.karaoke.lyrics.ApiLyrics(source = "versmuzica", synced = false, text = "z")),
    )

    /** The window's content, drawn by itself: a dialog is another window, and the shot is of the activity's. */
    private fun versionsShot(name: String, whole: Boolean = false, dark: Boolean = true) {
        val list = versions()
        rule.setContent {
            KaraokeTheme(dark = dark) {
                androidx.compose.material3.Surface(androidx.compose.ui.Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.surface) {
                    VersionsContent(list, if (whole) list.first() else null, false, onOpen = {}, onChoose = {}, onDismiss = {})
                }
            }
        }
        shot(name)
    }

    /** A song with a cover beside it (an orange-to-blue square), as MetaRepository leaves it. */
    private fun songWithCover(): File {
        val dir = File("build/shots/covers").apply { mkdirs() }
        val audio = File(dir, "Zefirul.mp3").apply { writeText("AUDIO") }
        val bmp = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(android.graphics.Color.rgb(30, 60, 140))
        c.drawCircle(150f, 150f, 110f, android.graphics.Paint().apply { color = android.graphics.Color.rgb(255, 140, 60) })
        ro.cristiancasapu.karaoke.meta.Covers.of(audio).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return audio
    }

    private fun player(
        state: LyricsUi,
        name: String,
        title: String = "Dacă zefirul s-ar opri, iar cerul s-ar deschide peste noi doi",
        running: List<ro.cristiancasapu.karaoke.ui.activity.Task> = emptyList(),
        toast: ro.cristiancasapu.karaoke.ui.activity.Done? = null,
    ) {
        val p = PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false)
        val audio = songWithCover()
        rule.setContent {
            KaraokeTheme {
                ro.cristiancasapu.karaoke.ui.activity.ActivityFrame(running, toast, onOpen = {}, onAction = {}, onDismiss = {}) {
                    PlayerScreen(
                        NowPlaying(audio.path, title, "Lumenar și Prietenii de la Timișoara", true, 237_000),
                        p, state, 32, false,
                        onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
                        info = ro.cristiancasapu.karaoke.meta.SongInfo(album = "Spiritus Sancti", year = 1995),
                    )
                }
            }
        }
        Thread.sleep(300) // the cover is decoded off the main thread
        shot(name)
    }

    private val shown get() = LyricsUi.Shown(ro.cristiancasapu.karaoke.lyrics.Lyrics(false, emptyList(), "Dacă zefirul s-ar opri\nși cerul s-ar deschide"), false)

    private fun screenShot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent { KaraokeTheme(dark = true) { content() } }
        shot(name)
    }

    // ---- Foarte mari (spec 5.1): biblioteca, playerul, Setările și Organizarea pe ecranele de margine ----
    @androidx.compose.runtime.Composable
    private fun XLarge(content: @androidx.compose.runtime.Composable () -> Unit) = androidx.compose.runtime.CompositionLocalProvider(
        ro.cristiancasapu.karaoke.ui.theme.LocalUiSize provides ro.cristiancasapu.karaoke.ui.theme.UiSize.of(ro.cristiancasapu.karaoke.ui.theme.UiStep.XLARGE),
    ) { content() }

    @androidx.compose.runtime.Composable
    private fun xlLibrary() {
        val dir = File("/s/Music")
        fun song(n: String, a: String, s: Long) = Entry.Song(Track(File(dir, "$n.mp3"), n, a, s * 1000, 0))
        val list = listOf(Entry.Folder(File(dir, "Negative"), 12, 0, 0), song("Dacă zefirul s-ar opri", "Lumenar", 237), song("Drumul din viața mea", "Cătălin Bălan", 162))
        LibraryScreen(
            root = dir, roots = listOf(dir), sort = Sort.AZ, entriesOf = { _, _, _ -> list },
            nowPlaying = NowPlaying("/s/x.mp3", "Dacă zefirul s-ar opri", "Lumenar", true, 237_000),
            onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
            onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
            onSettings = {}, onAbout = {}, refreshKey = 0,
            running = listOf(ro.cristiancasapu.karaoke.ui.activity.Task(1, ro.cristiancasapu.karaoke.ui.activity.TaskKind.CLEANUP, "Organizez librăria", 3, 40, null)),
        )
    }

    @androidx.compose.runtime.Composable
    private fun xlPlayer() = PlayerScreen(
        NowPlaying("/s/a.mp3", "Dacă zefirul s-ar opri", "Lumenar", true, 237_000),
        PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false),
        LyricsUi.Shown(ro.cristiancasapu.karaoke.lyrics.Lyrics(false, emptyList(), "Dacă zefirul s-ar opri\nși cerul s-ar deschide\n\nAș rămâne lângă tine"), false), 32, false,
        onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
        volume = ro.cristiancasapu.karaoke.player.VolumeLevel(9, 15),
    )

    @Test @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun renderLibraryXLargeOnASmallPhone() = screenShot("xl-library-small-phone.png") { XLarge { xlLibrary() } }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun renderLibraryXLargeOnATablet() = screenShot("xl-library-tablet.png") { XLarge { xlLibrary() } }

    @Test @Config(qualifiers = "w844dp-h390dp-land-xxhdpi")
    fun renderPlayerXLargeOnAPhoneSideways() = screenShot("xl-player-phone-land.png") { XLarge { xlPlayer() } }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun renderPlayerXLargeOnATablet() = screenShot("xl-player-tablet.png") { XLarge { xlPlayer() } }

    @Test @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun renderSettingsXLargeOnASmallPhone() = screenShot("xl-settings-small-phone.png") {
        XLarge { SettingsScreen(ro.cristiancasapu.karaoke.settings.Prefs(uiSize = ro.cristiancasapu.karaoke.ui.theme.UiStep.XLARGE), start = SettingsSection.LOOK, onBack = {}, onSaveServer = { _, _ -> }, onCheck = { _, _ -> "" }, onFont = {}, onAddRoot = {}, onRemoveRoot = {}) }
    }

    @Test @Config(qualifiers = "w844dp-h390dp-land-xxhdpi")
    fun renderOrganizeXLargeOnAPhoneSideways() = screenShot("xl-organize-phone-land.png") {
        XLarge { ro.cristiancasapu.karaoke.ui.cleanup.OrganizeScreen(12, false, true, {}, {}, emptyList(), {}, {}, {}) }
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun renderSettingsOnASmallPhone() = screenShot("settings-small-phone.png") {
        SettingsScreen(ro.cristiancasapu.karaoke.settings.Prefs(musicRoots = listOf("/storage/emulated/0/Music")), onBack = {}, onSaveServer = { _, _ -> }, onCheck = { _, _ -> "" }, onFont = {}, onAddRoot = {}, onRemoveRoot = {})
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun renderNegativeOnASmallPhone() = screenShot("negative-small-phone.png") {
        NegativeScreen("", null, true, File("/s/Music"), listOf(File("/s/Music")), { _, _ -> }, {}, {})
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun renderEditorOnASmallPhone() = screenShot("editor-small-phone.png") {
        EditorScreen(ro.cristiancasapu.karaoke.lyrics.Lyrics(true, listOf(ro.cristiancasapu.karaoke.lyrics.LrcLine(1000, "Dacă zefirul s-ar opri"), ro.cristiancasapu.karaoke.lyrics.LrcLine(4000, "și cerul s-ar deschide")), "x"), 32, {}, {})
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun renderAboutOnATablet() = screenShot("about-tablet.png") { AboutScreen(firstTime = true, onClose = {}) }

    @Test @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun renderOrganizeOnASmallPhone() {
        val t = 1_796_620_200_000L
        rule.setContent {
            KaraokeTheme {
                ro.cristiancasapu.karaoke.ui.cleanup.OrganizeScreen(
                    toClean = 37, running = false, auto = true, onAuto = {}, onStart = {},
                    batches = listOf(
                        ro.cristiancasapu.karaoke.library.cleanup.JournalSummary("a", true, t, 12, true),
                        ro.cristiancasapu.karaoke.library.cleanup.JournalSummary("b", false, t, 3, true),
                    ),
                    onReport = {}, onUndo = {}, onBack = {},
                )
            }
        }
        shot("organize-small-phone.png")
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun versionsOnASmallPhone() = versionsShot("versions-small-phone.png")

    @Test @Config(qualifiers = "w390dp-h844dp-port-xxhdpi")
    fun versionsOnAPhoneUpright() = versionsShot("versions-phone-upright.png", dark = false)

    @Test @Config(qualifiers = "w844dp-h390dp-land-xxhdpi")
    fun versionsOnAPhoneSideways() = versionsShot("versions-phone-land.png")

    /** A tablet shows the window at most 720 dp wide and 90% tall: that is the size drawn here. */
    @Test @Config(qualifiers = "w720dp-h720dp-xhdpi")
    fun versionsOnATablet() = versionsShot("versions-tablet.png")

    @Test @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun aWholeVersionOnASmallPhone() = versionsShot("version-whole-small-phone.png", whole = true)

    @Test @Config(qualifiers = "w720dp-h720dp-xhdpi")
    fun aWholeVersionOnATablet() = versionsShot("version-whole-tablet.png", whole = true, dark = false)

    /** #54: stanzas in the player, the chorus with its label and bar. */
    private val chorusLyrics get() = ro.cristiancasapu.karaoke.lyrics.Lyrics(
        false, emptyList(),
        "Dacă zefirul s-ar opri\nși cerul s-ar deschide\n\nAș rămâne lângă tine\nPână dimineața, când se face iar lumină peste sat\n\nNe-am întoarce pe cărare\nfără grabă",
        stanzas = listOf(
            ro.cristiancasapu.karaoke.lyrics.Stanza(ro.cristiancasapu.karaoke.lyrics.StanzaKind.VERSE, 0, 2),
            ro.cristiancasapu.karaoke.lyrics.Stanza(ro.cristiancasapu.karaoke.lyrics.StanzaKind.CHORUS, 2, 2),
            ro.cristiancasapu.karaoke.lyrics.Stanza(ro.cristiancasapu.karaoke.lyrics.StanzaKind.VERSE, 4, 2),
        ),
    )

    @Test @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun chorusOnATablet() = player(LyricsUi.Shown(chorusLyrics, false), "chorus-tablet.png")

    @Test @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun chorusOnASmallPhone() = player(LyricsUi.Shown(chorusLyrics, false), "chorus-small-phone.png")

    /** Under the window: found, not chosen yet, the window closed. */
    @Test @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun versionsWaitingOnATablet() = player(LyricsUi.Versions(versions(), null, open = false), "versions-waiting-tablet.png")

    @Test @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun suggestionOnASmallPhone() = player(LyricsUi.Suggest(ro.cristiancasapu.karaoke.lyrics.TitleGuess("Costel Vlăsceanu", "Hora de la Lunca Mare")), "suggest-small-phone.png")

    @Test @Config(qualifiers = "w844dp-h390dp-land-xxhdpi")
    fun suggestionOnAPhoneSideways() = player(LyricsUi.Suggest(ro.cristiancasapu.karaoke.lyrics.TitleGuess("Costel Vlăsceanu", "Hora de la Lunca Mare")), "suggest-phone-land.png")

    @Test @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun coverOnATablet() = player(shown, "cover-tablet.png")

    @Test @Config(qualifiers = "w800dp-h1280dp-port-xhdpi")
    fun coverOnATabletUpright() = player(shown, "cover-tablet-port.png")

    @Test @Config(qualifiers = "w600dp-h360dp-land-xhdpi")
    fun shownOnATinyPhoneSideways() = player(shown, "shown-tiny-land.png")

    private val busy = listOf(
        ro.cristiancasapu.karaoke.ui.activity.Task(1, ro.cristiancasapu.karaoke.ui.activity.TaskKind.CLEANUP, "Organizez librăria", 37, 412, "Lumenar - Zefirul - negativ.mp3"),
        ro.cristiancasapu.karaoke.ui.activity.Task(2, ro.cristiancasapu.karaoke.ui.activity.TaskKind.LYRICS, "Caut versurile · Lumenar - Zefirul", null, null, null),
    )
    private val result = ro.cristiancasapu.karaoke.ui.activity.Done(
        ro.cristiancasapu.karaoke.ui.activity.TaskKind.CLEANUP, "Am redenumit 372 · 21 nesigure · 7 neschimbate", true,
        ro.cristiancasapu.karaoke.ui.activity.DoneAction.Report("b1"),
    )

    @Test @Config(qualifiers = "w390dp-h844dp-port-xxhdpi")
    fun activityOnAPhoneUpright() = player(shown, "activity-phone-upright.png", running = busy, toast = result)

    @Test @Config(qualifiers = "w600dp-h360dp-land-xhdpi")
    fun activityOnATinyPhoneSideways() = player(shown, "activity-tiny-land.png", running = busy, toast = result)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun activityOnATablet() = player(shown, "activity-tablet.png", running = busy, toast = result)

    private fun cleanupShots(name: String) {
        val lines = (1..12).map { n ->
            ro.cristiancasapu.karaoke.library.cleanup.ReportLine(
                "Track $n (Backing Track) (MDX v2 Voc FT) (transposed).mp3",
                if (n % 5 == 0) null else "Lumenar și Prietenii - Dacă zefirul s-ar opri $n - negativ.mp3",
                when { n % 5 == 0 -> ro.cristiancasapu.karaoke.library.cleanup.LineStatus.UNCHANGED; n % 3 == 0 -> ro.cristiancasapu.karaoke.library.cleanup.LineStatus.UNSURE; else -> ro.cristiancasapu.karaoke.library.cleanup.LineStatus.RENAMED },
                if (n % 5 == 0) "numele nu poate fi citit" else null,
                source = if (n % 3 == 0) "AI" else "PROVIDER",
            )
        }
        val r = ro.cristiancasapu.karaoke.library.cleanup.Report(372, 21, 7, 2, lines)
        rule.setContent {
            KaraokeTheme {
                ro.cristiancasapu.karaoke.ui.cleanup.CleanupReportScreen(r, onUndo = {}, onBack = {})
            }
        }
        shot(name)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun cleanupOnASmallPhone() = cleanupShots("cleanup-small-phone.png")

    @Test @Config(qualifiers = "w844dp-h390dp-land-xxhdpi")
    fun cleanupOnAPhoneSideways() = cleanupShots("cleanup-phone-land.png")

    @Test @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun cleanupOnATablet() = cleanupShots("cleanup-tablet.png")
}
