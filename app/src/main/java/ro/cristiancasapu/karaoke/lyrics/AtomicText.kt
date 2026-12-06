package ro.cristiancasapu.karaoke.lyrics

import java.io.File
import java.io.IOException
import java.io.Writer

/** Writes a text file through a temporary file in the same folder, then renames it: never a truncated file. */
object AtomicText {
    fun write(target: File, block: (Writer) -> Unit) {
        val tmp = File(target.parentFile, ".${target.name}.tmp")
        try {
            tmp.bufferedWriter(Charsets.UTF_8).use(block)
            if (!tmp.renameTo(target)) {
                target.delete()
                if (!tmp.renameTo(target)) throw IOException("nu pot scrie ${target.name}")
            }
        } finally {
            tmp.delete()
        }
    }

    fun write(target: File, text: String) = write(target) { it.write(text) }
}
