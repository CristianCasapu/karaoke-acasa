package ro.cristiancasapu.karaoke.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Owner, 2026-12-08: "Trimite versurile" sends them as text, the title and the artist on top, without times. */
class LyricsShareTest {
    private val timed = Lyrics(
        synced = true,
        lines = listOf(LrcLine(1_000, "V1"), LrcLine(2_000, "V2"), LrcLine(3_000, "R1"), LrcLine(4_000, "R2")),
        text = "V1\nV2\nR1\nR2",
        stanzas = listOf(Stanza(StanzaKind.VERSE, 0, 2), Stanza(StanzaKind.CHORUS, 2, 2)),
    )

    @Test
    fun titleArtistThenStanzas() {
        val t = LyricsShare.text("Norii tăi", "Orizont", timed, "Refren")
        assertEquals("Norii tăi – Orizont\n\nV1\nV2\n\nRefren\nR1\nR2", t)
        assertFalse(t.contains('['))
        assertFalse(Regex("""\d\d:\d\d""").containsMatchIn(t))
    }

    @Test
    fun withoutAnArtistOnlyTheTitle() {
        assertEquals("Norii tăi", LyricsShare.text("Norii tăi", null, timed, "Refren").lineSequence().first())
        assertEquals("Norii tăi", LyricsShare.text("Norii tăi", "  ", timed, "Refren").lineSequence().first())
    }

    @Test
    fun withoutStructureTheFileLinesStay() {
        val plain = Lyrics(synced = false, lines = emptyList(), text = "Unu\nDoi\n\n\n\nTrei\n")
        assertEquals("Norii tăi – Orizont\n\nUnu\nDoi\n\nTrei", LyricsShare.text("Norii tăi", "Orizont", plain, "Refren"))
    }

    @Test
    fun aVeryLongTextIsCut() {
        val long = Lyrics(synced = false, lines = emptyList(), text = (1..40_000).joinToString("\n") { "vers $it" })
        val t = LyricsShare.text("Norii tăi", "Orizont", long, "Refren")
        assertTrue(t.length <= LyricsShare.MAX)
        assertTrue(t.startsWith("Norii tăi – Orizont\n\nvers 1\n"))
    }
}
