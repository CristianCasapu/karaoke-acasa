package ro.cristiancasapu.karaoke.player

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import ro.cristiancasapu.karaoke.library.Track
import java.io.File

/** A song opened from a file manager ("Deschide cu Karaoke Acasă"): found as a real file when possible. */
object ExternalAudio {
    /** The library track with this file name (and size, when there are several). */
    fun match(name: String, size: Long?, tracks: List<Track>): Track? {
        val same = tracks.filter { it.file.name == name }
        if (same.size == 1 && (size == null || same[0].file.length() == size)) return same[0]
        if (size == null) return null
        return same.singleOrNull { it.file.length() == size }
    }

    /** A song playing from a content:// link (no real file), as its media id. */
    fun isLink(path: String) = path.startsWith("content://")

    /** Only files in shared storage: a path handed over by another app must not point into private folders. */
    fun allowed(f: File): Boolean = f.isFile && f.canonicalPath.startsWith("/storage/")

    /** The real file behind [uri], so the lyrics can be read and saved next to it; null when unknown. */
    fun resolve(context: Context, uri: Uri, tracks: List<Track>): File? {
        if (uri.scheme == "file") return uri.path?.let(::File)?.takeIf(::allowed)
        val cr = context.contentResolver
        runCatching {
            cr.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.let(::File)?.takeIf(::allowed)?.let { return it }
            }
        }
        // e.g. "/document/primary:Music/Pop/a.mp3" from the system file manager
        uri.lastPathSegment?.substringAfter("primary:", "")?.takeIf { it.isNotBlank() }?.let { rel ->
            File("/storage/emulated/0/$rel").takeIf(::allowed)?.let { return it }
        }
        return runCatching {
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (!c.moveToFirst()) return null
                val name = c.getString(0) ?: return null
                val size = if (c.isNull(1)) null else c.getLong(1)
                match(name, size, tracks)?.file
            }
        }.getOrNull()
    }

    fun displayName(context: Context, uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment ?: "?"
}
