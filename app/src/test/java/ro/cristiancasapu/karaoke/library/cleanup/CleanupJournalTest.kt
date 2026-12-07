package ro.cristiancasapu.karaoke.library.cleanup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CleanupJournalTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun keeps5ManualAnd20Automatic() {
        val j = CleanupJournal(tmp.root)
        var clock = 0L
        j.now = { ++clock }
        repeat(8) { j.begin("m$it", manual = true); j.done("m$it") }
        repeat(25) { j.begin("a$it", manual = false); j.done("a$it") }
        val list = j.list()
        assertEquals(5, list.count { it.manual })
        assertEquals(20, list.count { !it.manual })
        assertTrue(list.any { it.id == "m7" } && list.none { it.id == "m2" })
        assertTrue(list.any { it.id == "a24" } && list.none { it.id == "a4" })
    }

    @Test
    fun pendingIsTheUnfinishedBatch() {
        val j = CleanupJournal(tmp.root)
        j.begin("x", manual = false)
        assertEquals("x", j.pending())
        j.done("x")
        assertEquals(null, j.pending())
    }
}
