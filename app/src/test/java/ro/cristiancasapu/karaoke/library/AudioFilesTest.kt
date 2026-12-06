package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AudioFilesTest {
    @Test
    fun onlyMp3AndMp4AreShown() {
        assertTrue(AudioFiles.allowed(File("/m/Paul/Zocatibu Rotubipi - Fibadece-ma (Backing Track).mp3")))
        assertTrue(AudioFiles.allowed(File("/m/Paul/VID-20261123-WA0000.MP4")))
        assertTrue(AudioFiles.allowed(File("/m/a.Mp3")))
        for (n in listOf("a.wav", "a.m4a", "a.flac", "a.ogg", "a.opus", "a.mp3.part", "mp3")) {
            assertFalse(n, AudioFiles.allowed(File("/m/$n")))
        }
    }
}
