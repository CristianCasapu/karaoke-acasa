package ro.cristiancasapu.karaoke.progress

import kotlin.math.roundToInt

/**
 * One bar for the whole negative (emulator test of #58, 2026-12-09: two bars one after the other read as a percent
 * going back, 81% and then 0%). The server tells the song's job and the separation apart; here the song is the first
 * part of the bar and the separation the rest, each as long as it usually takes ([jobSec], [separationSec]: the
 * server's statistics, else the device's).
 */
class NegativePhases(jobSec: Double?, separationSec: Double?) {
    private val job = jobSec?.takeIf { it.isFinite() && it > 0 }
    private val separation = separationSec?.takeIf { it.isFinite() && it > 0 }

    /** How much of the bar the song's part takes. */
    val jobShare: Double = if (job != null && separation != null) job / (job + separation) else DEFAULT_JOB_SHARE

    /** The server's [a] for one part, as the whole negative: its percent placed in that part, its estimate added to what follows. */
    fun overall(kind: WorkKind, a: ServerActivity): ServerActivity {
        val (from, width) = if (kind == WorkKind.JOB) 0.0 to jobShare else jobShare to 1.0 - jobShare
        val progress = a.progress?.let { (from * 100 + it * width).roundToInt().coerceIn(0, 100) }
        val eta = if (kind == WorkKind.JOB) a.etaSec?.let { e -> separation?.let { e + it } } else a.etaSec
        return a.copy(progress = progress, etaSec = eta)
    }

    companion object {
        /** Before any statistics: the song takes about half a minute, the separation a few minutes. */
        const val DEFAULT_JOB_SHARE = 0.15
    }
}
