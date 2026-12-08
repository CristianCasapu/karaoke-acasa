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

    // ---- #54: the labels are plain rows in the editor ----

    @Test
    fun editingTheTextKeepsOrChangesTheLabels() {
        val original = Lyrics(false, emptyList(), "a\n\nb", stanzas = listOf(Stanza(StanzaKind.VERSE, 0, 1), Stanza(StanzaKind.CHORUS, 1, 1)))
        assertEquals("a\n\n[Refren]\nb", Edits.editableText(original))
        val fixed = Edits.applyText(original, "a\n\n[Refren]\nbb")
        assertEquals("a\n\nbb", fixed.text)
        assertEquals(original.stanzas, fixed.stanzas)
        val moved = Edits.applyText(original, "[Refren]\na\n\nb")
        assertEquals(listOf(StanzaKind.CHORUS, StanzaKind.VERSE), moved.stanzas.map { it.kind })
        val none = Edits.applyText(original, "a\n\nb\n")
        assertEquals("a\n\nb", none.text)
        assertEquals(emptyList<Stanza>(), none.stanzas)
    }

    @Test
    fun editingSyncedLinesKeepsTheStructure() {
        val original = Lyrics(true, listOf(LrcLine(0, "a"), LrcLine(10, "b")), "a\nb", stanzas = listOf(Stanza(StanzaKind.VERSE, 0, 1), Stanza(StanzaKind.CHORUS, 1, 1)))
        assertEquals(original.stanzas, Edits.applyLines(original, listOf("a", "bb")).stanzas)
    }
}
