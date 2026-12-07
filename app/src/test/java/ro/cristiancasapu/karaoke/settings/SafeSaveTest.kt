package ro.cristiancasapu.karaoke.settings

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Plan reparații B7: a full disk while saving a rating must not crash the app; the user is told instead. */
class SafeSaveTest {
    @Test
    fun aFailedSaveIsReportedNotThrown() = runTest {
        val seen = mutableListOf<Exception>()
        val r = SafeSave.run({ seen += it }) { throw IOException("disc plin") }
        assertNull(r)
        assertEquals("IOException", seen.single().javaClass.simpleName)
    }

    @Test
    fun aGoodSaveReturnsItsValue() = runTest {
        assertEquals(3, SafeSave.run({ error("no") }) { 3 })
    }

    @Test
    fun cancellationStillCancels() = runTest {
        var thrown = false
        try { SafeSave.run({}) { throw CancellationException("stop") } } catch (e: CancellationException) { thrown = true }
        assertTrue(thrown)
    }
}
