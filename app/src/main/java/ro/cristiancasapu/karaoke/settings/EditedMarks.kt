package ro.cristiancasapu.karaoke.settings

/** "Edited .txt" marks are kept by path; when a song moves or is renamed, its mark follows it. */
object EditedMarks {
    fun remap(marks: Set<String>, moves: Map<String, String>): Set<String> =
        marks.map { moves[it] ?: it }.toSet()
}
