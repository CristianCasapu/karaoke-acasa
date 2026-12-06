package ro.cristiancasapu.karaoke.library

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.io.File

/** Only these are shown (owner, 2026-12-06): MP3 songs and negatives, and MP4 (WhatsApp sends songs as video). */
object AudioFiles {
    val EXTENSIONS = setOf("mp3", "mp4")
    fun allowed(f: File) = f.extension.lowercase() in EXTENSIONS
}

/** Thin MediaStore reader (checked on the tablet; the logic on top is tested on the JVM). */
class MusicScanner(private val context: Context) {
    fun scan(): List<Track> {
        // MediaStore files MP4 under video, so both tables are read; LIKE is case-insensitive for ASCII.
        val byExt = AudioFiles.EXTENSIONS.joinToString(" OR ") { "${MediaStore.MediaColumns.DATA} LIKE '%.$it'" }
        val notSystem = "${MediaStore.Audio.Media.IS_RINGTONE} = 0 AND ${MediaStore.Audio.Media.IS_NOTIFICATION} = 0" +
            " AND ${MediaStore.Audio.Media.IS_ALARM} = 0"
        val audio = read(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, MediaStore.Audio.Media.ARTIST, "($byExt) AND $notSystem")
        val video = read(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, MediaStore.Video.Media.ARTIST, "($byExt)")
        return (audio + video).distinctBy { it.file.path }.filter { AudioFiles.allowed(it.file) }
    }

    /** Negatives saved as M4A by older versions of the app (see FileOps.legacyNegativeTarget). */
    fun legacyNegatives(): List<Track> = read(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, MediaStore.Audio.Media.ARTIST,
        "${MediaStore.MediaColumns.DATA} LIKE '%(negativ).m4a'",
    ).filter { FileOps.legacyNegativeTarget(it.file) != null }

    @Suppress("DEPRECATION") // DATA is the real path; readable with "all files" access
    private fun read(uri: Uri, artistCol: String, where: String): List<Track> {
        val cols = arrayOf(
            MediaStore.MediaColumns.DATA, MediaStore.MediaColumns.TITLE, artistCol,
            MediaStore.Audio.Media.DURATION, MediaStore.MediaColumns.DATE_ADDED,
        )
        val out = mutableListOf<Track>()
        context.contentResolver.query(uri, cols, where, null, null)?.use { c ->
            while (c.moveToNext()) {
                val path = c.getString(0) ?: continue
                val artist = c.getString(2)?.takeUnless { it == MediaStore.UNKNOWN_STRING || it.isBlank() }
                val (a, t) = FileName.complete(File(path), artist, c.getString(1))
                out += Track(File(path), t, a, c.getLong(3), c.getLong(4), tagged = artist != null)
            }
        }
        return out
    }
}
