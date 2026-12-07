package ro.cristiancasapu.karaoke.library

import java.io.File

/**
 * Deleting never deletes for good (owner, 2026-12-07, D-0005): a song goes to Android's trash (API 30+, files
 * MediaStore knows), where it can be restored for about 30 days, or else to the "Coș" folder in its music root.
 */
object Trash {
    const val FOLDER = "Coș"
    private const val SYSTEM_TRASH_SDK = 30

    data class Split(val system: List<Pair<File, Long>>, val folder: List<File>)

    /** [idOf] is the file's MediaStore id, or null when MediaStore does not know it (a ".nomedia" folder). */
    fun split(files: List<File>, sdk: Int, idOf: (File) -> Long?): Split {
        val system = ArrayList<Pair<File, Long>>()
        val folder = ArrayList<File>()
        for (f in files) {
            val id = if (sdk >= SYSTEM_TRASH_SDK) idOf(f) else null
            if (id != null) system += f to id else folder += f
        }
        return Split(system, folder)
    }

    /** The "Coș" folder of the music root holding [file]; outside every root, next to it. */
    fun folderFor(file: File, roots: List<File>): File {
        val root = roots.firstOrNull { Roots.inside(file, it) } ?: file.parentFile ?: file
        return File(root, FOLDER)
    }

    /**
     * Moves the songs (with their lyrics and cover, so a restore brings them back together) into the "Coș" folder.
     * A name already there is never overwritten: that group goes to a subfolder named by [now].
     */
    fun toFolder(files: List<File>, roots: List<File>, now: () -> String): MoveResult {
        val moved = ArrayList<File>()
        for ((bin, group) in files.groupBy { folderFor(it, roots) }) {
            when (val r = FileOps.move(group, bin)) {
                is MoveResult.Done -> moved += r.moved
                is MoveResult.Conflict -> when (val again = FileOps.move(group, File(bin, now()))) {
                    is MoveResult.Done -> moved += again.moved
                    else -> return again
                }
                is MoveResult.Failed -> return r
            }
        }
        return MoveResult.Done(moved)
    }

    /** Where each song went (its stars and marks follow it): the moved file with its name, in its bin. */
    fun destinations(files: List<File>, moved: List<File>, roots: List<File>): Map<File, File> = files.mapNotNull { f ->
        val bin = folderFor(f, roots)
        moved.firstOrNull { it.name == f.name && Roots.inside(it, bin) }?.let { f to it }
    }.toMap()

    /** Android's trash renames a song to ".trashed-<time>-<name>" in its folder; it may still come back. */
    fun inSystemTrash(file: File): Boolean {
        val tail = "-" + file.name
        return file.parentFile?.list()?.any { n ->
            n.startsWith(".trashed-") && n.endsWith(tail) && n.length > 9 + tail.length &&
                n.substring(9, n.length - tail.length).all { it.isDigit() }
        } ?: false
    }

    /** The songs no longer at their place (moved before a failure stopped the rest). */
    fun left(files: List<File>): List<File> = files.filter { !it.exists() }

    /** One delete at a time, from the app's question until Android's answer: a double tap does nothing. */
    class Gate {
        private val busy = java.util.concurrent.atomic.AtomicBoolean(false)
        fun tryStart(): Boolean = busy.compareAndSet(false, true)
        fun done() = busy.set(false)
    }

    /** A path inside some "Coș" folder. */
    fun inBin(path: String): Boolean = path.split('/').dropLast(1).any { it == FOLDER }
}

