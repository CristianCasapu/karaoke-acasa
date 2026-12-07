package ro.cristiancasapu.karaoke.library.tags

import org.jaudiotagger.audio.AudioFile
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.audio.mp3.MP3File
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.Tag
import org.jaudiotagger.tag.TagField
import org.jaudiotagger.tag.TagOptionSingleton
import org.jaudiotagger.tag.id3.AbstractID3v2Frame
import org.jaudiotagger.tag.id3.AbstractID3v2Tag
import org.jaudiotagger.tag.id3.ID3v22Tag
import org.jaudiotagger.tag.id3.framebody.FrameBodyPOPM
import org.jaudiotagger.tag.mp4.Mp4FieldKey
import org.jaudiotagger.tag.mp4.Mp4Tag
import ro.cristiancasapu.karaoke.library.RatingScale
import ro.cristiancasapu.karaoke.library.Stars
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

    fun write(f: File, new: Tags, overwrite: Set<Field>, clear: Boolean = false): WriteResult =
        FileLocks.withPath(f.path) { writeLocked(f, new, overwrite, clear) }

    private fun writeLocked(f: File, new: Tags, overwrite: Set<Field>, clear: Boolean): WriteResult {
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

    /** The app's own POPM frame; frames other players wrote are never changed. */
    const val POPM_EMAIL = "karaoke-acasa"

    private fun popms(t: AbstractID3v2Tag): List<TagField> = runCatching { t.getFrame("POPM").orEmpty() }.getOrDefault(emptyList())

    private fun popmBody(f: TagField): FrameBodyPOPM? = ((f as? AbstractID3v2Frame)?.body as? FrameBodyPOPM)

    private fun ownStars(t: Tag?): Int? = when (t) {
        is Mp4Tag -> runCatching { t.getFirst(Mp4FieldKey.SCORE) }.getOrNull()?.trim()?.toIntOrNull()?.let { RatingScale.fromMp4(it) }
        is AbstractID3v2Tag -> popms(t).mapNotNull { popmBody(it) }.firstOrNull { it.emailToUser == POPM_EMAIL }
            ?.let { RatingScale.fromPopm(it.rating.toInt()) }
        else -> null
    }

    /** Stars in the file: the app's own frame first, else the highest frame of another player; anything odd is null. */
    fun readRating(f: File): Int? = runCatching {
        val t = AudioFileIO.read(f).tag
        ownStars(t) ?: (t as? AbstractID3v2Tag)?.let { id3 ->
            popms(id3).mapNotNull { popmBody(it) }.filter { it.emailToUser != POPM_EMAIL }
                .maxOfOrNull { it.rating }?.takeIf { it in 0..255 }?.let { RatingScale.fromPopm(it.toInt()) }
        }
    }.getOrNull()

    /**
     * Writes [stars] (null: removes the app's own rating) the same way as [write]: on a copy, read back and checked,
     * then swapped in; the original is untouched on any failure.
     */
    fun writeRating(f: File, stars: Int?): WriteResult = FileLocks.withPath(f.path) { writeRatingLocked(f, stars) }

    private fun writeRatingLocked(f: File, stars: Int?): WriteResult {
        if (!supports(f) || (stars != null && !Stars.valid(stars))) return WriteResult.Failed("format")
        val copy = File(f.parentFile, ".${f.name}.tmp")
        try {
            val read = AudioFileIO.read(f)
            val before = tagsOf(read.tag)
            // Final review 2026-12-07: the file already says this (or has no rating to remove): nothing to write, so
            // no copy, no new MediaStore row and no new date for the song.
            if (ownStars(read.tag) == stars) return WriteResult.Ok(before)
            val audioStart = (read as? MP3File)?.mP3AudioHeader?.mp3StartByte
            f.copyTo(copy, overwrite = true)
            val af: AudioFile = AudioFileIO.readAs(copy, f.extension.lowercase())
            when (val tag = af.tagOrCreateAndSetDefault) {
                is Mp4Tag -> if (stars == null) tag.deleteField(Mp4FieldKey.SCORE) else tag.setField(Mp4FieldKey.SCORE, RatingScale.toMp4(stars).toString())
                is ID3v22Tag -> return WriteResult.Failed("format").also { copy.delete() }
                is AbstractID3v2Tag -> {
                    val keep = ArrayList(popms(tag).filter { popmBody(it)?.emailToUser != POPM_EMAIL })
                    if (stars != null) keep.add(tag.createFrame("POPM").apply { body = FrameBodyPOPM(POPM_EMAIL, RatingScale.toPopm(stars).toLong(), 0) })
                    if (keep.isEmpty()) tag.removeFrame("POPM") else tag.setFrame("POPM", keep)
                    // Emulator test 2026-12-07: an emptied ID3v2 tag is "deleted" by jaudiotagger by blanking only its
                    // header, so the old frames stay in front of the audio. The copy then starts where the audio does.
                    if (tag.fieldCount == 0) {
                        stripId3v2(f, copy, audioStart)
                        null
                    } else Unit
                }
                else -> return WriteResult.Failed("format").also { copy.delete() }
            }?.let { AudioFileIO.write(af) }
            if (ownStars(AudioFileIO.readAs(copy, f.extension.lowercase()).tag) != stars) return WriteResult.Failed("verify").also { copy.delete() }
            Files.move(copy.toPath(), f.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            return WriteResult.Ok(before)
        } catch (e: Exception) {
            copy.delete()
            return WriteResult.Failed(e.javaClass.simpleName + ": " + (e.message ?: ""))
        }
    }

    /**
     * Writes [to] as [from] without its leading ID3v2 block (header, frames, padding, footer). [audioStart] is where
     * jaudiotagger found the first audio frame: the block must end exactly there, so a header that claims more bytes
     * than the tag has (or a footer flag in a v2.3 tag) can never cut into the audio (final review 2026-12-07).
     */
    private fun stripId3v2(from: File, to: File, audioStart: Long?) {
        val head = ByteArray(10)
        from.inputStream().use { if (it.read(head) != 10) throw java.io.IOException("short") }
        if (head[0] != 'I'.code.toByte() || head[1] != 'D'.code.toByte() || head[2] != '3'.code.toByte()) throw java.io.IOException("no ID3v2")
        val size = ((head[6].toInt() and 0x7f) shl 21) or ((head[7].toInt() and 0x7f) shl 14) or ((head[8].toInt() and 0x7f) shl 7) or (head[9].toInt() and 0x7f)
        val footer = head[3].toInt() == 4 && (head[5].toInt() and 0x10) != 0
        val skip = 10L + size + (if (footer) 10 else 0)
        if (skip >= from.length()) throw java.io.IOException("tag covers the file")
        if (audioStart == null || skip != audioStart) throw java.io.IOException("tag end $skip is not where the audio starts")
        from.inputStream().use { i ->
            var left = skip
            while (left > 0) { val n = i.skip(left); if (n <= 0) throw java.io.IOException("skip"); left -= n }
            to.outputStream().use { o -> i.copyTo(o) }
        }
        if (to.length() != from.length() - skip) throw java.io.IOException("short copy")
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
