package ro.cristiancasapu.karaoke.lyrics

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Plan #44/#45 Task 2: "Caută informații și versuri" for every selected song, one after the other. */
class BulkLyricsTest {
    private val a = File("/s/Muzică/a.mp3")
    private val b = File("/s/Muzică/b.mp3")
    private val c = File("/s/Muzică/c.mp3")

    @Test
    fun filesWithLyricsAreSkipped() = runBlocking {
        val calls = mutableListOf<String>()
        val r = BulkLyrics.run(listOf(a, b), hasLyrics = { it == a }, meta = { calls += "meta ${it.name}" }, find = { calls += "find ${it.name}"; BulkLyrics.Found.SAVED })
        assertEquals(BulkResult(2, 1, 1, false), r)
        assertEquals(listOf("meta b.mp3", "find b.mp3"), calls)
    }

    @Test
    fun eachMissingOneGetsInfoThenLyrics() = runBlocking {
        val calls = mutableListOf<String>()
        BulkLyrics.run(listOf(a, b), hasLyrics = { false }, meta = { calls += "meta ${it.name}" }, find = { calls += "find ${it.name}"; BulkLyrics.Found.NONE })
        assertEquals(listOf("meta a.mp3", "find a.mp3", "meta b.mp3", "find b.mp3"), calls)
    }

    @Test
    fun oneFailureDoesNotStopTheRest() = runBlocking {
        val r = BulkLyrics.run(listOf(a, b, c), hasLyrics = { false }, meta = {}, find = { if (it == b) throw java.io.IOException("x") else BulkLyrics.Found.SAVED })
        assertEquals(BulkResult(3, 2, 0, false), r)
    }

    @Test
    fun noServerStopsCleanly() = runBlocking {
        val r = BulkLyrics.run(listOf(a, b, c), hasLyrics = { false }, meta = {}, find = { if (it == b) throw BulkLyrics.NoServer() else BulkLyrics.Found.SAVED })
        assertEquals(BulkResult(3, 1, 0, true), r)
    }

    @Test
    fun progressCountsEveryFile() = runBlocking {
        val seen = mutableListOf<Pair<Int, Int>>()
        BulkLyrics.run(listOf(a, b), hasLyrics = { it == a }, meta = {}, find = { BulkLyrics.Found.SAVED }, progress = { d, t -> seen += d to t })
        assertEquals(listOf(1 to 2, 2 to 2), seen)
    }

    /** #54, D-0009: a song with several unsure versions is neither found nor lost: it waits for a choice. */
    @Test
    fun chooseIsCounted() = runBlocking {
        val r = BulkLyrics.run(listOf(a, b, c), hasLyrics = { false }, meta = {}, find = {
            when (it) { a -> BulkLyrics.Found.SAVED; b -> BulkLyrics.Found.CHOOSE; else -> BulkLyrics.Found.NONE }
        })
        assertEquals(BulkResult(total = 3, found = 1, skipped = 0, stopped = false, choose = 1), r)
    }
}
