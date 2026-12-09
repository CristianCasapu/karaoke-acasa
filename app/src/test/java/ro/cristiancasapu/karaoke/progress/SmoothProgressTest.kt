package ro.cristiancasapu.karaoke.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** #58 (owner, 2026-12-09): the percent is the server's, shown smoothly; it never goes back and never lies at the end. */
class SmoothProgressTest {
    private fun s(n: Int) = n * 1000L

    @Test
    fun betweenTwoAnswersItMovesAtTheSpeedTheEstimateGives() {
        val p = SmoothProgress(startMs = 0)
        p.sample(0, progress = 20, etaSec = 40.0)
        assertEquals(0.20f, p.fraction(0), 0.001f)
        // 80 points left in 40 s: two points a second.
        assertEquals(0.24f, p.fraction(s(2)), 0.001f)
        assertEquals(0.28f, p.fraction(s(4)), 0.001f)
    }

    /** Without a new answer the bar does not run ahead of the server by more than ten points. */
    @Test
    fun itDoesNotRunFarAheadOfTheServer() {
        val p = SmoothProgress(startMs = 0)
        p.sample(0, 20, 40.0)
        assertEquals(0.30f, p.fraction(s(30)), 0.001f)
        assertEquals(0.30f, p.fraction(s(300)), 0.001f)
    }

    @Test
    fun itNeverGoesBack() {
        val p = SmoothProgress(startMs = 0)
        p.sample(0, 20, 40.0)
        val before = p.fraction(s(4)) // 0.28
        p.sample(s(4), 22, 60.0) // the server is behind what is shown, and now slower
        assertEquals(before, p.fraction(s(4)), 0.001f)
        assertTrue(p.fraction(s(6)) >= before)
        var last = 0f
        for (t in 0..120) { val f = p.fraction(s(4) + t * 500L); assertTrue(f >= last); last = f }
    }

    @Test
    fun aJumpOfTheServerIsFollowed() {
        val p = SmoothProgress(startMs = 0)
        p.sample(0, 20, 40.0)
        p.sample(s(1), 70, 10.0)
        assertEquals(0.70f, p.fraction(s(1)), 0.001f)
    }

    @Test
    fun fullOnlyWhenDone() {
        val p = SmoothProgress(startMs = 0)
        p.sample(0, 95, 1.0)
        assertEquals(0.99f, p.fraction(s(60)), 0.001f)
        p.sample(s(61), 100, 0.0)
        assertEquals(0.99f, p.fraction(s(62)), 0.001f)
        p.done()
        assertEquals(1f, p.fraction(s(62)), 0f)
    }

    /** An older server gives a percent and no estimate: the speed comes from how long such work usually takes. */
    @Test
    fun withoutAnEstimateTheTypicalDurationSetsThePace() {
        val p = SmoothProgress(startMs = 0, typicalSec = 60.0)
        p.sample(s(10), 20, null)
        // 80 points left in the 50 s the work usually still takes: 1.6 points a second.
        assertEquals(0.232f, p.fraction(s(12)), 0.001f)
        assertEquals(50.0, p.etaSec(s(10))!!, 0.01)
        val blind = SmoothProgress(startMs = 0)
        blind.sample(s(10), 20, null)
        assertEquals(0.20f, blind.fraction(s(30)), 0.001f)
        assertNull(blind.etaSec(s(30)))
    }

    /** Before the first answer (a search on the old route never gives one) the bar still moves, and stops short. */
    @Test
    fun beforeAnyAnswerItFollowsTheTypicalDuration() {
        val p = SmoothProgress(startMs = 0, typicalSec = 20.0)
        assertEquals(0f, p.fraction(0), 0.001f)
        assertEquals(0.45f, p.fraction(s(10)), 0.001f)
        assertEquals(0.90f, p.fraction(s(20)), 0.001f)
        assertEquals(0.90f, p.fraction(s(200)), 0.001f)
        assertEquals(10.0, p.etaSec(s(10))!!, 0.01)
        // Longer than usual: no number is better than a wrong one.
        assertNull(p.etaSec(s(25)))
        assertEquals(0f, SmoothProgress(startMs = 0).fraction(s(10)), 0f)
    }

    /** The estimate counts down with the clock and is pulled halfway to each new answer, so it does not jump about. */
    @Test
    fun theEstimateIsSmoothed() {
        val p = SmoothProgress(startMs = 0)
        assertNull(p.etaSec(0))
        p.sample(0, 10, 40.0)
        assertEquals(40.0, p.etaSec(0)!!, 0.01)
        assertEquals(30.0, p.etaSec(s(10))!!, 0.01)
        p.sample(s(10), 30, 50.0) // shown 30, server says 50: 40
        assertEquals(40.0, p.etaSec(s(10))!!, 0.01)
        assertEquals(0.0, p.etaSec(s(500))!!, 0.01)
    }

    @Test
    fun roundedTheWayAPersonWouldSayIt() {
        assertEquals(Eta.Soon, Eta.of(0.0))
        assertEquals(Eta.Soon, Eta.of(7.0))
        assertEquals(Eta.Seconds(10), Eta.of(8.0))
        assertEquals(Eta.Seconds(20), Eta.of(21.0))
        assertEquals(Eta.Seconds(45), Eta.of(44.0))
        assertEquals(Eta.Minutes(1), Eta.of(52.0))
        assertEquals(Eta.Minutes(1), Eta.of(80.0))
        assertEquals(Eta.Minutes(2), Eta.of(95.0))
        assertEquals(Eta.Minutes(12), Eta.of(700.0))
        assertNull(Eta.of(null))
    }

    /** Review of #58: no number of the server's can break the bar. */
    @Test
    fun oddEstimatesNeverBreakTheBar() {
        for (eta in listOf(0.0, 1e-320, Double.MIN_VALUE, Double.NaN, Double.POSITIVE_INFINITY, -5.0, 1e300)) {
            val p = SmoothProgress(startMs = 0)
            p.sample(0, 50, eta)
            for (t in listOf(0L, 1L, 1000L, 1_000_000L)) {
                val f = p.fraction(t)
                assertTrue("$eta $t $f", f.isFinite() && f >= 0.5f && f <= 0.99f)
            }
        }
    }

    /** When the server stops giving an estimate, the old one is not counted down as if it still held. */
    @Test
    fun anEstimateTheServerDroppedIsNotKept() {
        val p = SmoothProgress(startMs = 0)
        p.sample(0, 10, 40.0)
        p.sample(s(5), 12, null)
        assertNull(p.etaSec(s(6)))
    }
}
