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

    /**
     * Plan reparații B4: a file missing at write time may be in the middle of a rename (the queue is remapped right
     * after); it waits a pass per attempt and is dropped only after MAX_ATTEMPTS.
     */
    @Test
    fun missingFileWaitsThenDrops() = runBlocking {
        val q = Queue(listOf(PendingWrites.Entry(File(tmp.root, "dispărut.mp3").path, 1, 1, 0)), emptyMap())
        val w = q.writer(ok)
        assertEquals(FlushResult(0, 0, 1), w.flush(null))
        assertEquals(1, q.q.values.single().attempts)
        assertEquals(FlushResult(0, 0, 1), w.flush(null))
        assertEquals(FlushResult(0, 1, 0), w.flush(null))
        assertTrue(q.q.isEmpty())
    }

    /** Final review (#12): a song on a card that is not mounted (its folder is missing too) waits, without attempts. */
    @Test
    fun aSongOnAMissingCardWaitsForIt() = runBlocking {
        val q = Queue(listOf(PendingWrites.Entry(File(tmp.root, "card/Muzică/Melodia Unu.mp3").path, 1, 1, 0)), emptyMap())
        val w = q.writer(ok)
        repeat(5) { assertEquals(FlushResult(0, 0, 1), w.flush(null)) }
        assertEquals(0, q.q.values.single().attempts)
    }

    /** Plan reparații B3: a song outside the folders chosen in Settings is never written; it leaves the queue. */
    @Test
    fun songsOutsideTheChosenFoldersAreNotWritten() = runBlocking {
        val a = song("Melodia Unu.mp3"); val b = song("Melodia Doi.mp3")
        val q = Queue(listOf(entry(a), entry(b)), mapOf(a.path to 5, b.path to 4))
        val written = mutableListOf<String>()
        val w = q.writer { f, s -> written += f.path; ok(f, s) }
        // Final review (#14): the one left out counts as given up, so it reaches the log.
        assertEquals(FlushResult(1, 1, 0), RatingWriter(w.pending, w.ratings, w.done, w.retry, w.write, allowed = { it == a.path }).flush { null })
        assertEquals(listOf(a.path), written)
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
    /**
     * Emulator test 2026-12-07: a written file left Android's media index (the copy is renamed over it), and after a
     * restart the song was gone from the library. Every written file is handed over to be indexed again.
     */
    @Test
    fun writtenFilesAreHandedForIndexing() = runBlocking {
        val a = song("Melodia Unu.mp3"); val b = song("Melodia Doi.mp3"); val c = song("Melodia Trei.mp3")
        val q = Queue(listOf(entry(a), entry(b), entry(c).copy(size = 999)), mapOf(a.path to 5, b.path to 4, c.path to 4))
        val indexed = mutableListOf<File>()
        val w = q.writer(ok)
        RatingWriter(w.pending, w.ratings, w.done, w.retry, w.write, index = { indexed += it })
            .flush(b.path)
        assertEquals(listOf(a), indexed)
    }

    /** Final review 2026-12-07: a rating changed during a long pass is the one written, not the one read at the start. */
    @Test
    fun eachSongGetsItsRatingAsItIsNow() = runBlocking {
        val a = song("Melodia Unu.mp3"); val b = song("Melodia Doi.mp3")
        val ratings = mutableMapOf(a.path to 5, b.path to 5)
        val q = Queue(listOf(entry(a), entry(b)), emptyMap())
        val got = mutableMapOf<String, Int?>()
        val w = q.writer { f, s -> got[f.path] = s; if (f == a) ratings[b.path] = 4; ok(f, s) }
        RatingWriter(w.pending, { ratings.toMap() }, w.done, w.retry, w.write).flush { null }
        assertEquals(4, got[b.path])
    }

    /** Final review 2026-12-07: a song that starts playing in the middle of a pass is not written under the player. */
    @Test
    fun aSongThatStartsPlayingMidPassIsSkipped() = runBlocking {
        val a = song("Melodia Unu.mp3"); val b = song("Melodia Doi.mp3")
        var loaded: String? = null
        val q = Queue(listOf(entry(a), entry(b)), mapOf(a.path to 5, b.path to 4))
        val written = mutableListOf<String>()
        val w = q.writer { f, s -> written += f.path; if (f == a) loaded = b.path; ok(f, s) }
        w.flush { loaded }
        assertEquals(listOf(a.path), written)
        assertTrue(q.q.containsKey(b.path))
    }

    /** The value written and the file's new stamp go back, so the queue can tell whether the user changed it since. */
    @Test
    fun writtenReportsValueAndNewStamp() = runBlocking {
        val a = song("Melodia Unu.mp3")
        val q = Queue(listOf(entry(a)), mapOf(a.path to 3))
        val reported = mutableListOf<Triple<String, Int?, Pair<Long, Long>?>>()
        val w = q.writer(ok)
        RatingWriter(w.pending, w.ratings, w.done, w.retry, w.write, written = { p, s, st -> reported += Triple(p, s, st) }).flush { null }
        assertEquals(listOf(Triple(a.path, 3, a.length() to a.lastModified())), reported)
    }

    /** Plan reparații B1: a file Android never lists (.nomedia, a ringtone) is asked for once, not at every scan. */
    @Test
    fun aFileAlreadyTriedIsNotAskedAgain() {
        val a = song("Melodia Unu.mp3"); val b = song("Melodia Doi.mp3")
        assertEquals(listOf(b), RatingIndex.lost(listOf(a.path, b.path), shown = emptySet(), tried = setOf(a.path)))
    }

    /** Songs with a stored rating that exist on disk but are missing from the scan go back to the index. */
    @Test
    fun lostRatedFilesAreFound() {
        val a = song("Melodia Unu.mp3"); val b = song("Melodia Doi.mp3")
        val gone = File(tmp.root, "Melodia Trei.mp3").path
        val lost = RatingIndex.lost(listOf(a.path, b.path, gone), shown = setOf(b.path))
        assertEquals(listOf(a), lost)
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
