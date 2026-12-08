package ro.cristiancasapu.karaoke.ui

import android.content.ClipData
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

/**
 * "Trimite versurile" and "Trimite negativul / melodia" from a song's menu (owner, 2026-12-08). The receiver gets the
 * text, or the right to read one audio file; the owner's file is never changed, moved or deleted.
 */
object ShareSong {
    /** The last resort, for a file neither the app's provider nor MediaStore can give: a passing copy; bigger ones are not copied. */
    private const val MAX_COPY = 300L * 1024 * 1024

    fun mime(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "mp3" -> "audio/mpeg"
        "mp4" -> "video/mp4"
        "m4a" -> "audio/mp4"
        else -> "audio/*"
    }

    fun lyricsIntent(text: String): Intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }

    fun audioIntent(uri: Uri, fileName: String): Intent = Intent(Intent.ACTION_SEND).apply {
        type = mime(fileName)
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(fileName, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    /** Only these are handed to another program, whatever path is asked for. */
    private val SONGS = setOf("mp3", "mp4", "m4a")

    /**
     * The address another program can read [file] at, under the file's own name (emulator, 2026-12-08: with
     * MediaStore's address Android's share window showed a number for the song). The app's own provider gives the
     * file as it is; where it cannot (a storage it does not cover), MediaStore's address, then a passing copy in the
     * app's cache. Reads the disk: not on the main thread. Null when it is not a song or nothing works.
     */
    fun audioUri(ctx: Context, file: File): Uri? {
        if (!file.isFile || file.extension.lowercase(Locale.ROOT) !in SONGS) return null
        return direct(ctx, file) ?: fromMediaStore(ctx, file) ?: fromCopy(ctx, file)
    }

    private fun direct(ctx: Context, file: File): Uri? =
        runCatching { FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file) }.getOrNull()

    private fun fromMediaStore(ctx: Context, file: File): Uri? = runCatching {
        val files = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val cols = arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.MEDIA_TYPE)
        ctx.contentResolver.query(files, cols, "${MediaStore.MediaColumns.DATA} = ?", arrayOf(file.path), null)?.use { c ->
            if (!c.moveToFirst()) return@use null
            val base = when (c.getInt(1)) {
                MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO -> MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                else -> return@use null
            }
            ContentUris.withAppendedId(base, c.getLong(0))
        }
    }.getOrNull()

    private fun fromCopy(ctx: Context, file: File): Uri? = runCatching {
        if (file.length() > MAX_COPY) return@runCatching null
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val copy = File(dir, file.name)
        file.copyTo(copy, overwrite = true)
        FileProvider.getUriForFile(ctx, ctx.packageName + ".files", copy)
    }.getOrNull()

    /** Opens Android's own window for choosing where to send; false when it could not be opened. */
    fun launch(ctx: Context, intent: Intent, title: String): Boolean =
        runCatching { ctx.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
}
