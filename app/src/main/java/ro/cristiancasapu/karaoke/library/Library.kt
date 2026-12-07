package ro.cristiancasapu.karaoke.library

import java.io.File
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/**
 * [tagged]: the file has its own artist tag. Order of sources (owner, 2026-12-06): the app's trusted metadata
 * (owner or provider, see SongInfo.trusted), then the tags, then the file name, then the rules, then the AI.
 */
data class Track(
    val file: File,
    val title: String?,
    val artist: String?,
    val durationMs: Long,
    val dateAddedSec: Long,
    val tagged: Boolean = false,
) {
    val label: String get() = title?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension

    /**
     * The same song under a new file name, as the next scan will show it (plan reparații D1): a title from the tags
     * stays; a title that was only the file name follows the new name.
     */
    fun renamed(to: File): Track = copy(file = to, title = title?.takeIf { it != file.nameWithoutExtension })
}

enum class Sort { AZ, ZA, NEWEST, OLDEST }

sealed interface Entry {
    val label: String

    data class Folder(val dir: File, val trackCount: Int, val newest: Long, val oldest: Long) : Entry {
        override val label: String get() = dir.name
    }

    data class Song(val track: Track) : Entry {
        override val label: String get() = track.label
    }
}

/** Lowercase, without diacritics: "Ștefan" -> "stefan". */
fun fold(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)

object MusicRoot {
    private const val SHARE = 0.8

    /** The deepest folder holding at least 80% of the music; if music is spread out, the biggest top folder. */
    fun guess(tracks: List<Track>, volumeRoots: Set<File>): File? {
        if (tracks.isEmpty()) return null
        val counts = HashMap<File, Int>()
        for (t in tracks) {
            var d = t.file.parentFile
            while (d != null && d !in volumeRoots) {
                counts[d] = (counts[d] ?: 0) + 1
                d = d.parentFile
            }
        }
        val need = tracks.size * SHARE
        counts.filter { it.value >= need }.keys.maxByOrNull { it.path.count { c -> c == '/' } }?.let { return it }
        return counts.filterKeys { it.parentFile in volumeRoots }.maxByOrNull { it.value }?.key
    }
}

class FolderTree(private val tracks: List<Track>) {
    private val collator = Collator.getInstance(Locale.forLanguageTag("ro")).apply { strength = Collator.SECONDARY }

    fun list(dir: File, sort: Sort, query: String = ""): List<Entry> {
        val below = tracks.filter { it.file.path.startsWith(dir.path + "/") }
        if (query.isNotBlank()) {
            val q = fold(query.trim())
            val hits = below.filter { t -> listOfNotNull(t.title, t.artist, t.file.name).any { fold(it).contains(q) } }
            return sortSongs(hits.map { Entry.Song(it) }, sort)
        }
        val folders = below.filter { it.file.parentFile != dir }
            .groupBy { childOf(dir, it.file) }
            .map { (d, ts) -> Entry.Folder(d, ts.size, ts.maxOf { it.dateAddedSec }, ts.minOf { it.dateAddedSec }) }
        val songs = below.filter { it.file.parentFile == dir }.map { Entry.Song(it) }
        val sortedFolders = when (sort) {
            Sort.AZ -> folders.sortedWith(compareBy(collator) { it.label })
            Sort.ZA -> folders.sortedWith(compareBy(collator) { it.label }).reversed()
            Sort.NEWEST -> folders.sortedByDescending { it.newest }
            Sort.OLDEST -> folders.sortedBy { it.oldest }
        }
        return sortedFolders + sortSongs(songs, sort)
    }

    private fun sortSongs(songs: List<Entry.Song>, sort: Sort): List<Entry.Song> = when (sort) {
        Sort.AZ -> songs.sortedWith(compareBy(collator) { it.label })
        Sort.ZA -> songs.sortedWith(compareBy(collator) { it.label }).reversed()
        Sort.NEWEST -> songs.sortedByDescending { it.track.dateAddedSec }
        Sort.OLDEST -> songs.sortedBy { it.track.dateAddedSec }
    }

    private fun childOf(dir: File, file: File): File {
        var d = file.parentFile!!
        while (d.parentFile != dir) d = d.parentFile!!
        return d
    }
}
