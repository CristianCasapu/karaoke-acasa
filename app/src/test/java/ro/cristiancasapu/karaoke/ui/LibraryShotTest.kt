package ro.cristiancasapu.karaoke.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ro.cristiancasapu.karaoke.library.Entry
import ro.cristiancasapu.karaoke.library.Roots
import ro.cristiancasapu.karaoke.library.Sort
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.player.NowPlaying
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import java.io.File

/** Renders the library navigator at tablet size into build/shots, so the design can be looked at without a device. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class LibraryShotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val music = File("/s/Music")
    private fun song(dir: String, name: String, artist: String, sec: Long) = Entry.Song(Track(File("$dir/$name.mp3"), name, artist, sec * 1000, 0))
    private val tree = mapOf(
        Roots.HOME to listOf(Entry.Folder(music, 57, 0, 0), Entry.Folder(File("/s/Download"), 12, 0, 0)),
        music to listOf(Entry.Folder(File("/s/Music/Muzică populară"), 20, 0, 0), Entry.Folder(File("/s/Music/Pop românesc"), 25, 0, 0), Entry.Folder(File("/s/Music/Negative"), 12, 0, 0)),
        File("/s/Music/Pop românesc") to listOf(
            song("/s/Music/Pop românesc", "Dacă zefirul s-ar opri", "Lumenar", 237),
            song("/s/Music/Pop românesc", "Te-am sărutat pe gânduri", "Mircea Vintilă", 194),
            song("/s/Music/Pop românesc", "Pentru un prieten (negativ)", "Mihai Constantinescu", 181),
            song("/s/Music/Pop românesc", "Omul din viața mea", "Cătălin Crișan", 162),
        ),
    )

    @Test
    fun renderNavigator() {
        rule.setContent {
            KaraokeTheme(dark = false) {
                LibraryScreen(
                    root = Roots.HOME, roots = listOf(music, File("/s/Download")), sort = Sort.AZ,
                    entriesOf = { d, _, _ -> if (d == Roots.HOME || d == music) tree[d].orEmpty() else tree[File("/s/Music/Pop românesc")].orEmpty() },
                    nowPlaying = NowPlaying("/s/Music/Pop românesc/Dacă zefirul s-ar opri.mp3", "Dacă zefirul s-ar opri", "Lumenar", true, 237_000),
                    onPlay = { _, _ -> }, onOpenPlayer = {}, onToggle = {}, onSort = {},
                    onCreateFolder = { _, _ -> null }, onMove = { _, _ -> null }, onRename = { _, _ -> null },
                    onSettings = {}, onAbout = {}, refreshKey = 0,
                )
            }
        }
        rule.onAllNodesWithText("Pop românesc")[0].performClick()
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val out = File("build/shots").apply { mkdirs() }.resolve("library.png")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(out.length() > 0)
    }
}
