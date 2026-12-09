package ro.cristiancasapu.karaoke.player

/**
 * The player's own buttons (owner, 2026-12-09): "De la început", "Piesa anterioară", "Piesa următoare". Always
 * active: at the ends of the folder they go round to the other end. After each, the song plays with
 * "Redare automată" on, or waits for Play with it off ([autoPlay]).
 */
class Transport(private val autoPlay: () -> Boolean) {
    /** What the rule needs from the player; small, so it is tested without one. */
    interface Queue {
        val count: Int
        /** The player's next song (in the shuffled order when shuffling), null at the end of the folder. */
        val nextIndex: Int?
        val previousIndex: Int?
        fun goTo(index: Int)
        fun toStart()
        fun play()
        fun pause()
    }

    fun next(q: Queue) {
        if (q.count <= 0) return
        q.goTo(q.nextIndex ?: 0)
        start(q)
    }

    fun previous(q: Queue) {
        if (q.count <= 0) return
        q.goTo(q.previousIndex ?: (q.count - 1))
        start(q)
    }

    fun restart(q: Queue) {
        if (q.count <= 0) return
        q.toStart()
        start(q)
    }

    private fun start(q: Queue) = if (autoPlay()) q.play() else q.pause()
}
