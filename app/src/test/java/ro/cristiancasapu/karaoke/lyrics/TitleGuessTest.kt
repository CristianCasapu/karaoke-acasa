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
}
