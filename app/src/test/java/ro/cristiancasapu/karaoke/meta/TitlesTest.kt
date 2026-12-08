package ro.cristiancasapu.karaoke.meta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Owner, 2026-12-08: what the server found goes into the file only when it is about the same title. */
class TitlesTest {
    @Test
    fun capitalsDiacriticsAndSignsDoNotCount() {
        assertTrue(Titles.same("Ți-am dat un inel", "ti-am dat un inel"))
        assertTrue(Titles.same("ACASĂ, DORULUI!", "Acasa dorului"))
        // the old letters with a cedilla, as some pages still write them
        assertTrue(Titles.same("\u0162i-am dat un inel", "Ți-am dat un inel"))
        assertTrue(Titles.same("  Norii   tăi ", "Norii tăi"))
    }

    @Test
    fun whatStandsInBracketsDoesNotCount() {
        assertTrue(Titles.same("Norii tăi (Live)", "Norii tăi"))
        assertTrue(Titles.same("Norii tăi", "Norii tăi [Official Video] (feat. Lumenar)"))
        // a title that is only a bracket is compared as it is
        assertTrue(Titles.same("(Acasă)", "Acasă"))
    }

    @Test
    fun otherWordsAndOtherNumbersAreAnotherSong() {
        assertFalse(Titles.same("20 de zile", "100 de zile"))
        assertFalse(Titles.same("Norii tăi", "Norii tăi 2"))
        assertFalse(Titles.same("Norii tăi", "Norii"))
        assertFalse(Titles.same("Norii tăi", "Norii tăi - Remix"))
    }

    @Test
    fun nothingIsNeverTheSame() {
        assertFalse(Titles.same(null, "Norii"))
        assertFalse(Titles.same("Norii", " "))
        assertFalse(Titles.same("!!!", "???"))
    }

    /**
     * Owner, 2026-12-08 (library organising): the song keeps the way its title is written; from the server's
     * spelling only the diacritics are taken. "20 de zile" does not become "20 De Zile".
     */
    @Test
    fun theSongKeepsItsWritingAndGetsTheDiacritics() {
        assertEquals("20 de zile", Titles.spelling("20 de zile", "20 De Zile"))
        assertEquals("Norii tăi", Titles.spelling("Norii tai", "Norii Tăi"))
        assertEquals("norii tăi", Titles.spelling("norii tai", "Norii tăi (Live)"))
        assertEquals("OMULE ÎN LUME", Titles.spelling("OMULE IN LUME", "Omule în lume"))
        assertEquals("Ți-am dat un inel", Titles.spelling("Ti-am dat un inel", "Ți-am dat un inel [Official Video]"))
        assertEquals("Acasă, dorului", Titles.spelling("Acasa, dorului", "ACASĂ DORULUI"))
    }

    @Test
    fun wordsJoinedAnotherWayTakeTheServersSpellingWithoutBrackets() {
        assertEquals("Ți-am dat un inel", Titles.spelling("Ti am dat un inel", "Ți-am dat un inel (Live)"))
        // not the same title at all: nothing is taken
        assertEquals("20 de zile", Titles.spelling("20 de zile", "100 de zile"))
    }
}
