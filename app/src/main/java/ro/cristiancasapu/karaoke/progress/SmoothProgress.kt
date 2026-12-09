package ro.cristiancasapu.karaoke.progress

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The percent on screen (#58, owner 2026-12-09): the server's, moved smoothly between two answers at the speed
 * its estimate gives. It never goes back, never runs more than [AHEAD] beyond what the server said, and is full
 * only when the work is done. Without an estimate the pace comes from how long such work usually takes
 * ([typicalSec]); without that either, it stays where the server put it.
 *
 * A pure function of the time given: [nowMs] is a monotonic clock in milliseconds.
 */
class SmoothProgress(private val startMs: Long, private val typicalSec: Double? = null) {
    private var shown = 0f
    private var at = startMs
    private var rate = typicalSec?.takeIf { it > 0 }?.let { BLIND_TOP / it }?.toFloat() ?: 0f
    private var cap = if (rate > 0f) BLIND_TOP else 0f
    private var sampled = false
    private var finished = false
    private var eta: Double? = null
    private var etaAt = startMs

    private fun now(nowMs: Long): Float = min(shown + rate * (max(nowMs - at, 0) / 1000f), max(cap, shown))

    /** One answer of the server: its percent and, when it has one, its estimate of the seconds left. */
    @Synchronized fun sample(nowMs: Long, progress: Int?, etaSec: Double?) {
        val server = progress?.coerceIn(0, 100)?.div(100f)
        shown = max(now(nowMs), server ?: 0f).coerceAtMost(TOP)
        at = nowMs
        if (server != null) cap = min(TOP, max(cap.takeIf { sampled } ?: 0f, server + AHEAD))
        // The seconds left: the server's, else what is left of the usual duration.
        val left = etaSec?.takeIf { it.isFinite() && it >= 0 }
            ?: typicalSec?.takeIf { it > 0 }?.let { max(it - (nowMs - startMs) / 1000.0, MIN_LEFT) }
        // Never faster than the whole bar in [MIN_PACE_SEC]: no estimate of the server's, however small, can break it.
        rate = if (left != null) ((1f - shown) / left.coerceAtLeast(MIN_PACE_SEC)).toFloat().takeIf { it.isFinite() } ?: 0f else 0f
        if (left != null) {
            val before = if (sampled) etaSec(nowMs) else null
            eta = if (before == null) left else (before + left) / 2
            etaAt = nowMs
        } else {
            // The server gave none this time: the old one is not counted down as if it still held.
            eta = null
        }
        sampled = true
    }

    @Synchronized fun done() { finished = true }

    /** 0..1. */
    @Synchronized fun fraction(nowMs: Long): Float = if (finished) 1f else now(nowMs)

    /** The seconds left, counted down by the clock between two answers; null when there is nothing to tell them from. */
    @Synchronized fun etaSec(nowMs: Long): Double? {
        if (finished) return 0.0
        if (!sampled) return typicalSec?.takeIf { it > 0 }?.let { it - (nowMs - startMs) / 1000.0 }?.takeIf { it > 0 }
        return eta?.let { max(it - max(nowMs - etaAt, 0) / 1000.0, 0.0) }
    }

    companion object {
        const val AHEAD = 0.10f
        const val TOP = 0.99f
        const val BLIND_TOP = 0.90f
        const val MIN_LEFT = 5.0
        const val MIN_PACE_SEC = 0.5
    }
}

/** The time left, the way a person would say it. */
sealed interface Eta {
    data object Soon : Eta
    data class Seconds(val n: Int) : Eta
    data class Minutes(val n: Int) : Eta

    companion object {
        fun of(sec: Double?): Eta? = when {
            sec == null || !sec.isFinite() -> null
            sec < 8 -> Soon
            sec < 50 -> Seconds(max(10, (sec / 5).roundToInt() * 5))
            else -> Minutes(max(1, (sec / 60).roundToInt()))
        }
    }
}
