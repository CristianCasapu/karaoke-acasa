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

class Tags(
    val artist: String?, val title: String?, val album: String?, val year: Int?, val cover: ByteArray?,
    /** #54: who wrote the verses and the music, each as one text (several names joined with ", "). */
    val lyricist: String? = null, val composer: String? = null,
) {
    override fun toString() = "Tags($artist, $title, $album, $year, cover=${cover?.size}, $lyricist, $composer)"
}

enum class Field { ARTIST, TITLE, ALBUM, YEAR, COVER, LYRICIST, COMPOSER }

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
        fun text(k: FieldKey) = runCatching { t.getFirst(k) }.getOrNull()?.trim()?.takeUnless { it.isEmpty() }
        val year = text(FieldKey.YEAR)?.let { Regex("""\d{4}""").find(it)?.value?.toInt() }
        return Tags(
            text(FieldKey.ARTIST), text(FieldKey.TITLE), text(FieldKey.ALBUM), year, runCatching { t.firstArtwork?.binaryData }.getOrNull(),
            lyricist = text(FieldKey.LYRICIST), composer = text(FieldKey.COMPOSER),
        )
    }

    /** What the cleanup writes and its journal remembers; the credits (#54) are not among them. */
    val BASIC = setOf(Field.ARTIST, Field.TITLE, Field.ALBUM, Field.YEAR, Field.COVER)

    /**
     * Undo: of [fields], the file gets exactly what [old] has; those [old] does not have are removed. The other
     * fields stay as they are: undoing a cleanup never takes away credits written since.
     */
    fun restore(f: File, old: Tags, fields: Set<Field> = BASIC): WriteResult =
        FileLocks.withPath(f.path) { writeLocked(f, old, fields, clear = true, keepFrames = false) }

    /**
     * [keepFrames]: for writes nobody asked for one by one (the credits): an mp3 whose tag holds frames the library
     * would not write back is refused, as for the stars (plan reparații C5).
     */
    fun write(f: File, new: Tags, overwrite: Set<Field>, clear: Boolean = false, keepFrames: Boolean = false): WriteResult =
        FileLocks.withPath(f.path) { writeLocked(f, new, overwrite, clear, keepFrames) }

    private fun writeLocked(f: File, new: Tags, overwrite: Set<Field>, clear: Boolean, keepFrames: Boolean): WriteResult {
        if (!supports(f)) return WriteResult.Failed("format")
        val copy = File(f.parentFile, ".${f.name}.tmp")
        try {
            val before = tagsOf(AudioFileIO.read(f).tag)
            val want = if (clear) restored(before, new, overwrite) else merge(before, new, overwrite)
            // The file already says all this: nothing to write, so no copy, no new MediaStore row, no new date.
            if (same(before, want, clear = true)) return WriteResult.Ok(before)
            val rawBefore = if (keepFrames) rawFrames(f)?.size ?: return WriteResult.Failed("frames") else 0
            f.copyTo(copy, overwrite = true)
            val af: AudioFile = AudioFileIO.readAs(copy, f.extension.lowercase())
            val tag = af.tagOrCreateAndSetDefault
            if (keepFrames && tag is ID3v22Tag) return WriteResult.Failed("format").also { copy.delete() }
            val heldBefore = tag.fieldCount
            fun put(k: FieldKey, old: String?, v: String?) {
                if (v != null && v != old) tag.setField(k, v)
                if (v == null && old != null && clear) tag.deleteField(k)
            }
            put(FieldKey.ARTIST, before.artist, want.artist)
            put(FieldKey.TITLE, before.title, want.title)
            put(FieldKey.ALBUM, before.album, want.album)
            put(FieldKey.YEAR, before.year?.toString(), want.year?.toString())
            put(FieldKey.LYRICIST, before.lyricist, want.lyricist)
            put(FieldKey.COMPOSER, before.composer, want.composer)
            if (clear && want.cover == null && before.cover != null) tag.deleteArtworkField()
            if (want.cover != null && want.cover !== before.cover) {
                tag.deleteArtworkField()
                tag.setField(ArtworkFactory.getNew().apply {
                    binaryData = want.cover
                    mimeType = mime(want.cover)
                    pictureType = 3 // front cover
                })
            }
            val added = tag.fieldCount - heldBefore
            AudioFileIO.write(af)
            // The frames really in the file must be the ones it had plus the ones added: fewer means the library
            // dropped a frame it could not read (an encrypted one, say), and the owner's file would lose it.
            if (keepFrames && tag is AbstractID3v2Tag && (rawFrames(copy)?.size ?: -1) < rawBefore + added)
                return WriteResult.Failed("frames").also { copy.delete() }
            val back = tagsOf(AudioFileIO.readAs(copy, f.extension.lowercase()).tag)
            if (!same(back, want, clear)) return WriteResult.Failed("verify").also { copy.delete() }
            Files.move(copy.toPath(), f.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            return WriteResult.Ok(before)
        } catch (e: Exception) {
            copy.delete()
            return WriteResult.Failed(e.javaClass.simpleName + ": " + (e.message ?: ""))
        } catch (e: OutOfMemoryError) {
            // A huge file must not take the app down: the write fails, is retried, then given up.
            copy.delete()
            return WriteResult.Failed("OutOfMemoryError")
        }
    }

    /** [before] with the [fields] taken from [old], empty ones included: what an undo leaves in the file. */
    private fun restored(before: Tags, old: Tags, fields: Set<Field>): Tags {
        fun <T> pick(field: Field, now: T?, was: T?): T? = if (field in fields) was else now
        return Tags(
            pick(Field.ARTIST, before.artist, old.artist),
            pick(Field.TITLE, before.title, old.title),
            pick(Field.ALBUM, before.album, old.album),
            pick(Field.YEAR, before.year, old.year),
            pick(Field.COVER, before.cover, old.cover),
            lyricist = pick(Field.LYRICIST, before.lyricist, old.lyricist),
            composer = pick(Field.COMPOSER, before.composer, old.composer),
        )
    }

    private const val FREEFORM_RATING = "----:com.apple.iTunes:RATING"

    /** The app's own POPM frame; frames other players wrote are never changed. */
    const val POPM_EMAIL = "karaoke-acasa"

    private fun popms(t: AbstractID3v2Tag): List<TagField> = runCatching { t.getFrame("POPM").orEmpty() }.getOrDefault(emptyList())

    private fun ownFrames(t: AbstractID3v2Tag): Int = popms(t).count { popmBody(it)?.emailToUser == POPM_EMAIL }

    /** A frame of the file's ID3v2 tag as written: its id and where its body starts in the file. */
    internal data class RawFrame(val id: String, val bodyAt: Int, val size: Int, val flags: Int = 0, val extended: Boolean = false)

    /**
     * The frames really written in the file's ID3v2 tag (v2.3/v2.4), walked from the bytes; null for an
     * unsynchronised tag or one that cannot be walked (counted as holding frames the library may lose).
     */
    internal fun rawFrames(f: File): List<RawFrame>? = runCatching {
        f.inputStream().use { input ->
            val h = ByteArray(10).let { b -> b.copyOf(ro.cristiancasapu.karaoke.library.FileOps.readFull(input, b)) }
            if (h.size < 10 || h[0] != 'I'.code.toByte() || h[1] != 'D'.code.toByte() || h[2] != '3'.code.toByte()) return emptyList()
            val v = h[3].toInt(); val flags = h[5].toInt() and 0xFF
            if (v !in 3..4 || flags and 0x80 != 0) return null
            fun syncsafe(b: ByteArray, o: Int) = ((b[o].toInt() and 0x7F) shl 21) or ((b[o + 1].toInt() and 0x7F) shl 14) or
                ((b[o + 2].toInt() and 0x7F) shl 7) or (b[o + 3].toInt() and 0x7F)
            fun plain(b: ByteArray, o: Int) = ((b[o].toInt() and 0xFF) shl 24) or ((b[o + 1].toInt() and 0xFF) shl 16) or
                ((b[o + 2].toInt() and 0xFF) shl 8) or (b[o + 3].toInt() and 0xFF)
            val body = ByteArray(syncsafe(h, 6)).let { b -> b.copyOf(ro.cristiancasapu.karaoke.library.FileOps.readFull(input, b)) }
            val extended = flags and 0x40 != 0
            val start = if (!extended) 0 else if (v == 4) syncsafe(body, 0) else plain(body, 0) + 4
            fun walk(synchsafe: Boolean): List<RawFrame>? {
                var i = start
                val out = ArrayList<RawFrame>()
                while (i + 10 <= body.size && body[i] != 0.toByte()) {
                    val size = if (synchsafe) syncsafe(body, i + 4) else plain(body, i + 4)
                    if (size < 0 || i + 10 + size > body.size) return null
                    val ff = ((body[i + 8].toInt() and 0xFF) shl 8) or (body[i + 9].toInt() and 0xFF)
                    out += RawFrame(String(body, i, 4, Charsets.ISO_8859_1), 10 + i + 10, size, ff, extended)
                    i += 10 + size
                }
                return out
            }
            // v2.4 sizes are synchsafe, but iTunes wrote plain ones: those are tried when the first walk fails (#9).
            if (v == 4) walk(true) ?: walk(false) else walk(false)
        }
    }.getOrNull()

    /**
     * [to] = [from] with only the rating byte of the app's own POPM frame changed (0: no rating); false without one.
     * The copy is streamed and one byte is written in place: the file is never loaded whole (final review #4).
     */
    private fun patchOwnPopm(from: File, to: File, stars: Int?): Boolean {
        val mark = (POPM_EMAIL + "\u0000").toByteArray(Charsets.ISO_8859_1)
        val frames = rawFrames(from) ?: return false
        // By hand only in a plain tag: no extended header (its CRC would go stale), no flags on the own frame (#9).
        if (frames.any { it.extended }) return false
        from.copyTo(to, overwrite = true)
        java.io.RandomAccessFile(to, "rw").use { raf ->
            val own = frames.firstOrNull { fr ->
                fr.id == "POPM" && fr.size > mark.size && ByteArray(mark.size).also { raf.seek(fr.bodyAt.toLong()); raf.readFully(it) }.contentEquals(mark)
            } ?: return false
            if (own.flags != 0) return false
            raf.seek(own.bodyAt.toLong() + mark.size)
            raf.write(if (stars == null) 0 else RatingScale.toPopm(stars))
        }
        return true
    }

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
        } ?: (t as? Mp4Tag)?.let(::freeformStars)
    }.getOrNull()

    /**
     * Plan reparații C2: in m4a other players (foobar2000, MusicBee, Mp3tag) keep stars in the freeform
     * "----:com.apple.iTunes:RATING" atom, 0–100 or 1–5. Read only; the app keeps writing its own score atom.
     */
    private fun freeformStars(t: Mp4Tag): Int? {
        fun of(key: String) = runCatching { t.getFirst(key) }.getOrNull()?.trim()?.toDoubleOrNull()
        val v = of(FREEFORM_RATING) ?: of("----:com.apple.iTunes:rating") ?: return null
        val stars = when {
            v <= 0 || v > 100 -> return null
            v <= 5 -> kotlin.math.round(v).toInt()
            else -> kotlin.math.round(v / 20).toInt()
        }
        return stars.takeIf { it in 1..5 }
    }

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
                is Mp4Tag -> {
                    // The freeform RATING is shared with other players: it goes only when it still holds the app's stars.
                    val mine = ownStars(tag)
                    if (stars == null) {
                        tag.deleteField(Mp4FieldKey.SCORE)
                        if (mine != null && freeformStars(tag) == mine) tag.deleteField(FREEFORM_RATING)
                    } else {
                        tag.setField(Mp4FieldKey.SCORE, RatingScale.toMp4(stars).toString())
                        // The scale another player already uses (1–5) is kept; otherwise 0–100 (final review #11).
                        val fiveScale = runCatching { tag.getFirst(FREEFORM_RATING) }.getOrNull()?.trim()?.toDoubleOrNull()?.let { it in 1.0..5.0 } == true
                        val value = if (fiveScale) stars.toString() else RatingScale.toMp4(stars).toString()
                        tag.deleteField(FREEFORM_RATING)
                        tag.setField(org.jaudiotagger.tag.mp4.field.Mp4TagReverseDnsField(FREEFORM_RATING, "com.apple.iTunes", "RATING", value))
                    }
                    Unit
                }
                is ID3v22Tag -> return WriteResult.Failed("format").also { copy.delete() }
                is AbstractID3v2Tag -> {
                    val keep = ArrayList(popms(tag).filter { popmBody(it)?.emailToUser != POPM_EMAIL })
                    if (stars != null) keep.add(tag.createFrame("POPM").apply { body = FrameBodyPOPM(POPM_EMAIL, RatingScale.toPopm(stars).toLong(), 0) })
                    if (keep.isEmpty()) tag.removeFrame("POPM") else tag.setFrame("POPM", keep)
                    // Emulator test 2026-12-07: an emptied ID3v2 tag is "deleted" by jaudiotagger by blanking only its
                    // header, so the old frames stay in front of the audio. The copy then starts where the audio does.
                    // Plan reparații C5: frames jaudiotagger did not keep (encrypted, unreadable) are never lost: when
                    // the file has more frames than the library holds, only the app's own rating byte is changed.
                    val rawBefore = rawFrames(f)?.size ?: Int.MAX_VALUE
                    val ownBefore = (read.tag as? AbstractID3v2Tag)?.let(::ownFrames) ?: 0
                    if (tag.fieldCount == 0 && rawBefore > ownBefore) {
                        if (!patchOwnPopm(f, copy, stars)) return WriteResult.Failed("frames").also { copy.delete() }
                        null
                    } else if (tag.fieldCount == 0) {
                        stripId3v2(f, copy, audioStart)
                        null
                    } else {
                        AudioFileIO.write(af)
                        val expected = rawBefore.toLong() - ownBefore + (if (stars != null) 1 else 0)
                        if ((rawFrames(copy)?.size ?: -1).toLong() < expected && !patchOwnPopm(f, copy, stars))
                            return WriteResult.Failed("frames").also { copy.delete() }
                        null
                    }
                }
                else -> return WriteResult.Failed("format").also { copy.delete() }
            }?.let { AudioFileIO.write(af) }
            if (ownStars(AudioFileIO.readAs(copy, f.extension.lowercase()).tag) != stars) return WriteResult.Failed("verify").also { copy.delete() }
            Files.move(copy.toPath(), f.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            return WriteResult.Ok(before)
        } catch (e: Exception) {
            copy.delete()
            return WriteResult.Failed(e.javaClass.simpleName + ": " + (e.message ?: ""))
        } catch (e: OutOfMemoryError) {
            // A huge file must not take the app down at every flush: the write fails and is retried, then dropped.
            copy.delete()
            return WriteResult.Failed("OutOfMemoryError")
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
            lyricist = pick(Field.LYRICIST, old.lyricist, new.lyricist),
            composer = pick(Field.COMPOSER, old.composer, new.composer),
        )
    }

    private fun same(a: Tags, b: Tags, clear: Boolean) = a.artist == b.artist && a.title == b.title && a.album == b.album &&
        a.year == b.year && a.lyricist == b.lyricist && a.composer == b.composer &&
        (if (b.cover == null) !clear || a.cover == null else a.cover?.contentEquals(b.cover) == true)

    private fun mime(b: ByteArray) = if (b.size > 3 && b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte()) "image/png" else "image/jpeg"
}
