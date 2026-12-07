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
            if (audio.exists() && target.length() == audio.length()) audio.delete()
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
        from.copyTo(to, overwrite = false)
        if (to.length() != from.length()) {
            to.delete()
            throw IOException("copie incompletă: ${from.name}")
        }
        from.delete()
    }
}
