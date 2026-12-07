package ro.cristiancasapu.karaoke.library

import ro.cristiancasapu.karaoke.lyrics.Sidecar
import ro.cristiancasapu.karaoke.meta.Covers
import java.io.File
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files

sealed interface MoveResult {
    data class Done(val moved: List<File>) : MoveResult
    data class Conflict(val names: List<String>) : MoveResult
    data class Failed(val message: String) : MoveResult
}

sealed interface FileOpResult {
    data class Ok(val file: File) : FileOpResult
    data object InvalidName : FileOpResult
    data object Exists : FileOpResult
    data class Failed(val message: String) : FileOpResult
}

/**
 * Organizing music: new folder, move, rename. Lyrics files (.lrc/.txt) always follow their song.
 * Never deletes a song: a move is a rename, or a copy that is verified before the source is removed.
 */
object FileOps {
    private fun validName(name: String): String? {
        val n = name.trim()
        return n.takeUnless { it.isEmpty() || it == "." || it == ".." || '/' in it || '\u0000' in it }
    }

    fun createFolder(parent: File, name: String): FileOpResult {
        val n = validName(name) ?: return FileOpResult.InvalidName
        val dir = File(parent, n)
        if (dir.exists()) return FileOpResult.Exists
        return if (dir.mkdirs()) FileOpResult.Ok(dir) else FileOpResult.Failed("nu pot crea dosarul")
    }

    /** The song, its lyrics and its cover (hidden ".Song.jpg"). */
    private fun companions(audio: File) = (listOf(audio) + Sidecar.all(audio) + Covers.of(audio)).filter { it == audio || it.isFile }

    private fun renamed(from: File, audio: File, newBase: String): File =
        if (from == Covers.of(audio)) File(audio.parentFile, ".$newBase.jpg")
        else File(audio.parentFile, newBase + from.name.removePrefix(Sidecar.base(audio)))

    fun move(audios: List<File>, dest: File): MoveResult {
        val plan = audios.flatMap { companions(it) }.map { it to File(dest, it.name) }
        val duplicates = plan.groupBy { it.second }.filter { it.value.size > 1 }.keys
        val conflicts = plan.filter { (_, to) -> to.exists() || to in duplicates }.map { it.second.name }.distinct()
        if (conflicts.isNotEmpty()) return MoveResult.Conflict(conflicts)
        if (!dest.isDirectory && !dest.mkdirs()) return MoveResult.Failed("nu pot crea dosarul")
        return try {
            for ((from, to) in plan) relocate(from, to)
            MoveResult.Done(audios.map { File(dest, it.name) })
        } catch (e: IOException) {
            MoveResult.Failed(e.message ?: "eroare la mutare")
        }
    }

    fun rename(audio: File, newBase: String): FileOpResult {
        val n = validName(newBase) ?: return FileOpResult.InvalidName
        val ext = audio.name.removePrefix(Sidecar.base(audio))
        val target = File(audio.parentFile, n + ext)
        val plan = companions(audio).map { it to renamed(it, audio, n) }
        if (plan.any { (from, to) -> to.exists() && to != from }) return FileOpResult.Exists
        return try {
            for ((from, to) in plan) relocate(from, to)
            FileOpResult.Ok(target)
        } catch (e: IOException) {
            FileOpResult.Failed(e.message ?: "eroare la redenumire")
        }
    }

    /**
     * Negatives the app saved as "… (negativ).m4a" before 2026-12-06 become ".mp4": the same MP4 container,
     * so nothing is re-encoded. Lyrics and cover keep their names (the base name does not change).
     */
    fun legacyNegativeTarget(f: File): File? =
        if (f.name.lowercase().endsWith("(negativ).m4a")) File(f.parentFile, f.name.dropLast(4) + ".mp4") else null

    fun toMp4(audio: File): FileOpResult {
        val target = legacyNegativeTarget(audio) ?: return FileOpResult.InvalidName
        if (target.exists()) return FileOpResult.Exists
        return try {
            relocate(audio, target)
            FileOpResult.Ok(target)
        } catch (e: IOException) {
            FileOpResult.Failed(e.message ?: "eroare la redenumire")
        }
    }

    /** Never replaces an existing file: Files.move without REPLACE_EXISTING fails instead of overwriting. */
    private fun relocate(from: File, to: File) = ro.cristiancasapu.karaoke.library.tags.FileLocks.withPath(from.path) { relocateLocked(from, to) }

    private fun relocateLocked(from: File, to: File) {
        if (from == to) return
        try {
            Files.move(from.toPath(), to.toPath())
            return
        } catch (e: FileAlreadyExistsException) {
            throw IOException("există deja: ${to.name}")
        } catch (e: IOException) {
            // another volume: copy, verify, then remove the source
        }
        copyThenRemove(from, to) { a, b -> a.copyTo(b, overwrite = false) }
    }

    /**
     * Another volume: the source goes only when the copy is identical byte for byte (plan reparații C1); otherwise
     * the copy is removed and the source stays. Runs on the caller's (IO) thread, never the UI one.
     */
    internal fun copyThenRemove(from: File, to: File, copy: (File, File) -> Unit) {
        if (to.exists()) throw IOException("există deja: ${to.name}")
        // Copied under a hidden name first: a copy cut halfway (card full) never shows up as a broken song
        // under the real name (final review #10); only a checked copy takes the name, never over another file.
        val part = File(to.parentFile, ".${to.name}.part")
        try {
            part.delete()
            copy(from, part)
            if (!sameBytes(from, part)) throw IOException("copie diferită: ${from.name}")
            Files.move(part.toPath(), to.toPath())
        } finally {
            part.delete()
        }
        from.delete()
    }

    /** Fills [buf] as far as the stream goes (InputStream.readNBytes needs API 33; the app starts at 26). */
    internal fun readFull(s: java.io.InputStream, buf: ByteArray): Int {
        var n = 0
        while (n < buf.size) {
            val r = s.read(buf, n, buf.size - n)
            if (r < 0) break
            n += r
        }
        return n
    }

    private fun sameBytes(a: File, b: File): Boolean {
        if (!b.isFile || a.length() != b.length()) return false
        a.inputStream().buffered(1 shl 16).use { x ->
            b.inputStream().buffered(1 shl 16).use { y ->
                val p = ByteArray(1 shl 16); val q = ByteArray(1 shl 16)
                while (true) {
                    val n = readFull(x, p)
                    val m = readFull(y, q)
                    if (n != m) return false
                    if (n == 0) return true
                    for (i in 0 until n) if (p[i] != q[i]) return false
                }
            }
        }
    }
}
