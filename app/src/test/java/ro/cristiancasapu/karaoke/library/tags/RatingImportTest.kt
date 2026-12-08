package ro.cristiancasapu.karaoke.library.tags

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/** Spec „Favorite și stele”: ratings found in files the app has not seen yet come back (new files, reinstall). */
class RatingImportTest {
    @get:Rule val tmp = TemporaryFolder()

    /** Final review 2026-12-07: a renamed file was read again and a removed rating came back from another player's frame. */
    @Test
    fun aMovedFileStaysSeen() {
        val seen = RatingSeen(File(tmp.root, "ratings-seen.txt"))
        seen.add(listOf("/m/a.mp3"))
        seen.moved(mapOf("/m/a.mp3" to "/m/Artistul - Melodia.mp3", "/m/nou.mp3" to "/m/alt.mp3"))
        assertEquals(listOf("/m/alt.mp3"), seen.fresh(listOf("/m/Artistul - Melodia.mp3", "/m/alt.mp3")))
    }

    @Test
    fun firstRunReturnsAll() {
        val seen = RatingSeen(File(tmp.root, "ratings-seen.txt"))
        assertEquals(listOf("/m/a.mp3", "/m/b.mp3"), seen.fresh(listOf("/m/a.mp3", "/m/b.mp3")))
    }

    @Test
    fun secondRunOnlyNew() {
        val seen = RatingSeen(File(tmp.root, "ratings-seen.txt"))
        seen.add(listOf("/m/a.mp3"))
        assertEquals(listOf("/m/b.mp3"), seen.fresh(listOf("/m/a.mp3", "/m/b.mp3")))
        assertEquals(listOf("/m/b.mp3"), RatingSeen(File(tmp.root, "ratings-seen.txt")).fresh(listOf("/m/a.mp3", "/m/b.mp3")))
    }

    @Test
    fun importAdoptsOnlyUnknown() = runBlocking {
        val found = RatingImport.run(listOf("/m/a.mp3", "/m/b.mp3"), mapOf("/m/a.mp3" to 2), read = { 5 })
        assertEquals(mapOf("/m/b.mp3" to 5), found)
    }

    @Test
    fun importSkipsSlowFile() = runBlocking {
        val t0 = System.currentTimeMillis()
        val found = RatingImport.run(listOf("/m/a.mp3", "/m/b.mp3"), emptyMap(), perFileMs = 100, read = { f ->
            if (f.name == "a.mp3") { Thread.sleep(5_000); 3 } else 4
        })
        assertEquals(mapOf("/m/b.mp3" to 4), found)
        assertTrue(System.currentTimeMillis() - t0 < 2_000)
    }

    /** Plan reparații B2: files that never stop reading keep threads busy; after a few the pass stops. */
    @Test
    fun importStopsAfterAFewStuckFiles() = runBlocking {
        val release = java.util.concurrent.CountDownLatch(1)
        val reads = AtomicInteger()
        val stuck: (File) -> Int? = {
            reads.incrementAndGet()
            while (release.count > 0) try { release.await() } catch (e: InterruptedException) { /* ignores interrupts, like a stuck device read */ }
            // A released read needs a moment to end (CI, 2026-12-08: the next test started before the count went down).
            try { Thread.sleep(150) } catch (e: InterruptedException) { /* the same */ }
            null
        }
        try {
            val paths = listOf("/m/1.mp3", "/m/2.mp3", "/m/3.mp3", "/m/4.mp3", "/m/5.mp3")
            val pass = RatingImport.pass(paths, emptyMap(), read = stuck, perFileMs = 50)
            assertEquals(RatingImport.MAX_STUCK, reads.get())
            // Final review (#3): only the files really tried count as seen; the rest waits for the next pass.
            assertEquals(paths.take(RatingImport.MAX_STUCK), pass.tried)
            assertTrue(pass.stopped)
        } finally {
            release.countDown()
        }
        // Once the stuck reads end, the next pass works again. The test waits for that, so the count it leaves
        // behind does not stop the tests that follow.
        val until = System.currentTimeMillis() + 5_000
        var again = RatingImport.pass(listOf("/m/6.mp3"), emptyMap(), read = { 4 })
        while (again.stopped && System.currentTimeMillis() < until) {
            delay(20)
            again = RatingImport.pass(listOf("/m/6.mp3"), emptyMap(), read = { 4 })
        }
        assertEquals(mapOf("/m/6.mp3" to 4), again.found)
    }

    @Test
    fun importStopsOnCancel() = runBlocking {
        val reads = AtomicInteger()
        val job = async(Dispatchers.Default) {
            RatingImport.run((1..100).map { "/m/$it.mp3" }, emptyMap(), read = { reads.incrementAndGet(); Thread.sleep(20); 4 })
        }
        delay(150)
        job.cancel()
        val r = runCatching { job.await() }
        assertTrue(r.exceptionOrNull() is CancellationException)
        val after = reads.get()
        delay(200)
        assertTrue("reads went on after cancel: $after -> ${reads.get()}", reads.get() <= after + 1)
        assertTrue(after < 100)
    }
}
