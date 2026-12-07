package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme
import java.io.File

/** Plan reparații D3: a folder with music never looks empty in the picker: each shows how many songs it holds. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro")
class FolderPickerTest {
    @get:Rule val rule = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun foldersShowTheirSongs() {
        val root = tmp.newFolder("Muzică")
        val pop = File(root, "Pop").apply { mkdirs() }
        (1..3).forEach { File(pop, "Melodia $it.mp3").writeText("a") }
        File(pop, "Melodia 1.lrc").writeText("[00:01]a")
        rule.setContent { KaraokeTheme { FolderPicker(root, 0, onDismiss = {}, onPick = {}, confirmText = false) } }
        // Counted in the background: the numbers come a moment later.
        rule.waitUntil(5_000) { rule.onAllNodesWithText("3 piese").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Pop").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("În acest dosar: 3 piese").fetchSemanticsNodes().isNotEmpty() }
    }

    /** Emulator 2026-12-07: the picker shows the same numbers as the library (its subfolders included), not a disk count. */
    @Test
    fun theLibrarysNumbersAreShown() {
        val root = tmp.newFolder("Muzică")
        val pop = File(root, "Pop").apply { mkdirs() }
        File(pop, "Melodia 1.mp3").writeText("a")
        rule.setContent { KaraokeTheme { FolderPicker(root, 0, onDismiss = {}, onPick = {}, confirmText = false, countOf = { if (it == pop) 7 else null }) } }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("7 piese").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Pop").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("În acest dosar: 7 piese").fetchSemanticsNodes().isNotEmpty() }
    }

    /** Plan #44/#45 Task 4: "Dosar nou" in the picker creates the folder where the picker is and picks it. */
    @Test
    fun aNewFolderFromThePickerReceivesTheSongs() {
        val root = tmp.newFolder("Muzică")
        var picked: File? = null
        rule.setContent {
            KaraokeTheme {
                FolderPicker(root, 2, onDismiss = {}, onPick = { picked = it }, confirmText = false,
                    onCreateFolder = { parent, name -> File(parent, name).mkdirs(); null })
            }
        }
        rule.onNodeWithText("Dosar nou").performClick()
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("Nou")
        rule.onNodeWithText("Bine").performClick()
        rule.waitForIdle()
        org.junit.Assert.assertEquals(File(root, "Nou"), picked)
    }
}

