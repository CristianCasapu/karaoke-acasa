package ro.cristiancasapu.karaoke.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class SidecarTest {
    @Test
    fun sameBaseNameNextToTheSong() {
        val audio = File("/m/Ce-ți doresc eu ție: 2.mp3")
        assertEquals(File("/m/Ce-ți doresc eu ție: 2.lrc"), Sidecar.lrc(audio))
        assertEquals(File("/m/Ce-ți doresc eu ție: 2.txt"), Sidecar.txt(audio))
    }

    @Test
    fun cedillaNameKeepsItsOwnSpelling() {
        val audio = File("/m/Ce-\u0163i doresc.mp3")
        assertEquals(File("/m/Ce-\u0163i doresc.lrc"), Sidecar.lrc(audio))
    }

    @Test
    fun dotsInNameAndNoExtension() {
        assertEquals(File("/m/A.B. - C.lrc"), Sidecar.lrc(File("/m/A.B. - C.flac")))
        assertEquals(File("/m/fara.lrc"), Sidecar.lrc(File("/m/fara")))
    }
}
