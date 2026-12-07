package ro.cristiancasapu.karaoke.library.cleanup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ListenableWorker
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.cristiancasapu.karaoke.library.Identity
import ro.cristiancasapu.karaoke.library.Kind
import ro.cristiancasapu.karaoke.library.Source
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.lyrics.BatchResult
import ro.cristiancasapu.karaoke.meta.ApiMeta
import ro.cristiancasapu.karaoke.meta.MetaResult
import ro.cristiancasapu.karaoke.meta.MetaStore
import java.io.File

@RunWith(RobolectricTestRunner::class)
class CleanupWorkerTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val music by lazy { File(ctx.cacheDir, "music").apply { deleteRecursively(); mkdirs() } }
    private val dir = File(ctx.filesDir, "cleanup").apply { deleteRecursively() }
    private val store by lazy { MetaStore(File(ctx.filesDir, "meta-test.json").apply { delete() }) }

    private fun song(name: String): File {
        val f = File(music, name)
        javaClass.getResourceAsStream("/tags/sine.mp3")!!.use { i -> f.outputStream().use { i.copyTo(it) } }
        return f
    }

    private fun deps(): CleanupDeps {
        val journal = CleanupJournal(dir)
        val planner = CleanupPlanner(
            { a, t, _ -> if (a == "Holograf" && t == "Ochii tai") MetaResult.Found(ApiMeta("Ochii tăi", "Holograf", "Album", 1996, null, "itunes")) else MetaResult.NotFound },
            { names -> BatchResult.Unavailable },
            { null },
        )
        return CleanupDeps(planner, CleanupRunner(journal, store, { _, _ -> false }, {}), journal, dir, { emptyMap() }, { emptyMap() })
    }

    @Before fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        Cleanup.deps = { deps() }
    }

    @After fun tearDown() {
        Cleanup.deps = Cleanup.defaultDeps
        Cleanup.constraints = Constraints.NONE
    }

    /** Deferred minor #7: a batch queued by the old, unscoped code resumes only with the files in the chosen folders. */
    @Test
    fun resumeKeepsOnlyFilesInsideTheChosenFolders() {
        Cleanup.constraints = Constraints.Builder().setRequiresCharging(true).build()
        val inside = File(music, "Artistul unu - Melodia unu.mp3")
        val outside = File("/s/Alt dosar/Artistul doi - Melodia doi.mp3")
        val id = Cleanup.queue(ctx, manual = true, listOf(Track(inside, "", null, 1000, 0), Track(outside, "", null, 1000, 0)))
        CleanupJournal(dir).begin(id, true)
        Cleanup.resume(ctx, listOf(music))
        assertEquals(listOf(inside.path), Cleanup.readQueue(ctx, id)!!.map { it.file.path })
    }

    @Test
    fun resumeClosesABatchWithNothingInsideTheChosenFolders() {
        val outside = File("/s/Alt dosar/Artistul doi - Melodia doi.mp3")
        val id = Cleanup.queue(ctx, manual = true, listOf(Track(outside, "", null, 1000, 0)))
        CleanupJournal(dir).begin(id, true)
        Cleanup.resume(ctx, listOf(music))
        assertEquals(null, CleanupJournal(dir).pending())
        assertFalse(Cleanup.queueFile(ctx, id).exists())
    }

    /** Deferred minor #8: files outside the chosen folders are not marked seen, so adding their folder later organizes them. */
    @Test
    fun autoNewIgnoresFilesOutsideTheChosenFoldersUntilTheirFolderIsAdded() {
        val other = File(ctx.cacheDir, "alt").apply { mkdirs() }
        val a = Track(File(music, "Artistul unu - Melodia unu.mp3"), "", null, 1000, 0)
        val b = Track(File(other, "Artistul doi - Melodia doi.mp3"), "", null, 1000, 0)
        // The first scan only records what is there; files that appear after it are new.
        assertEquals(emptyList<Track>(), Cleanup.autoNew(ctx, listOf(music), emptyList(), enabled = true, firstDone = true))
        assertEquals(listOf(a), Cleanup.autoNew(ctx, listOf(music), listOf(a, b), enabled = true, firstDone = true))
        assertEquals(listOf(b), Cleanup.autoNew(ctx, listOf(music, other), listOf(a, b), enabled = true, firstDone = true))
    }

    @Test
    fun workerRunsPlannerThenRunner() = runTest {
        val f = song("Holograf - Ochii tai.mp3")
        val id = Cleanup.queue(ctx, manual = true, listOf(Track(f, "Ochii tai", null, 200_000, 0)))
        val worker = TestListenableWorkerBuilder<CleanupWorker>(ctx).setInputData(Cleanup.input(id, manual = true)).build()
        val result = worker.doWork()
        assertTrue(result is ListenableWorker.Result.Success)
        assertTrue(File(music, "Holograf - Ochii tăi - melodie.mp3").isFile)
        assertEquals(1, result.outputData.getInt("renamed", -1))
        assertEquals(1, Cleanup.report(ctx, id)!!.renamed)
        assertFalse(Cleanup.queueFile(ctx, id).exists())
        assertTrue(Cleanup.firstDone(ctx))
    }

    @Test
    fun secondStartWhileRunningIsIgnored() {
        Cleanup.constraints = Constraints.Builder().setRequiresCharging(true).build() // stays enqueued
        val t = Track(song("a.mp3"), "a", null, 1, 0)
        assertTrue(Cleanup.start(ctx, manual = true, listOf(t)))
        assertFalse(Cleanup.start(ctx, manual = true, listOf(t)))
        assertEquals(1, dir.listFiles()!!.count { it.name.startsWith("queue-") })
    }

    @Test
    fun cancelStopsBetweenItemsAndJournalStaysConsistent() = runTest {
        val d = deps()
        val files = (1..5).map { song("s$it.mp3") }
        val items = files.mapIndexed { n, f -> PlanItem(f, Identity("Artist", "Titlu $n", Source.AI), Kind.SONG, true, null, null) }
        val job = async {
            d.runner.run("c1", items, manual = true) { done, _, _ -> if (done == 2) this.cancel() }
        }
        try { job.await() } catch (_: CancellationException) { }
        assertEquals("c1", d.journal.pending())
        assertEquals(2, d.journal.steps("c1").count { it.state == JournalStep.DONE })
        assertTrue(files.drop(2).all { it.exists() })
        val r = d.runner.run("c1", items, manual = true) { _, _, _ -> }
        assertEquals(5, r.renamed) // the files done before the stop count too
        assertEquals(null, d.journal.pending())
    }

    @Test
    fun newFilesStartAutomaticBatchOnlyWhenEnabled() {
        val seen = CleanupSeen(File(dir, "seen.txt"))
        assertEquals(emptyList<String>(), seen.update(listOf("/m/a.mp3", "/m/b.mp3"))) // first scan: nothing is "new"
        assertEquals(listOf("/m/c.mp3"), seen.update(listOf("/m/a.mp3", "/m/b.mp3", "/m/c.mp3")))
        assertEquals(emptyList<String>(), seen.update(listOf("/m/a.mp3", "/m/b.mp3", "/m/c.mp3")))
        assertTrue(Cleanup.autoBatch(listOf("/m/c.mp3"), enabled = true, firstDone = true))
        assertFalse(Cleanup.autoBatch(listOf("/m/c.mp3"), enabled = false, firstDone = true))
        assertFalse(Cleanup.autoBatch(listOf("/m/c.mp3"), enabled = true, firstDone = false))
        assertFalse(Cleanup.autoBatch(emptyList(), enabled = true, firstDone = true))
    }

    @Test
    fun stoppedBatchIsClosedNotResumed() = runTest {
        val d = deps()
        val files = (1..4).map { song("s$it.mp3") }
        val id = Cleanup.queue(ctx, manual = true, files.map { Track(it, null, null, 1, 0) })
        val items = files.mapIndexed { n, f -> PlanItem(f, Identity("Artist", "Titlu $n", Source.AI), Kind.SONG, false, null, null) }
        val job = async { d.runner.run(id, items, manual = true) { done, _, _ -> if (done == 2) this.cancel() } }
        try { job.await() } catch (_: CancellationException) { }
        assertTrue(!Cleanup.stopRequested(ctx))
        Cleanup.cancel(ctx)
        assertTrue(Cleanup.stopRequested(ctx))
        Cleanup.closeStopped(ctx, id, d.runner.partial)
        assertFalse(Cleanup.stopRequested(ctx))
        assertEquals(null, d.journal.pending()) // "Oprește" means stop: nothing restarts at the next start
        assertFalse(Cleanup.queueFile(ctx, id).exists())
        assertEquals(2, Cleanup.report(ctx, id)!!.renamed)
        assertTrue(d.journal.list().single { it.id == id }.finished) // and it can be undone from Settings
    }

    @Test
    fun workerWritesTheAppLogWithoutTheScreen() = runTest {
        ro.cristiancasapu.karaoke.log.AppLog.reset()
        File(ctx.filesDir, "log/events.jsonl").delete()
        val f = song("Holograf - Ochii tai.mp3")
        val id = Cleanup.queue(ctx, manual = true, listOf(Track(f, "Ochii tai", null, 200_000, 0)))
        TestListenableWorkerBuilder<CleanupWorker>(ctx).setInputData(Cleanup.input(id, manual = true)).build().doWork()
        val log = File(ctx.filesDir, "log/events.jsonl")
        assertTrue(log.isFile && log.readText().contains("\"cat\":\"cleanup\""))
    }
}
