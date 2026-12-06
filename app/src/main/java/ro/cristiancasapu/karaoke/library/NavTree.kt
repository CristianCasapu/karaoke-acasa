package ro.cristiancasapu.karaoke.library

import java.io.File

/** The folder tree on the left of the library navigator: only the open branches are listed. */
object NavTree {
    data class Node(val dir: File, val label: String, val depth: Int, val count: Int, val expandable: Boolean, val expanded: Boolean)

    fun visible(top: List<Entry.Folder>, expanded: Set<File>, children: (File) -> List<Entry.Folder>): List<Node> {
        val out = mutableListOf<Node>()
        fun walk(fs: List<Entry.Folder>, depth: Int) {
            for (f in fs) {
                val kids = children(f.dir)
                val open = f.dir in expanded && kids.isNotEmpty()
                out += Node(f.dir, f.label, depth, f.trackCount, kids.isNotEmpty(), open)
                if (open) walk(kids, depth + 1)
            }
        }
        walk(top, 0)
        return out
    }

    private fun rootOf(dir: File, roots: List<File>) = roots.firstOrNull { dir == it || dir.path.startsWith(it.path + "/") }

    /** Folders to open so that [dir] is visible in the tree (its ancestors, from its music folder down). */
    fun pathTo(dir: File, roots: List<File>): Set<File> = crumbs(dir, roots).dropLast(1).toSet()

    /** From the music folder down to [dir]. */
    fun crumbs(dir: File, roots: List<File>): List<File> {
        val root = rootOf(dir, roots) ?: return listOf(dir)
        val chain = generateSequence(dir) { it.parentFile }.takeWhile { it != root.parentFile && it.path.length >= root.path.length }.toList()
        return chain.reversed()
    }
}
