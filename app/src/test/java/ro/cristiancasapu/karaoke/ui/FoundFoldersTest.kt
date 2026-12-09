package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.library.FoundFolder
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import java.io.File

/** Owner, 2026-12-09: the first start lists the folders found, all ticked, each with its songs. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w1280dp-h800dp-land")
class FoundFoldersTest {
    @get:Rule val rule = createComposeRule()
    private val music = File("/s/Music")
    private val karaoke = File("/s/Karaoke")
    private var sent: List<File>? = null

    private fun screen() = rule.setContent {
        KaraokeTheme { FirstRunFolders(listOf(FoundFolder(music, 3), FoundFolder(karaoke, 1)), onContinue = { sent = it }, onOther = {}) }
    }

    @Test
    fun allFoundFoldersAreCheckedAndContinueSendsThem() {
        screen()
        rule.onNodeWithTag("found-/s/Music").assertIsOn()
        rule.onNodeWithTag("found-/s/Karaoke").assertIsOn()
        rule.onNodeWithText("Continuă").performClick()
        assertEquals(listOf(music, karaoke), sent)
        rule.onNodeWithTag("found-/s/Karaoke").performClick()
        rule.onNodeWithText("Continuă").performClick()
        assertEquals(listOf(music), sent)
        rule.onNodeWithTag("found-/s/Music").performClick()
        rule.onNodeWithText("Continuă").assertIsNotEnabled()
        rule.onNodeWithTag("found-/s/Music").performClick()
        rule.onNodeWithText("Continuă").assertIsEnabled()
    }

    @Test
    fun eachFolderShowsItsSongCount() {
        screen()
        rule.onNodeWithText("Am găsit muzică în:").assertIsDisplayed()
        rule.onNodeWithText("3 piese", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Alt dosar…").assertIsDisplayed()
    }
}
