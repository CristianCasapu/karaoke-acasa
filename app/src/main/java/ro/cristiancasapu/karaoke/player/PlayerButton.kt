package ro.cristiancasapu.karaoke.player

/**
 * The player's buttons that can be hidden from Setări → Redare (owner, 2026-12-09). Play/Pause, the seek bar, back
 * and ⋮ always stay.
 */
enum class PlayerButton { PREVIOUS, RESTART, BACK10, FWD10, NEXT, AUTOPLAY, END_MODE, VOLUME, RATING;

    companion object {
        fun decode(stored: Set<String>): Set<PlayerButton> = stored.mapNotNullTo(LinkedHashSet()) { s -> entries.firstOrNull { it.name == s } }
    }
}
