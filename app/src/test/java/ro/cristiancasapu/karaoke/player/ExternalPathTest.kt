package ro.cristiancasapu.karaoke.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExternalPathTest {
    @Test
    fun onlySharedStorageFilesAreAccepted() {
        val private = File.createTempFile("cfg", ".mp3")
        try {
            assertFalse(ExternalAudio.allowed(private))
        } finally {
            private.delete()
        }
        assertFalse(ExternalAudio.allowed(File("/storage/emulated/0/nu-exista.mp3")))
    }

    @Test
    fun contentLinksAreRecognized() {
        assertTrue(ExternalAudio.isLink("content://com.android.providers/document/123"))
        assertFalse(ExternalAudio.isLink("/storage/emulated/0/Music/a.mp3"))
    }
}
