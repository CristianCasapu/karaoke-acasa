package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Emulator 2026-12-07 (final review): a rating rewrites the song, and Android gives it a new "date added", so an old
 * song jumped to the top of "Cele mai noi". The app keeps the date the song had before it wrote to it.
 */
class AddedDatesTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun track(path: String, added: Long) = Track(File(path), null, null, 1000, added)

    @Test
    fun aRewrittenSongKeepsItsFirstDate() {
        val dates = AddedDates(File(tmp.root, "added-dates.txt"))
        dates.keep("/m/a.mp3", 100)
        dates.keep("/m/a.mp3", 900)
        val shown = dates.apply(listOf(track("/m/a.mp3", 5000), track("/m/b.mp3", 300)))
        assertEquals(listOf(100L, 300L), shown.map { it.dateAddedSec })
    }

    @Test
    fun theDateSurvivesARestartAndARename() {
        val file = File(tmp.root, "added-dates.txt")
        AddedDates(file).keep("/m/a.mp3", 100)
        AddedDates(file).moved(mapOf("/m/a.mp3" to "/m/Artistul - Melodia.mp3"))
        val shown = AddedDates(file).apply(listOf(track("/m/Artistul - Melodia.mp3", 5000)))
        assertEquals(100L, shown.single().dateAddedSec)
    }

    @Test
    fun anEarlierIndexDateWins() {
        val dates = AddedDates(File(tmp.root, "added-dates.txt"))
        dates.keep("/m/a.mp3", 900)
        assertEquals(500L, dates.apply(listOf(track("/m/a.mp3", 500))).single().dateAddedSec)
    }

    @Test
    fun aBrokenFileIsIgnored() {
        val file = File(tmp.root, "added-dates.txt").apply { writeText("gunoi\n/m/a.mp3\tx\n/m/b.mp3\t7\n") }
        val shown = AddedDates(file).apply(listOf(track("/m/a.mp3", 50), track("/m/b.mp3", 50)))
        assertEquals(listOf(50L, 7L), shown.map { it.dateAddedSec })
    }
}
