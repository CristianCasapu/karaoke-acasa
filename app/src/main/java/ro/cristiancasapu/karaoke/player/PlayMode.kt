package ro.cristiancasapu.karaoke.player

import androidx.media3.common.Player

/** What happens when a song ends (Setări → „La finalul piesei”, owner 2026-12-06). */
enum class PlayMode {
    /** The next song of the folder starts. */
    NEXT,

    /** The same song starts again. */
    REPEAT_ONE,

    /** A random song of the folder, without end. */
    SHUFFLE,

    /** Only this song: playback stops at its end. */
    CURRENT_ONLY;

    data class Plan(val repeat: Int, val shuffle: Boolean, val onlyCurrent: Boolean)

    fun plan(): Plan = when (this) {
        NEXT -> Plan(Player.REPEAT_MODE_OFF, shuffle = false, onlyCurrent = false)
        REPEAT_ONE -> Plan(Player.REPEAT_MODE_ONE, shuffle = false, onlyCurrent = false)
        SHUFFLE -> Plan(Player.REPEAT_MODE_ALL, shuffle = true, onlyCurrent = false)
        CURRENT_ONLY -> Plan(Player.REPEAT_MODE_OFF, shuffle = false, onlyCurrent = true)
    }

    /**
     * The queue given to the player, and where it starts: the whole folder in every mode (owner, 2026-12-09: "next"
     * and "previous" stay active in "Doar asta" too; its stop at the end is [AutoPlayFollower]'s).
     */
    fun <T> queue(items: List<T>, start: Int): Pair<List<T>, Int> = items to start

    /** The player's "La finalul piesei" button: the next mode, round (owner, 2026-12-09). */
    fun following(): PlayMode = entries[(ordinal + 1) % entries.size]

    companion object {
        fun parse(s: String?): PlayMode = entries.firstOrNull { it.name == s } ?: NEXT
    }
}
