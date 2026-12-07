package ro.cristiancasapu.karaoke.library.tags

import org.jaudiotagger.audio.AudioFile
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.Tag
import org.jaudiotagger.tag.TagOptionSingleton
import org.jaudiotagger.tag.images.ArtworkFactory
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.logging.Level
import java.util.logging.Logger

class Tags(val artist: String?, val title: String?, val album: String?, val year: Int?, val cover: ByteArray?) {
    override fun toString() = "Tags($artist, $title, $album, $year, cover=${cover?.size})"
}

enum class Field { ARTIST, TITLE, ALBUM, YEAR, COVER }

sealed interface WriteResult {
    data class Ok(val before: Tags) : WriteResult
    data class Failed(val why: String) : WriteResult
}

/**
 * Tags inside mp3 and mp4/m4a files (jaudiotagger). A write goes to a copy in the same folder, is read back and
 * compared, and only then replaces the original; on any failure the copy is deleted and the original untouched.
 */
object TagFile {
    val EXTENSIONS = setOf("mp3", "m4a", "mp4", "aac")

    init {
        Logger.getLogger("org.jaudiotagger").level = Level.OFF
        TagOptionSingleton.getInstance().isAndroid = true // artwork without javax.imageio, missing on Android
    }

    fun supports(f: File) = f.extension.lowercase() in EXTENSIONS

    fun read(f: File): Tags? = runCatching { tagsOf(AudioFileIO.read(f).tag) }.getOrNull()

    private fun tagsOf(t: Tag?): Tags {
        if (t == null) return Tags(null, null, null, null, null)
        fun get(k: FieldKey) = runCatching { t.getFirst(k) }.getOrNull()?.trim()?.takeUnless { it.isEmpty() }
        val year = get(FieldKey.YEAR)?.let { Regex("""\d{4}""").find(it)?.value?.toInt() }
        return Tags(get(FieldKey.ARTIST), get(FieldKey.TITLE), get(FieldKey.ALBUM), year, runCatching { t.firstArtwork?.binaryData }.getOrNull())
    }

    /** Undo: the file gets exactly [old] back; fields [old] does not have are removed. */
    fun restore(f: File, old: Tags): WriteResult = write(f, old, Field.entries.toSet(), clear = true)

    fun write(f: File, new: Tags, overwrite: Set<Field>, clear: Boolean = false): WriteResult {
        if (!supports(f)) return WriteResult.Failed("format")
        val copy = File(f.parentFile, ".${f.name}.tmp")
        try {
            val before = tagsOf(AudioFileIO.read(f).tag)
            f.copyTo(copy, overwrite = true)
            val af: AudioFile = AudioFileIO.readAs(copy, f.extension.lowercase())
            val tag = af.tagOrCreateAndSetDefault
            val want = if (clear) new else merge(before, new, overwrite)
            fun put(k: FieldKey, old: String?, v: String?) {
                if (v != null && v != old) tag.setField(k, v)
                if (v == null && old != null && clear) tag.deleteField(k)
            }
            put(FieldKey.ARTIST, before.artist, want.artist)
            put(FieldKey.TITLE, before.title, want.title)
            put(FieldKey.ALBUM, before.album, want.album)
            put(FieldKey.YEAR, before.year?.toString(), want.year?.toString())
            if (clear && want.cover == null && before.cover != null) tag.deleteArtworkField()
            if (want.cover != null && want.cover !== before.cover) {
                tag.deleteArtworkField()
                tag.setField(ArtworkFactory.getNew().apply {
                    binaryData = want.cover
                    mimeType = mime(want.cover)
                    pictureType = 3 // front cover
                })
            }
            AudioFileIO.write(af)
            val back = tagsOf(AudioFileIO.readAs(copy, f.extension.lowercase()).tag)
            if (!same(back, want, clear)) return WriteResult.Failed("verify").also { copy.delete() }
            Files.move(copy.toPath(), f.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            return WriteResult.Ok(before)
        } catch (e: Exception) {
            copy.delete()
            return WriteResult.Failed(e.javaClass.simpleName + ": " + (e.message ?: ""))
        }
    }

    /** Rule 5.5: fields in [overwrite] take the new value; the others only fill what is empty. */
    fun merge(old: Tags, new: Tags, overwrite: Set<Field>): Tags {
        fun <T> pick(field: Field, o: T?, n: T?): T? = if (n != null && (field in overwrite || o == null)) n else o
        return Tags(
            pick(Field.ARTIST, old.artist, new.artist),
            pick(Field.TITLE, old.title, new.title),
            pick(Field.ALBUM, old.album, new.album),
            pick(Field.YEAR, old.year, new.year),
            pick(Field.COVER, old.cover, new.cover),
        )
    }

    private fun same(a: Tags, b: Tags, clear: Boolean) = a.artist == b.artist && a.title == b.title && a.album == b.album &&
        a.year == b.year && (if (b.cover == null) !clear || a.cover == null else a.cover?.contentEquals(b.cover) == true)

    private fun mime(b: ByteArray) = if (b.size > 3 && b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte()) "image/png" else "image/jpeg"
}
