package ro.cristiancasapu.karaoke.library.tags

import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ro.cristiancasapu.karaoke.library.PendingWrites
import java.io.File

/** Spec „Favorite și stele”: the rating reaches the file only once the song is no longer loaded, safely. */
class RatingWriterTest {
    @get:Rule val tmp = TemporaryFolder()

    /** A fake queue as Settings keeps it. */
    private class Queue(entries: List<PendingWrites.Entry>, val ratings: Map<String, Int>) {
        val q = entries.associateBy { it.path }.toMutableMap()
        fun writer(write: (File, Int?) -> WriteResult) = RatingWriter(
            pending = { q.values.toList() },
            ratings = { ratings },
            done = { q.remove(it) },
            retry = { p, stamp ->
                q[p] = q.getValue(p).let { e -> if (stamp == null) e.copy(attempts = e.attempts + 1) else e.copy(size = stamp.first, modified = stamp.second) }
            },
            write = write,
        )
    }

    private fun song(name: String) = tmp.newFile(name).apply { writeBytes(ByteArray(10)) }
    private fun entry(f: File) = PendingWrites.Entry(f.path, f.length(), f.lastModified(), 0)
    private val ok: (File, Int?) -> WriteResult = { _, _ -> WriteResult.Ok(Tags(null, null, null, null, null)) }

    @Test
    fun skipsLoadedPath() = runBlocking {
        val a = song("Melodia Unu.mp3"); val b = song("Melodia Doi.mp3")
        val written = mutableListOf<String>()
        val q = Queue(listOf(entry(a), entry(b)), mapOf(a.path to 5, b.path to 4))
        val r = q.writer { f, _ -> written.add(f.path); ok(f, null) }.flush(a.path)
        assertEquals(FlushResult(1, 0, 0), r)
        assertEquals(listOf(b.path), written)
        assertEquals(setOf(a.path), q.q.keys)
    }

    @Test
    fun missingFileDropped() = runBlocking {
        val q = Queue(listOf(PendingWrites.Entry(File(tmp.root, "dispărut.mp3").path, 1, 1, 0)), emptyMap())
        assertEquals(FlushResult(0, 1, 0), q.writer(ok).flush(null))
        assertTrue(q.q.isEmpty())
    }

    @Test
    fun changedStampPostpones() = runBlocking {
        val a = song("Melodia Unu.mp3")
        var calls = 0
        val q = Queue(listOf(entry(a).copy(size = 999)), mapOf(a.path to 4))
        assertEquals(FlushResult(0, 0, 1), q.writer { f, s -> calls++; ok(f, s) }.flush(null))
        assertEquals(0, calls)
        assertEquals(a.length(), q.q.getValue(a.path).size)
        assertEquals(0, q.q.getValue(a.path).attempts)
    }

    @Test
    fun failureRetriesThenDrops() = runBlocking {
        val a = song("Melodia Unu.mp3")
        val q = Queue(listOf(entry(a)), mapOf(a.path to 4))
        val w = q.writer { _, _ -> WriteResult.Failed("io") }
        assertEquals(FlushResult(0, 0, 0), w.flush(null))
        assertEquals(FlushResult(0, 0, 0), w.flush(null))
        assertEquals(FlushResult(0, 1, 0), w.flush(null))
        assertTrue(q.q.isEmpty())
    }

    @Test
    fun clearWritesNull() = runBlocking {
        val a = song("Melodia Unu.mp3")
        val got = mutableListOf<Int?>()
        val q = Queue(listOf(entry(a)), emptyMap())
        assertEquals(FlushResult(1, 0, 0), q.writer { f, s -> got.add(s); ok(f, s) }.flush(null))
        assertEquals(listOf<Int?>(null), got)
        assertTrue(q.q.isEmpty())
    }
}

class RatingTriggersTest {
    @Test
    fun nothingBeforeThePlayerIsConnected() = runBlocking {
        val connected = kotlinx.coroutines.flow.MutableStateFlow(false)
        val path = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
        val got = java.util.Collections.synchronizedList(mutableListOf<String?>())
        val job = launch(kotlinx.coroutines.Dispatchers.Unconfined) { RatingTriggers.loadedPaths(connected, path).collect { got.add(it) } }
        path.value = "/m/a.mp3"
        assertEquals(emptyList<String?>(), got.toList())
        connected.value = true
        path.value = "/m/b.mp3"
        path.value = "/m/b.mp3"
        path.value = null
        assertEquals(listOf("/m/a.mp3", "/m/b.mp3", null), got.toList())
        job.cancel()
    }
}
