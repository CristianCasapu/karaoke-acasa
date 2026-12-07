package ro.cristiancasapu.karaoke.library

import java.io.File

/** Several music folders: with more than one, the library starts on a "home" listing them. */
object Roots {
    /** A virtual folder, the home screen above the music folders. */
    val HOME = File("/:karaoke-acasa:")

    private fun inside(f: File, dir: File) = f.path.startsWith(dir.path + "/")

    /** Keeps the order, drops duplicates and folders already inside another one. */
    fun normalize(paths: List<String>): List<File> {
        val files = paths.map { File(it.trimEnd('/')) }.distinct()
        return files.filter { f -> files.none { other -> other != f && inside(f, other) } }
    }

    /** Only the songs inside the chosen music folders: what the app may rename or tag (never the rest of the phone). */
    fun within(roots: List<File>, tracks: List<Track>): List<Track> =
        tracks.filter { t -> roots.any { inside(t.file, it) } }

    fun home(roots: List<File>, tracks: List<Track>): List<Entry.Folder> = roots.map { r ->
        val ts = tracks.filter { inside(it.file, r) }
        Entry.Folder(r, ts.size, ts.maxOfOrNull { it.dateAddedSec } ?: 0, ts.minOfOrNull { it.dateAddedSec } ?: 0)
    }

    /** Search across all music folders; "" as the folder means "everything below /". */
    fun search(roots: List<File>, tracks: List<Track>, sort: Sort, query: String): List<Entry> =
        FolderTree(tracks.filter { t -> roots.any { inside(t.file, it) } }).list(File(""), sort, query)

    fun up(dir: File, roots: List<File>): File =
        if (dir in roots) (if (roots.size > 1) HOME else dir) else dir.parentFile ?: HOME
}
