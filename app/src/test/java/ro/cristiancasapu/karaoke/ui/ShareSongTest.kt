package ro.cristiancasapu.karaoke.ui

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Owner, 2026-12-08: the song's menu sends the lyrics as text and the audio file as it is. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ShareSongTest {
    @Test
    fun theKindOfFileIsToldByItsName() {
        assertEquals("audio/mpeg", ShareSong.mime("Orizont - Norii tăi - negativ.mp3"))
        assertEquals("video/mp4", ShareSong.mime("a.MP4"))
        assertEquals("audio/mp4", ShareSong.mime("a.m4a"))
        assertEquals("audio/*", ShareSong.mime("a.xyz"))
        assertEquals("audio/*", ShareSong.mime("fara extensie"))
    }

    @Test
    fun lyricsGoAsPlainText() {
        val i = ShareSong.lyricsIntent("Norii tăi\n\nUn vers")
        assertEquals(Intent.ACTION_SEND, i.action)
        assertEquals("text/plain", i.type)
        assertEquals("Norii tăi\n\nUn vers", i.getStringExtra(Intent.EXTRA_TEXT))
    }

    @Test
    fun theAudioGoesAsAStreamTheReceiverMayRead() {
        val uri = Uri.parse("content://media/external/audio/media/42")
        val i = ShareSong.audioIntent(uri, "Orizont - Norii tăi - negativ.mp3")
        assertEquals(Intent.ACTION_SEND, i.action)
        assertEquals("audio/mpeg", i.type)
        @Suppress("DEPRECATION")
        assertEquals(uri, i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertEquals(uri, i.clipData!!.getItemAt(0).uri)
        assertTrue(i.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        // only reading: the receiver can never change the owner's file
        assertEquals(0, i.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    }

    private val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()

    /** FileProvider remembers its folders for the whole run, and every test here gets new ones: it is made to look again. */
    @org.junit.Before @org.junit.After
    fun forgetTheFolders() {
        val cache = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.get(null) as MutableMap<*, *>
        synchronized(cache) { cache.clear() }
    }
    private fun onDevice(name: String) = java.io.File(
        java.io.File(android.os.Environment.getExternalStorageDirectory(), "Music/Petrecere").apply { mkdirs() }, name,
    ).apply { writeBytes(ByteArray(16)) }

    /**
     * Emulator, 2026-12-08: with MediaStore's address Android's share window showed a number ("1000000482") for the
     * song. The file goes under its own name, as it is, without a copy.
     */
    @Test
    fun theSongGoesUnderItsOwnName() {
        val f = onDevice("Orizont - Norii tăi - negativ.mp3")
        val uri = ShareSong.audioUri(ctx, f)!!
        assertEquals(ctx.packageName + ".files", uri.authority)
        assertEquals("Orizont - Norii tăi - negativ.mp3", uri.lastPathSegment)
        // What the share window and the receiving program ask for.
        ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, "flags"), null, null, null)!!.use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(f.name, c.getString(c.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)))
        }
        assertTrue("no copy is made", java.io.File(ctx.cacheDir, "share").listFiles().isNullOrEmpty())
    }

    /** Only songs are handed out: any other file next to them is not, whoever asks. */
    @Test
    fun onlyASongIsHandedOut() {
        assertEquals(null, ShareSong.audioUri(ctx, onDevice("Orizont - Norii tăi - negativ.txt")))
        assertEquals(null, ShareSong.audioUri(ctx, onDevice("notite")))
        assertEquals(null, ShareSong.audioUri(ctx, java.io.File(android.os.Environment.getExternalStorageDirectory(), "Music/lipsa.mp3")))
    }
}
