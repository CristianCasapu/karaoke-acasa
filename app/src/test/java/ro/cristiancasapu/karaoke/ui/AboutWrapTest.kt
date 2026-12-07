package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

/**
 * Plan reparații D4: on a 360 dp phone the „Despre” texts break only between words, and no paragraph line ends
 * with a lone short word (an orphan) or splits the source address.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ro-w360dp-h800dp-port")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AboutWrapTest {
    @get:Rule val rule = createComposeRule()

    private fun lines(): List<List<String>> {
        rule.setContent { KaraokeTheme { AboutScreen(firstTime = false, onClose = {}) } }
        return rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)).fetchSemanticsNodes().map { n ->
            val out = mutableListOf<TextLayoutResult>()
            n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(out)
            val r = out.single()
            val t = r.layoutInput.text.text
            (0 until r.lineCount).map { t.substring(r.getLineStart(it), r.getLineEnd(it)) }
        }
    }

    @Test
    fun textsBreakOnlyBetweenWords() {
        val all = lines()
        for (ls in all) for (i in 0 until ls.size - 1) {
            val l = ls[i]
            // An address may break after a "/", never elsewhere inside a word.
            assertTrue("broken inside a word: «$l» / «${ls[i + 1]}»", l.endsWith(" ") || l.endsWith("\n") || l.endsWith("/"))
        }
        for (ls in all) for (l in ls) {
            val words = l.trim().split(' ').filter { it.isNotEmpty() }
            assertTrue("orphan line «$l» in $ls", ls.size == 1 || words.size != 1 || words[0].length > 12)
        }
    }
}
