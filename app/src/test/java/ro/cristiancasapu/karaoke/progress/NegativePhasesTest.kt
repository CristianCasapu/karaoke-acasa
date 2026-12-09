package ro.cristiancasapu.karaoke.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Emulator test of #58 (2026-12-09): the negative showed two bars, the song's to 81% and then "Scot vocea… 0%".
 * One bar for the whole negative: the song's part and the separation's, weighed by how long each usually takes.
 */
class NegativePhasesTest {
    private val phases = NegativePhases(jobSec = 30.0, separationSec = 270.0) // the song is a tenth of the work

    @Test
    fun theSongIsTheFirstPartOfTheBar() {
        val a = phases.overall(WorkKind.JOB, ServerActivity("convert", progress = 50, etaSec = 15.0))
        assertEquals("convert", a.stage)
        assertEquals(5, a.progress)
        // What is left of the song, then the whole separation.
        assertEquals(285.0, a.etaSec!!, 0.01)
    }

    @Test
    fun theSeparationIsTheRest() {
        val a = phases.overall(WorkKind.NEGATIVE, ServerActivity("separating", progress = 0, etaSec = 200.0))
        assertEquals(10, a.progress)
        assertEquals(200.0, a.etaSec!!, 0.01)
        assertEquals(100, phases.overall(WorkKind.NEGATIVE, ServerActivity("encode", progress = 100)).progress)
        assertEquals(55, phases.overall(WorkKind.NEGATIVE, ServerActivity("separating", progress = 50)).progress)
    }

    /** Without a percent or an estimate of the server's, nothing is made up. */
    @Test
    fun whatTheServerDidNotSayStaysUnsaid() {
        val a = phases.overall(WorkKind.JOB, ServerActivity("queued", queuePosition = 2))
        assertNull(a.progress)
        assertNull(a.etaSec)
        assertEquals(2, a.queuePosition)
        assertNull(phases.overall(WorkKind.NEGATIVE, ServerActivity("upload", progress = 3)).etaSec)
    }

    @Test
    fun withoutStatisticsTheSongIsASmallPart() {
        val blind = NegativePhases(null, null)
        assertEquals(15, blind.overall(WorkKind.NEGATIVE, ServerActivity("separating", progress = 0)).progress)
        assertEquals(15, NegativePhases(0.0, -1.0).overall(WorkKind.NEGATIVE, ServerActivity("separating", progress = 0)).progress)
        assertNull(blind.overall(WorkKind.JOB, ServerActivity("download", progress = 10, etaSec = 20.0)).etaSec)
    }
}
