package ro.cristiancasapu.karaoke.settings

/**
 * The songs whose lyrics wait for the owner's choice (#54, D-0009): several versions were found with nobody there to
 * choose. Kept by path, like the "edited" marks; the mark follows the song and goes when it gets lyrics.
 */
object ChooseMarks {
    fun set(marks: Set<String>, path: String, on: Boolean): Set<String> = if (on) marks + path else marks - path
    fun remap(marks: Set<String>, moves: Map<String, String>): Set<String> = marks.map { moves[it] ?: it }.toSet()
    fun without(marks: Set<String>, paths: Collection<String>): Set<String> = marks - paths.toSet()
}
