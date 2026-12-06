package ro.cristiancasapu.karaoke.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ro.cristiancasapu.karaoke.library.Track
import java.io.File

class ExternalAudioTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun aSharedFileIsFoundInTheLibraryByNameAndSize() {
        val a = tmp.newFolder("Pop").resolve("Cargo - Ploaia.mp3").apply { writeBytes(ByteArray(1234)) }
        val b = tmp.newFolder("Copii").resolve("Cargo - Ploaia.mp3").apply { writeBytes(ByteArray(99)) }
        val tracks = listOf(Track(b, "Ploaia", "Cargo", 0, 0), Track(a, "Ploaia", "Cargo", 0, 0))
        assertEquals(a, ExternalAudio.match("Cargo - Ploaia.mp3", 1234, tracks)?.file)
        assertEquals(b, ExternalAudio.match("Cargo - Ploaia.mp3", null, listOf(tracks[0]))?.file)
        assertNull(ExternalAudio.match("Cargo - Ploaia.mp3", null, tracks))
        assertNull(ExternalAudio.match("Altceva.mp3", 1234, tracks))
    }
}
