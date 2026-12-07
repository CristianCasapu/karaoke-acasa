package ro.cristiancasapu.karaoke.library

/** Each song is a negativ (instrumental, sung over) or a melodie (the original, with voice) (owner, 2026-12-06). */
enum class Kind { SONG, NEGATIVE }

object Kinds {
    // The owner's negatives (2026-12-06, 400 samples): 393 carry "(Backing Track)", "(Acompaniament)" or the name
    // of the vocal-removal model ("MDX v2 Voc FT", "Mel-RoFormer by ...").
    private val WORDS = Regex(
        """\b(negativ|negative|instrumental|instrumentala|karaoke|minus|playback|backing track|acompaniament|mdx|roformer)\b""",
    )

    /** From the name, the tags or a folder named "Negative" (where the app saves the negatives it makes). */
    fun guess(t: Track): Kind {
        // The cleanup's own name says it: "Artist - Titlu - melodie" is a song even inside "Negative".
        if (fold(t.file.nameWithoutExtension).trimEnd().endsWith(" - melodie")) return Kind.SONG
        val text = fold(listOfNotNull(t.file.nameWithoutExtension, t.title).joinToString(" ")).replace('_', ' ')
        if (WORDS.containsMatchIn(text)) return Kind.NEGATIVE
        val inNegative = generateSequence(t.file.parentFile) { it.parentFile }.any { it.name.equals("Negative", ignoreCase = true) }
        return if (inNegative) Kind.NEGATIVE else Kind.SONG
    }

    /** The owner's own choice, when there is one, wins over the guess. */
    fun of(t: Track, marks: Map<String, Kind>): Kind = marks[t.file.path] ?: guess(t)
}

enum class KindFilter {
    ALL, SONGS, NEGATIVES;

    fun apply(tracks: List<Track>, marks: Map<String, Kind>): List<Track> = when (this) {
        ALL -> tracks
        SONGS -> tracks.filter { Kinds.of(it, marks) == Kind.SONG }
        NEGATIVES -> tracks.filter { Kinds.of(it, marks) == Kind.NEGATIVE }
    }
}

/** The owner's choices, stored as "path<TAB>KIND" lines; they follow a song when it is moved or renamed. */
object KindMarks {
    fun encode(marks: Map<String, Kind>): Set<String> = marks.map { (p, k) -> "$p\t${k.name}" }.toSet()

    fun decode(stored: Set<String>): Map<String, Kind> = stored.mapNotNull { line ->
        val i = line.lastIndexOf('\t')
        if (i <= 0) return@mapNotNull null
        val kind = runCatching { Kind.valueOf(line.substring(i + 1)) }.getOrNull() ?: return@mapNotNull null
        line.substring(0, i) to kind
    }.toMap()

    fun remap(stored: Set<String>, moves: Map<String, String>): Set<String> =
        encode(decode(stored).mapKeys { (p, _) -> moves[p] ?: p })
}
