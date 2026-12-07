package ro.cristiancasapu.karaoke.library

/** Stars 1–5 (spec „Favorite și stele”): „Îmi place” = 4, „O iubesc” = 5; from 4 a song is a favourite. */
object Stars {
    const val LIKE = 4
    const val LOVE = 5
    const val FAVORITE_MIN = 4
    fun valid(n: Int): Boolean = n in 1..5
}

/** Stars in the files: POPM (mp3) 1/64/128/196/255, read by ranges; the mp4 "rate" atom 20…100. */
object RatingScale {
    private val POPM = intArrayOf(1, 64, 128, 196, 255)

    fun toPopm(stars: Int): Int = POPM[stars.coerceIn(1, 5) - 1]

    fun fromPopm(v: Int): Int? = when (v) {
        in 1..31 -> 1
        in 32..95 -> 2
        in 96..159 -> 3
        in 160..223 -> 4
        in 224..255 -> 5
        else -> null
    }

    fun toMp4(stars: Int): Int = stars.coerceIn(1, 5) * 20

    fun fromMp4(v: Int): Int? = when (v) {
        in 1..29 -> 1
        in 30..49 -> 2
        in 50..69 -> 3
        in 70..89 -> 4
        in 90..100 -> 5
        else -> null
    }
}

/** Stored marks, one "path\tstars" line each (like KindMarks); bad lines are dropped. */
object RatingMarks {
    fun encode(m: Map<String, Int>): Set<String> = m.filterValues { Stars.valid(it) }.map { (p, s) -> "$p\t$s" }.toSet()

    fun decode(s: Set<String>): Map<String, Int> = s.mapNotNull { line ->
        val i = line.lastIndexOf('\t')
        if (i <= 0) return@mapNotNull null
        val stars = line.substring(i + 1).toIntOrNull()?.takeIf { Stars.valid(it) } ?: return@mapNotNull null
        line.substring(0, i) to stars
    }.toMap()

    fun remap(s: Set<String>, moves: Map<String, String>): Set<String> = encode(decode(s).mapKeys { (p, _) -> moves[p] ?: p })
}

/** „Muzică favorită”: songs with at least 4 stars, 5 stars first, then 4, each group alphabetical. */
object Favorites {
    fun of(tracks: List<Track>, ratings: Map<String, Int>): List<Track> = tracks
        .filterNot { Trash.inBin(it.file.path) }
        .mapNotNull { t -> ratings[t.file.path]?.takeIf { it >= Stars.FAVORITE_MIN }?.let { t to it } }
        .sortedWith(compareByDescending<Pair<Track, Int>> { it.second }.thenBy { it.first.label.lowercase() })
        .map { it.first }
}

/** The files whose rating still has to be written: "path\tsize\tmodified\tattempts" (the stamp taken when rated). */
object PendingWrites {
    data class Entry(val path: String, val size: Long, val modified: Long, val attempts: Int)

    fun encode(entries: Collection<Entry>): Set<String> = entries.map { "${it.path}\t${it.size}\t${it.modified}\t${it.attempts}" }.toSet()

    fun decode(s: Set<String>): List<Entry> = s.mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size < 4) return@mapNotNull null
        val n = parts.size
        val size = parts[n - 3].toLongOrNull() ?: return@mapNotNull null
        val modified = parts[n - 2].toLongOrNull() ?: return@mapNotNull null
        val attempts = parts[n - 1].toIntOrNull() ?: return@mapNotNull null
        val path = parts.subList(0, n - 3).joinToString("\t").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        Entry(path, size, modified, attempts)
    }.associateBy { it.path }.values.toList()
}
