package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Test

class FileNameTest {
    private fun p(n: String) = FileName.parse(n).let { it.artist to it.title }

    @Test
    fun artistDashTitle() {
        assertEquals("Cargo" to "Dacă ploaia s-ar opri", p("Cargo - Dacă ploaia s-ar opri"))
        assertEquals("Holograf" to "Ochii tăi", p("Holograf – Ochii tăi"))
        assertEquals("Phoenix" to "Andrii Popa", p("Phoenix-Andrii Popa".replace("-", " - ")))
    }

    @Test
    fun trackNumbersAndJunkAreDropped() {
        assertEquals("Cargo" to "Ploaia", p("03 - Cargo - Ploaia"))
        assertEquals("Cargo" to "Ploaia", p("03. Cargo - Ploaia (Official Video)"))
        assertEquals("Cargo" to "Ploaia", p("Cargo - Ploaia [Lyric Video] (HD)"))
        assertEquals("Cargo" to "Ploaia", p("Cargo_-_Ploaia"))
        // brackets never hold the title; a negative shows its own badge in the list
        assertEquals("Cargo" to "Ploaia", p("Cargo - Ploaia (negativ)"))
        assertEquals("Cargo" to "Ploaia", p("Cargo - Ploaia (Live)"))
        assertEquals("Cargo" to "Ploaia", p("Cargo - Ploaia (Videoclip Oficial)"))
    }

    @Test
    fun noDashMeansTitleOnly() {
        assertEquals(null to "Ploaia", p("Ploaia"))
        assertEquals(null to "Track 05", p("Track 05"))
        assertEquals(null to "Ce frumoasă e iubirea", p("07 Ce frumoasă e iubirea"))
    }

    @Test
    fun missingMetadataIsFilledFromTheFileName() {
        val f = java.io.File("/m/Cargo - Ploaia.mp3")
        assertEquals("Cargo" to "Ploaia", FileName.complete(f, null, null))
        assertEquals("Cargo" to "Ploaia", FileName.complete(f, "<unknown>", "Cargo - Ploaia"))
        assertEquals("Iris" to "Floare de nu-mă-uita", FileName.complete(f, "Iris", "Floare de nu-mă-uita"))
        assertEquals("Cargo" to "Ploaia", FileName.complete(f, "Cargo", null))
    }
}
