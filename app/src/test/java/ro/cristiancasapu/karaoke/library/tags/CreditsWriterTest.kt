package ro.cristiancasapu.karaoke.library.tags

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ro.cristiancasapu.karaoke.library.PendingWrites
import java.io.File

/** #54, D-0008: the credits reach the file like the stars do: later, safely, and only where the file says nothing. */
class CreditsWriterTest {
    @get:Rule val tmp = TemporaryFolder()

    private val empty = Tags(null, null, null, null, null)
    private val wanted = Tags(null, null, "Albumul verii", 1998, null, lyricist = "Ion Pădureanu", composer = "Dan Munte")

    private val q = LinkedHashMap<String, PendingWrites.Entry>()
    private val writes = mutableListOf<Triple<String, Tags, Set<Field>>>()
    private val indexed = mutableListOf<String>()
    private val written = mutableListOf<String>()

    private fun writer(
        credits: (String) -> Tags? = { wanted },
        inFile: (File) -> Tags? = { empty },
        result: WriteResult = WriteResult.Ok(empty),
        allowed: (String) -> Boolean = { true },
    ) = CreditsWriter(
        pending = { q.values.toList() },
        credits = { credits(it) },
        done = { q.remove(it) },
        retry = { p, stamp -> q[p] = q.getValue(p).let { e -> if (stamp == null) e.copy(attempts = e.attempts + 1) else e.copy(size = stamp.first, modified = stamp.second) } },
        read = inFile,
        write = { f, t, o -> writes += Triple(f.path, t, o); result },
        index = { files -> indexed += files.map { it.path } },
        allowed = { allowed(it) },
        written = { written += it },
    )

    private fun song(name: String) = tmp.newFile(name).apply { writeBytes(ByteArray(10)) }
    private fun queue(f: File, attempts: Int = 0) { q[f.path] = PendingWrites.Entry(f.path, f.length(), f.lastModified(), attempts) }

    @Test
    fun sureCreditsFillTheEmptyFields() = runBlocking {
        val f = song("Melodia Unu.mp3").also { queue(it) }
        val r = writer().flush { null }
        assertEquals(FlushResult(1, 0, 0), r)
        val (path, tags, overwrite) = writes.single()
        assertEquals(f.path, path)
        assertEquals(listOf("Ion Pădureanu", "Dan Munte", "Albumul verii", 1998), listOf(tags.lyricist, tags.composer, tags.album, tags.year))
        assertEquals("nimic nu se suprascrie", emptySet<Field>(), overwrite)
        assertEquals(listOf(f.path), indexed)
        assertEquals(listOf(f.path), written)
        assertTrue(q.isEmpty())
    }

    @Test
    fun nothingToWriteMeansNoCopy() = runBlocking {
        val a = song("Melodia Unu.mp3").also { queue(it) }
        val b = song("Melodia Doi.mp3").also { queue(it) }
        // a: nothing sure to write; b: the file already says everything, in its own words.
        val w = writer(
            credits = { if (it == a.path) null else wanted },
            inFile = { Tags(null, null, "Albumul meu", 1990, null, lyricist = "Scris de mine", composer = "Altul") },
        )
        assertEquals(FlushResult(0, 0, 0), w.flush { null })
        assertTrue(writes.isEmpty())
        assertTrue(indexed.isEmpty())
        assertTrue(q.isEmpty())
    }

    @Test
    fun oneEmptyFieldIsEnoughToWrite() = runBlocking {
        song("Melodia Unu.mp3").also { queue(it) }
        writer(inFile = { Tags(null, null, "Albumul meu", 1990, null, lyricist = "Scris de mine") }).flush { null }
        assertEquals(1, writes.size)
    }

    @Test
    fun aChangedFileIsNotWritten() = runBlocking {
        val f = song("Melodia Unu.mp3")
        q[f.path] = PendingWrites.Entry(f.path, 999, 1, 0)
        assertEquals(FlushResult(0, 0, 1), writer().flush { null })
        assertTrue(writes.isEmpty())
        assertEquals(PendingWrites.Entry(f.path, f.length(), f.lastModified(), 0), q.values.single())
    }

    @Test
    fun theLoadedSongWaits() = runBlocking {
        val a = song("Melodia Unu.mp3").also { queue(it) }
        val b = song("Melodia Doi.mp3").also { queue(it) }
        writer().flush { a.path }
        assertEquals(listOf(b.path), writes.map { it.first })
        assertEquals(setOf(a.path), q.keys)
    }

