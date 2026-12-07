package ro.cristiancasapu.karaoke.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class TitleGuessTest {
    @Test
    fun tagsWin() {
        assertEquals(TitleGuess("Holograf", "Acasă"), TitleGuess.from("Holograf", "Acasă", "x.mp3"))
    }

    @Test
    fun fileNameWithArtistAndJunk() {
        assertEquals(TitleGuess("Holograf", "Sigur"), TitleGuess.from(null, null, "Holograf - Sigur (Official Video).mp3"))
        assertEquals(TitleGuess("Smiley", "Vals"), TitleGuess.from("", " ", "Smiley – Vals ft. Cineva [Lyrics].m4a"))
    }

    @Test
    fun trackNumberIsDropped() {
        assertEquals(TitleGuess(null, "Titlu"), TitleGuess.from(null, null, "01. Titlu.mp3"))
        assertEquals(TitleGuess("Iris", "De vei pleca"), TitleGuess.from(null, null, "07 - Iris - De vei pleca.flac"))
    }

    @Test
    fun tagTitleWithoutArtistUsesFileArtist() {
        assertEquals(TitleGuess("Iris", "De vei pleca"), TitleGuess.from(null, "De vei pleca", "Iris - De vei pleca.mp3"))
    }

    /** Plan reparații A2: a negative's tags carry the same junk as its file name; the lyrics search gets the clean title. */
    @Test
    fun tagTitleOfANegativeIsCleaned() {
        assertEquals(TitleGuess("Artistul Unu", "Melodia Unu"), TitleGuess.from("Artistul Unu", "Melodia Unu (Backing Track) (MDX v2 Voc FT)", "x.mp3"))
        assertEquals(TitleGuess("Artistul Unu", "Melodia Doi"), TitleGuess.from("Artistul Unu [Karaoke]", "Melodia Doi - negativ", "x.mp3"))
        assertEquals("Melodia Trei", TitleGuess.from(null, "Melodia Trei karaoke instrumental", "y.mp3").title)
    }

    /** A tag that is nothing but junk falls back to the file name, never to an empty search. */
    @Test
    fun aJunkOnlyTagFallsBackToTheFileName() {
        assertEquals("Melodia Patru", TitleGuess.from(null, "(Instrumental)", "Artistul Doi - Melodia Patru.mp3").title)
    }

    /** Plan reparații A1: the raw file name (without extension) travels with the guess, for the server's AI step. */
    @Test
    fun rawFileNameTravelsWithTheGuess() {
        assertEquals("Artistul Doi - Melodia Patru (negativ)", TitleGuess.from(null, null, "Artistul Doi - Melodia Patru (negativ).mp3").raw)
    }
}
