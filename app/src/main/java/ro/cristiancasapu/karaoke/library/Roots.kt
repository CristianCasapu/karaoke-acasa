package ro.cristiancasapu.karaoke.library

import java.io.File

/** Several music folders: with more than one, the library starts on a "home" listing them. */
object Roots {
    /** A virtual folder, the home screen above the music folders. */
    val HOME = File("/:karaoke-acasa:")

    /** A virtual folder, „Muzică favorită”: the songs with at least 4 stars (spec 2026-12-07). */
    val FAVORITES = File("/:karaoke-acasa:favorite")

    private fun favoritesRow(count: Int) = if (count > 0) listOf(Entry.Folder(FAVORITES, count, 0, 0)) else emptyList()

    /** The favourites row first in the top listing of each music folder (a phone with one folder never sees home). */
    fun withFavorites(dir: File, roots: List<File>, listed: List<Entry>, favorites: Int): List<Entry> =
        if (dir in roots) favoritesRow(favorites) + listed else listed

    fun inside(f: File, dir: File) = f.path.startsWith(dir.path + "/")

    /** [path] lies in one of [roots]; with no roots chosen yet (a new install) everything counts. */
    fun allows(roots: List<File>, path: String): Boolean = roots.isEmpty() || roots.any { inside(File(path), it) }

    /** Keeps the order, drops duplicates and folders already inside another one. */
    fun normalize(paths: List<String>): List<File> {
        val files = paths.map { File(it.trimEnd('/')) }.distinct()
        return files.filter { f -> files.none { other -> other != f && inside(f, other) } }
    }

    /** Only the songs inside the chosen music folders: what the app may rename or tag (never the rest of the phone). */
    fun within(roots: List<File>, tracks: List<Track>): List<Track> =
        tracks.filter { t -> roots.any { inside(t.file, it) } }

    fun home(roots: List<File>, tracks: List<Track>, favorites: Int = 0): List<Entry.Folder> = favoritesRow(favorites) + roots.map { r ->
        val ts = tracks.filter { inside(it.file, r) }
        Entry.Folder(r, ts.size, ts.maxOfOrNull { it.dateAddedSec } ?: 0, ts.minOfOrNull { it.dateAddedSec } ?: 0)
    }

    /** Search across all music folders; "" as the folder means "everything below /". */
    fun search(roots: List<File>, tracks: List<Track>, sort: Sort, query: String): List<Entry> =
        FolderTree(tracks.filter { t -> roots.any { inside(t.file, it) } }).list(File(""), sort, query)

    fun up(dir: File, roots: List<File>): File =
        if (dir == FAVORITES) (if (roots.size > 1) HOME else roots.firstOrNull() ?: HOME)
        else if (dir in roots) (if (roots.size > 1) HOME else dir) else dir.parentFile ?: HOME
}
