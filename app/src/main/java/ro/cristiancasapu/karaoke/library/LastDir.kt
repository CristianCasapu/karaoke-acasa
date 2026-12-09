package ro.cristiancasapu.karaoke.library

import java.io.File

/**
 * Where the library reopens (owner, 2026-12-09): the folder it was on, or its nearest parent still on disk; never a
 * folder outside the chosen ones. „Muzică favorită” stays as it is (the library checks it still has songs).
 */
object LastDir {
    fun resolve(saved: String?, roots: List<File>, exists: (File) -> Boolean = { it.isDirectory }): File? {
        if (saved.isNullOrBlank()) return null
        val f = File(saved)
        if (f == Roots.FAVORITES) return f
        val root = roots.firstOrNull { f == it || Roots.inside(f, it) } ?: return null
        var d: File? = f
        while (d != null && (d == root || Roots.inside(d, root))) {
            if (exists(d)) return d
            d = d.parentFile
        }
        return null
    }

    /** What is stored for the folder open now: nothing for the start of the library (it opens there anyway). */
    fun toSave(dir: File): String? = if (dir == Roots.HOME) null else dir.path
}
