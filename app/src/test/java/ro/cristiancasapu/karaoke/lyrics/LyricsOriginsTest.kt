package ro.cristiancasapu.karaoke.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** #57: where a song's saved lyrics came from, kept in the app's own data (next to the song stay only the lyrics). */
class LyricsOriginsTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun store() = LyricsOrigins(File(tmp.root, "date/origini.json"))
    private val a = "/storage/emulated/0/Music/Orizont - Norii tăi.mp3"
    private val b = "/storage/emulated/0/Music/Zefir - Drumul.mp3"

    @Test
    fun aSavedVersionKeepsItsSourceAndRef() {
        store().saved(a, "versuri_ro", "9f2c41d07a3b5e68")
        assertEquals(Origin("versuri_ro", "9f2c41d07a3b5e68"), store().get(a))
        assertNull(store().get(b))
    }

    @Test
    fun writtenByHandIsRemembered() {
        val s = store()
        s.written(a, "Unu\nDoi")
        assertTrue(s.get(a)!!.written)
        s.sent(a, "aaaa")
        assertEquals("aaaa", store().get(a)!!.sentRef)
        assertTrue(store().get(a)!!.written)
    }

    /** A version of a source saved over the owner's text: the text is no longer his. */
    @Test
    fun aSourceVersionOverWrittenLyricsEndsTheOwnership() {
        val s = store()
        s.written(a, "Unu\nDoi"); s.sent(a, "aaaa")
        s.saved(a, "lrclib", "bbbb")
        assertEquals(Origin("lrclib", "bbbb"), s.get(a))
    }

    /** His own text coming back from the server stays his: later edits still go up, and it is not his to report. */
    @Test
    fun hisOwnTextBackFromTheServerStaysHis() {
        val s = store()
        s.written(a, "Unu\nDoi"); s.sent(a, "aaaa")
        s.saved(a, "user", "aaaa")
        assertTrue(s.get(a)!!.written)
        // Somebody else's text for the same song is not his.
        s.saved(a, "user", "cccc")
        assertFalse(s.get(a)!!.written)
    }

    @Test
    fun aReportIsRememberedUntilOtherLyricsCome() {
        val s = store()
        s.saved(a, "genius", "aaaa")
        s.reported(a)
        assertTrue(store().get(a)!!.reported)
        s.saved(a, "genius", "bbbb")
        assertFalse(s.get(a)!!.reported)
        // Old lyrics without an origin can be reported too.
        s.reported(b)
        assertEquals(Origin(reported = true), s.get(b))
    }

    @Test
    fun originsFollowMovesAndGoWithDeletedSongs() {
        val s = store()
        s.saved(a, "genius", "aaaa"); s.written(b, "x")
        s.moved(mapOf(a to "/storage/emulated/0/Music/Nou/Orizont - Norii tăi.mp3"))
        assertNull(s.get(a))
        assertEquals("aaaa", s.get("/storage/emulated/0/Music/Nou/Orizont - Norii tăi.mp3")!!.ref)
        s.removed(listOf(b))
        assertNull(s.get(b))
    }

    @Test
    fun aBrokenFileIsAnEmptyStoreNotACrash() {
        File(tmp.root, "date").mkdirs()
        File(tmp.root, "date/origini.json").writeText("{ nu e json")
        assertNull(store().get(a))
        store().written(a, "x")
        assertTrue(store().get(a)!!.written)
    }

    /**
     * Review 2026-12-09: the text is his only while it is the text he wrote. A file put in its place (lyrics that
     * came with a negative, a copy from a computer) is not, whatever the path remembers.
     */
    @Test
    fun ownershipIsOfTheTextNotOfThePath() {
        val s = store()
        s.written(a, "Unu\nDoi")
        assertTrue(s.get(a)!!.owns("Unu\nDoi"))
        assertFalse(s.get(a)!!.owns("Alt text"))
        assertFalse(Origin("genius", "aaaa").owns("Unu\nDoi"))
        // An edit of his own text keeps what the server called the earlier form.
        s.sent(a, "aaaa"); s.written(a, "Unu\nDoi\nTrei")
        assertTrue(s.get(a)!!.owns("Unu\nDoi\nTrei"))
        assertEquals("aaaa", s.get(a)!!.sentRef)
    }

    /** Review 2026-12-09: the file is read once, not at every question; another instance sees what this one wrote. */
    @Test
    fun readsDoNotGoToTheDiskEveryTime() {
        val f = File(tmp.root, "date/origini.json")
        store().saved(a, "genius", "aaaa")
        assertEquals("aaaa", store().get(a)!!.ref)
        // Even with the file gone, what is known stays known, and the next change writes it all back.
        f.delete()
        assertEquals("aaaa", store().get(a)!!.ref)
        store().reported(b)
        assertTrue(f.readText().contains("aaaa"))
    }
}
