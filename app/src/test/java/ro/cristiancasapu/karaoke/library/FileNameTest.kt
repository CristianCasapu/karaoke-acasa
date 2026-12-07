package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Test

class FileNameTest {
    private fun p(n: String) = FileName.parse(n).let { it.artist to it.title }

    @Test
    fun artistDashTitle() {
        assertEquals("Lumenar" to "Dacă zefirul s-ar opri", p("Lumenar - Dacă zefirul s-ar opri"))
        assertEquals("Orizont" to "Norii tăi", p("Orizont – Norii tăi"))
        assertEquals("Phoenix" to "Andrii Popa", p("Phoenix-Andrii Popa".replace("-", " - ")))
    }

    @Test
    fun trackNumbersAndJunkAreDropped() {
        assertEquals("Lumenar" to "Zefirul", p("03 - Lumenar - Zefirul"))
        assertEquals("Lumenar" to "Zefirul", p("03. Lumenar - Zefirul (Official Video)"))
        assertEquals("Lumenar" to "Zefirul", p("Lumenar - Zefirul [Lyric Video] (HD)"))
        assertEquals("Lumenar" to "Zefirul", p("Lumenar_-_Zefirul"))
        // brackets never hold the title; a negative shows its own badge in the list
        assertEquals("Lumenar" to "Zefirul", p("Lumenar - Zefirul (negativ)"))
        assertEquals("Lumenar" to "Zefirul", p("Lumenar - Zefirul (Live)"))
        assertEquals("Lumenar" to "Zefirul", p("Lumenar - Zefirul (Videoclip Oficial)"))
    }

    @Test
    fun noDashMeansTitleOnly() {
        assertEquals(null to "Zefirul", p("Zefirul"))
        assertEquals(null to "Track 05", p("Track 05"))
        assertEquals(null to "Ce frumoasă e iubirea", p("07 Ce frumoasă e iubirea"))
    }

    @Test
    fun missingMetadataIsFilledFromTheFileName() {
        val f = java.io.File("/m/Lumenar - Zefirul.mp3")
        assertEquals("Lumenar" to "Zefirul", FileName.complete(f, null, null))
        assertEquals("Lumenar" to "Zefirul", FileName.complete(f, "<unknown>", "Lumenar - Zefirul"))
        assertEquals("Iris" to "Floare de nu-mă-uita", FileName.complete(f, "Iris", "Floare de nu-mă-uita"))
        assertEquals("Lumenar" to "Zefirul", FileName.complete(f, "Lumenar", null))
    }
}
