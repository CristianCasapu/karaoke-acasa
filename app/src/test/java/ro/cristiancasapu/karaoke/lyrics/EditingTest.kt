package ro.cristiancasapu.karaoke.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditingTest {
    @Test
    fun replaceAllWholeWordsKeepsCase() {
        val t = "Inima mea, inima ta\nINIMA noastră, inimaginabil"
        assertEquals(
            "Inimă mea, inimă ta\nINIMĂ noastră, inimaginabil",
            ReplaceAll.apply(t, "inima", "inimă", wholeWords = true).text,
        )
        assertEquals(3, ReplaceAll.apply(t, "inima", "inimă", wholeWords = true).count)
    }

    @Test
    fun replaceAllInsideWordsWhenAsked() {
        assertEquals("ăă ăbc", ReplaceAll.apply("aa abc", "a", "ă", wholeWords = false).text)
        assertEquals(3, ReplaceAll.apply("aa abc", "a", "ă", wholeWords = false).count)
    }

    @Test
    fun emptySearchChangesNothing() {
        assertEquals(ReplaceAll.Result("abc", 0), ReplaceAll.apply("abc", "", "x", wholeWords = true))
    }

    @Test
    fun editedLrcIsMarkedWithTagAndKeepsTimes() {
        val original = Lyrics(true, listOf(LrcLine(1000, "Esti"), LrcLine(2500, "si eu")), "Esti\nsi eu")
        val edited = Edits.applyLines(original, listOf("Ești", "și eu"))
        assertEquals(listOf(1000L, 2500L), edited.lines.map { it.timeMs })
        assertEquals("Ești\nși eu", edited.text)
        assertTrue(Edits.isMarked(edited))
        assertFalse(Edits.isMarked(original))
    }

    @Test
    fun editedTextKeepsStanzas() {
        val original = Lyrics(false, emptyList(), "a\n\nb")
        val edited = Edits.applyText(original, "a\n\nb corect\n")
        assertEquals("a\n\nb corect", edited.text)
        assertFalse(edited.synced)
    }
}
