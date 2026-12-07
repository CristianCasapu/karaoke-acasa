package ro.cristiancasapu.karaoke.ui.activity

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ActivityCenterTest {
    @After fun reset() = ActivityCenter.reset()

    @Test
    fun trackShowsRunningThenEmitsDone() = runTest(UnconfinedTestDispatcher()) {
        val gate = CompletableDeferred<Unit>()
        val done = async { ActivityCenter.finished.first() }
        val job = async {
            ActivityCenter.track(TaskKind.LYRICS, "Caut versurile · Lumenar - Zefirul") { p ->
                p.set(1, 3, "pas 1")
                gate.await()
                Outcome(42, "Am găsit versurile")
            }
        }
        val running = ActivityCenter.running.value.single()
        assertEquals("Caut versurile · Lumenar - Zefirul", running.label)
        assertEquals(1 to 3, running.done to running.total)
        assertEquals("pas 1", running.detail)
        gate.complete(Unit)
        assertEquals(42, job.await())
        val d = done.await()
        assertEquals(Done(TaskKind.LYRICS, "Am găsit versurile", true, null), d)
        assertTrue(ActivityCenter.running.value.isEmpty())
        assertEquals(d, ActivityCenter.recent.value.first())
    }

    @Test
    fun failureEmitsDoneWithError() = runTest(UnconfinedTestDispatcher()) {
        ActivityCenter.failText = "Nu a reușit."
        val done = async { ActivityCenter.finished.first() }
        var thrown: Throwable? = null
        launch {
            try {
                ActivityCenter.track<Unit>(TaskKind.META, "Caut albumul") { throw IOException("fără rețea") }
            } catch (e: IOException) {
                thrown = e
            }
        }.join()
        val d = done.await()
        assertFalse(d.ok)
        assertEquals("Nu a reușit.", d.message) // the app's text; "fără rețea" goes to the log
        assertTrue(thrown is IOException)
        assertTrue(ActivityCenter.running.value.isEmpty())
    }

    @Test
    fun quietOutcomeEmitsNothing() = runTest(UnconfinedTestDispatcher()) {
        ActivityCenter.track(TaskKind.LYRICS, "x") { Outcome(Unit, null) }
        assertTrue(ActivityCenter.recent.value.isEmpty())
    }
}
