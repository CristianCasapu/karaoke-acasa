package ro.cristiancasapu.karaoke.negative

import java.io.File

/**
 * #42 (owner, 2026-12-07): the song with the voice that a negative was made from, kept hidden next to it
 * (`<folder>/.originale/<negative's name>.mp4`) so the library shows the negative only and the player can switch.
 * A `.nomedia` keeps Android's media index out of the folder.
 */
object Originals {
    const val DIR = ".originale"

    fun of(negative: File): File = File(File(negative.parentFile, DIR), negative.nameWithoutExtension + ".mp4")

    fun has(negative: File): Boolean = of(negative).isFile

    /** The folder for [negative]'s original, created with its `.nomedia`. */
    fun prepare(negative: File): File {
        val dir = of(negative).parentFile!!
        dir.mkdirs()
        File(dir, ".nomedia").let { if (!it.exists()) it.createNewFile() }
        return of(negative)
    }

    /** Moves the originals of moved or renamed negatives along; one that cannot move stays where it was. */
    fun follow(moves: Map<File, File>) {
        for ((from, to) in moves) {
            val o = of(from)
            if (!o.isFile) continue
            val target = prepare(to)
            if (target.exists()) continue
            o.renameTo(target)
        }
    }
}
