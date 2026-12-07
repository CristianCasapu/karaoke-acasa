package ro.cristiancasapu.karaoke.ui.activity

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

/** Plan reparații D2: on a phone the result message never covers the buttons at the bottom of the screen. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w360dp-h640dp-port")
class ActivityFrameTest {
    @get:Rule val rule = createComposeRule()

    /**
     * On the player the toast sits at the top, away from the transport buttons; and it never takes room from the
     * screen (final review #7: a shorter screen flipped the tablet layout to the phone one for 6 s).
     */
    @Test
    fun onThePlayerTheToastLeavesTheButtonsAndTheScreenSize() {
        rule.setContent {
            KaraokeTheme {
                ActivityFrame(emptyList(), Done(TaskKind.RENAME, "Nu am putut găsi versurile", false, null), {}, {}, {}, toastAtTop = true) {
                    Box(Modifier.fillMaxSize().testTag("content")) {
                        Button(onClick = {}, modifier = Modifier.align(Alignment.BottomCenter).size(72.dp).testTag("play")) { Text("▶") }
                    }
                }
            }
        }
        val play = rule.onNodeWithTag("play").fetchSemanticsNode().boundsInRoot
        val toast = rule.onNodeWithText("Nu am putut găsi versurile").fetchSemanticsNode().boundsInRoot
        assertTrue("play $play, toast $toast", toast.bottom <= play.top)
        assertEquals(640f, rule.onNodeWithTag("content").fetchSemanticsNode().size.height / rule.density.density, 1f)
    }

    /** Elsewhere the toast stays over the bottom edge, as before, and the screen keeps its size. */
    @Test
    fun elsewhereTheScreenKeepsItsSize() {
        rule.setContent {
            KaraokeTheme {
                ActivityFrame(emptyList(), Done(TaskKind.RENAME, "Am redenumit", true, null), {}, {}, {}) {
                    Box(Modifier.fillMaxSize().testTag("content"))
                }
            }
        }
        assertEquals(640f, rule.onNodeWithTag("content").fetchSemanticsNode().size.height / rule.density.density, 1f)
    }
}
