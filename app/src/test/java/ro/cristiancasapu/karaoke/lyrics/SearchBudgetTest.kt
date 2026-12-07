package ro.cristiancasapu.karaoke.lyrics

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Owner 2026-12-07: a lyrics search, all steps together, ends in under a minute (plan reparații A3/A4). */
class SearchBudgetTest {
    @Test
    fun stepsShareOneMinute() = runTest {
        var now = 0L
        val b = SearchBudget(60_000) { now }
        assertEquals(60_000, b.left())
        now = 45_000
        assertEquals(15_000, b.left())
        now = 61_000
        assertEquals(0, b.left())
    }

    @Test
    fun aStepAfterTheDeadlineDoesNotStart() = runTest {
        var now = 0L
        val b = SearchBudget(60_000) { now }
        now = 60_000
        var started = false
        assertNull(b.step { started = true; 1 })
        assertTrue(!started)
    }

    @Test
    fun aStepIsCutAtTheDeadline() = runTest {
        val b = SearchBudget(1_000) { 0L }
        assertNull(b.step { delay(5_000); 1 })
        assertEquals(2, SearchBudget(1_000) { 0L }.step { 2 })
    }

    @Test
    fun aSmallerCapForTheSongDetails() = runTest {
        val b = SearchBudget(60_000) { 0L }
        assertNull(b.step(capMs = 100) { delay(5_000); 1 })
    }

    /** Final review (#1) and #47: the details get 8 s and still leave the server its whole 50 s inside the minute. */
    @Test
    fun theDetailsLeaveTheServerItsTime() {
        assertTrue(SearchBudget.META_MS >= 8_000)
        assertTrue(SearchBudget.META_MS + SearchBudget.SERVER_MS + 1_000 <= SearchBudget.TOTAL_MS)
    }
}
