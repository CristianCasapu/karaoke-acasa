package ro.cristiancasapu.karaoke.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class DiacriticsTest {
    @Test
    fun legacyFormsBecomeCommaAndBreve() {
        // cedilla and a-tilde written escaped: the repo gate forbids them in sources
        assertEquals("și țara ȘI ȚARĂ să", Diacritics.fixLegacy("\u015fi \u0163ara \u015eI \u0162ARĂ s\u00e3"))
    }

    @Test
    fun correctTextIsUntouched() {
        val t = "Ești tot ce mai am, și știu"
        assertEquals(t, Diacritics.fixLegacy(t))
    }
}
