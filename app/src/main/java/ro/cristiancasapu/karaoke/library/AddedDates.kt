package ro.cristiancasapu.karaoke.library

import java.io.File

/**
 * The "date added" of songs the app rewrote (a rating renames a checked copy over the song, and Android then gives it
 * a new date): the first date is kept, so an old song does not jump to the top of "Cele mai noi" (final review
 * 2026-12-07). One "path<TAB>seconds" line per song.
 */
class AddedDates(private val file: File) {
    @Synchronized private fun read(): MutableMap<String, Long> =
        if (!file.exists()) HashMap() else runCatching {
            file.readLines().mapNotNull { line ->
                val i = line.lastIndexOf('\t')
                if (i <= 0) null else line.substring(i + 1).toLongOrNull()?.let { line.substring(0, i) to it }
            }.toMap(HashMap())
        }.getOrDefault(HashMap())

    @Synchronized private fun save(m: Map<String, Long>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(m.entries.joinToString("") { "${it.key}\t${it.value}\n" })
        if (!tmp.renameTo(file)) { file.writeText(tmp.readText()); tmp.delete() }
    }

    /** Remembers [sec] for [path] unless an earlier date is already kept. */
    @Synchronized fun keep(path: String, sec: Long) {
        val m = read()
        if ((m[path] ?: Long.MAX_VALUE) <= sec) return
        m[path] = sec
        save(m)
    }

    @Synchronized fun moved(moves: Map<String, String>) {
        val m = read()
        val hit = moves.filterKeys { it in m }
        if (hit.isEmpty()) return
        for ((from, to) in hit) m.remove(from)?.let { m[to] = it }
        save(m)
    }

    /** [tracks] with the kept date where it is earlier than the index's. */
    fun apply(tracks: List<Track>): List<Track> {
        val m = read()
        if (m.isEmpty()) return tracks
        return tracks.map { t -> m[t.file.path]?.takeIf { it < t.dateAddedSec }?.let { t.copy(dateAddedSec = it) } ?: t }
    }

    companion object {
        fun of(filesDir: File) = AddedDates(File(filesDir, "added-dates.txt"))
    }
}
