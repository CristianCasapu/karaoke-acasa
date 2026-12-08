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
}