    @Test
    fun aSongOutsideTheFoldersLeavesTheQueue() = runBlocking {
        song("Melodia Unu.mp3").also { queue(it) }
        assertEquals(FlushResult(0, 1, 0), writer(allowed = { false }).flush { null })
        assertTrue(writes.isEmpty())
        assertTrue(q.isEmpty())
    }

    /** Like the stars: a file missing for a moment (a rename) waits; one that stays missing leaves the queue. */
    @Test
    fun aMissingFileWaitsThenLeavesTheQueue() = runBlocking {
        val gone = File(tmp.root, "dispărut.mp3")
        q[gone.path] = PendingWrites.Entry(gone.path, 1, 1, 0)
        val w = writer()
        assertEquals(FlushResult(0, 0, 1), w.flush { null })
        assertEquals(FlushResult(0, 0, 1), w.flush { null })
        assertEquals(FlushResult(0, 1, 0), w.flush { null })
        assertTrue(q.isEmpty())
        assertTrue(writes.isEmpty())
    }

    @Test
    fun aSongOnACardThatIsOutWaitsWithoutSpendingAttempts() = runBlocking {
        val away = File(File(tmp.root, "card-scos"), "Melodia.mp3")
        q[away.path] = PendingWrites.Entry(away.path, 1, 1, 0)
        repeat(5) { assertEquals(FlushResult(0, 0, 1), writer().flush { null }) }
        assertEquals(0, q.values.single().attempts)
    }

    @Test
    fun anUnreadableFileLeavesTheQueue() = runBlocking {
        song("Melodia Unu.mp3").also { queue(it) }
        assertEquals(FlushResult(0, 1, 0), writer(inFile = { null }).flush { null })
        assertTrue(writes.isEmpty())
        assertTrue(q.isEmpty())
    }

    @Test
    fun givenUpAfterThreeFailures() = runBlocking {
        val f = song("Melodia Unu.mp3").also { queue(it) }
        val w = writer(result = WriteResult.Failed("frames"))
        assertEquals(FlushResult(0, 0, 1), w.flush { null })
        assertEquals(1, q.getValue(f.path).attempts)
        assertEquals(FlushResult(0, 0, 1), w.flush { null })
        assertEquals(FlushResult(0, 1, 0), w.flush { null })
        assertTrue(q.isEmpty())
        assertEquals(3, writes.size)
        assertTrue(indexed.isEmpty())
    }

    /**
     * Review finding 2: the queue is asked before the app has the song's information at hand (the app just started,
     * or a cleanup moved the file a moment ago). The entry waits; it is not thrown away unwritten.
     */
    @Test
    fun aSongNotKnownYetWaitsInsteadOfLeavingTheQueue() = runBlocking {
        val f = song("Melodia Unu.mp3").also { queue(it) }
        var known = false
        val w = CreditsWriter(
            pending = { q.values.toList() }, credits = { wanted }, known = { known },
            done = { q.remove(it) },
            retry = { p, stamp -> q[p] = q.getValue(p).let { e -> if (stamp == null) e.copy(attempts = e.attempts + 1) else e.copy(size = stamp.first, modified = stamp.second) } },
            read = { empty }, write = { file, t, o -> writes += Triple(file.path, t, o); WriteResult.Ok(empty) },
        )
        assertEquals(FlushResult(0, 0, 1), w.flush { null })
        assertTrue(writes.isEmpty())
        assertEquals(1, q.getValue(f.path).attempts)
        known = true
        assertEquals(FlushResult(1, 0, 0), w.flush { null })
        assertEquals(1, writes.size)
    }

    @Test
    fun aSongNeverKnownLeavesAfterThreePasses() = runBlocking {
        song("Melodia Unu.mp3").also { queue(it) }
        val w = CreditsWriter(
            pending = { q.values.toList() }, credits = { null }, known = { false }, done = { q.remove(it) },
            retry = { p, _ -> q[p] = q.getValue(p).let { e -> e.copy(attempts = e.attempts + 1) } },
            read = { empty }, write = { _, _, _ -> WriteResult.Ok(empty) },
        )
        assertEquals(FlushResult(0, 0, 1), w.flush { null })
        assertEquals(FlushResult(0, 0, 1), w.flush { null })
        assertEquals(FlushResult(0, 1, 0), w.flush { null })
        assertTrue(q.isEmpty())
    }
}
