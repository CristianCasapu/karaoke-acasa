package ro.cristiancasapu.karaoke.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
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

    @Test
    fun renderPlayerOnAPhoneHeldSideways() {
        val player = PlayerConnection(ApplicationProvider.getApplicationContext(), connect = false)
        rule.setContent {
            KaraokeTheme {
                PlayerScreen(
                    NowPlaying("/s/a.mp3", "Movin' To The Sun (Pete Remix)", "Artist", true, 200_000),
                    player, LyricsUi.Message("Nu am găsit versurile acestei melodii."), 32, false,
                    onBack = {}, onFontChange = {}, onKaraokeChange = {}, onSearchAgain = {}, onEdit = {},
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
}
