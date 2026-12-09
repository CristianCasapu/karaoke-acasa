package ro.cristiancasapu.karaoke.progress

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Whose steps the server's codes are: each kind has its own texts. */
enum class WorkKind(val stat: String) { LYRICS("lyrics"), JOB("job"), NEGATIVE("negative") }

/**
 * One piece of work as the screen follows it (#58): the last thing the server said, the smooth percent and the
 * time left. [clock] is monotonic, in milliseconds.
 */
class LiveWork(
    val kind: WorkKind,
    typicalSec: Double?,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
) {
    private val startMs = clock()
    private val smooth = SmoothProgress(startMs, typicalSec)
    private val _activity = MutableStateFlow<ServerActivity?>(null)
    val activity: StateFlow<ServerActivity?> = _activity

    /** True once there is something to count from: a percent of the server's, or the usual duration. */
    @Volatile var measured: Boolean = typicalSec != null && typicalSec > 0
        private set

    fun now(): Long = clock()

    fun sample(a: ServerActivity) {
        if (a.progress != null) measured = true
        smooth.sample(clock(), a.progress, a.etaSec)
        _activity.value = a
    }

    fun done() = smooth.done()
    fun fraction(nowMs: Long = clock()): Float = smooth.fraction(nowMs)
    fun eta(nowMs: Long = clock()): Eta? = Eta.of(smooth.etaSec(nowMs))
    fun elapsedSec(): Double = (clock() - startMs) / 1000.0
}
