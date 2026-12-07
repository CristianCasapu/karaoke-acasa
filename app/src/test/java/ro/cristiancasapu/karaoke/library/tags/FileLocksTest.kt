package ro.cristiancasapu.karaoke.library.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Spec „Favorite și stele”, safety: the organizer and the rating writer never touch the same file at once. */
class FileLocksTest {
    @Test
    fun locksSerializeSamePath() {
        val log = Collections.synchronizedList(mutableListOf<String>())
        val ts = (1..2).map {
            thread { FileLocks.withPath("/m/a.mp3") { log.add("start"); Thread.sleep(50); log.add("end") } }
        }
        ts.forEach { it.join() }
        assertEquals(listOf("start", "end", "start", "end"), log)
    }

    @Test
    fun differentPathsRunTogether() {
        val both = CountDownLatch(2)
        val ok = Collections.synchronizedList(mutableListOf<Boolean>())
        val ts = listOf("/m/a.mp3", "/m/b.mp3").map { p ->
            thread { FileLocks.withPath(p) { both.countDown(); ok.add(both.await(2, TimeUnit.SECONDS)) } }
        }
        ts.forEach { it.join() }
        assertEquals(listOf(true, true), ok)
    }

    @Test
    fun reentrantOnSameThread() {
        assertEquals(7, FileLocks.withPath("/m/c.mp3") { FileLocks.withPath("/m/c.mp3") { 7 } })
    }

    @Test
    fun mapEmptiesAfterUse() {
        FileLocks.withPath("/m/d.mp3") { }
        runCatching { FileLocks.withPath("/m/e.mp3") { error("x") } }
        assertTrue(FileLocks.size() == 0)
    }
}
