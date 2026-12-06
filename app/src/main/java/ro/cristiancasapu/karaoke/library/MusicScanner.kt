package ro.cristiancasapu.karaoke.library

import android.content.Context
import android.provider.MediaStore
import java.io.File

/** Thin MediaStore reader (checked on the tablet; the logic on top is tested on the JVM). */
class MusicScanner(private val context: Context) {
    @Suppress("DEPRECATION") // DATA is the real path; readable with "all files" access
    fun scan(): List<Track> {
        val cols = arrayOf(
            MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.DATE_ADDED,
        )
        val out = mutableListOf<Track>()
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cols, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, null,
        )?.use { c ->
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
