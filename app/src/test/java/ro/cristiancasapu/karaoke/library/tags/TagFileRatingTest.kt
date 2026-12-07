package ro.cristiancasapu.karaoke.library.tags

import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.TagField
import org.jaudiotagger.tag.id3.AbstractID3v2Frame
import org.jaudiotagger.tag.id3.AbstractID3v2Tag
import org.jaudiotagger.tag.id3.framebody.FrameBodyPOPM
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.random.Random

/** Spec „Favorite și stele”: the rating in the file, POPM (own frame) for mp3 and the "rate" atom for mp4. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26])
class TagFileRatingTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun fixture(name: String): File {
        val f = File(tmp.newFolder(), name)
        javaClass.getResourceAsStream("/tags/$name")!!.use { i -> f.outputStream().use { i.copyTo(it) } }
        return f
    }

    /** A POPM frame another player left in the file. */
    private fun addForeignPopm(f: File, email: String, value: Long) {
        val af = AudioFileIO.read(f)
        val tag = af.tagOrCreateAndSetDefault as AbstractID3v2Tag
        val frame = tag.createFrame("POPM")
        frame.body = FrameBodyPOPM(email, value, 0)
        val list = ArrayList<TagField>(tag.getFrame("POPM").orEmpty())
        list.add(frame)
        tag.setFrame("POPM", list)
        AudioFileIO.write(af)
    }

    private fun popmEmails(f: File): List<String> =
        (AudioFileIO.read(f).tag as AbstractID3v2Tag).getFrame("POPM").orEmpty()
            .map { ((it as AbstractID3v2Frame).body as FrameBodyPOPM).emailToUser }

    @Test
    fun mp3WriteReadEachStar() {
        val f = fixture("sine.mp3")
        for (s in 1..5) {
            val r = TagFile.writeRating(f, s)
            assertTrue(r.toString(), r is WriteResult.Ok)
            assertEquals(s, TagFile.readRating(f))
        }
        assertEquals(listOf(TagFile.POPM_EMAIL), popmEmails(f))
    }

    @Test
    fun m4aWriteRead() {
        val f = fixture("sine.m4a")
        val r = TagFile.writeRating(f, 4)
        assertTrue(r.toString(), r is WriteResult.Ok)
        assertEquals(4, TagFile.readRating(f))
        assertTrue(TagFile.writeRating(f, null) is WriteResult.Ok)
        assertNull(TagFile.readRating(f))
    }

    @Test
    fun clearRemovesOnlyOwnFrame() {
        val f = fixture("sine.mp3")
        addForeignPopm(f, "Windows Media Player 9 Series", 128)
        assertTrue(TagFile.writeRating(f, 5) is WriteResult.Ok)
        assertEquals(5, TagFile.readRating(f))
        assertTrue(TagFile.writeRating(f, null) is WriteResult.Ok)
        assertEquals(3, TagFile.readRating(f))
        assertEquals(listOf("Windows Media Player 9 Series"), popmEmails(f))
    }

    @Test
    fun foreignFrameReadWhenNoOwn() {
        val f = fixture("sine.mp3")
        addForeignPopm(f, "other@player", 40)
        addForeignPopm(f, "Windows Media Player 9 Series", 230)
        assertEquals(5, TagFile.readRating(f))
    }

    @Test
    fun identityWriteKeepsRating() {
        val f = fixture("sine.mp3")
        assertTrue(TagFile.writeRating(f, 4) is WriteResult.Ok)
        val w = TagFile.write(f, Tags("Artistul Unu", "Melodia Unu", null, null, null), setOf(Field.ARTIST, Field.TITLE))
        assertTrue(w.toString(), w is WriteResult.Ok)
        assertEquals(4, TagFile.readRating(f))
        assertTrue(TagFile.restore(f, (w as WriteResult.Ok).before) is WriteResult.Ok)
        assertEquals(4, TagFile.readRating(f))
    }

    @Test
    fun readRatingOfGarbageIsNull() {
        val f = File(tmp.newFolder(), "stricat.mp3").apply { writeBytes(Random(7).nextBytes(100)) }
        assertNull(TagFile.readRating(f))
        assertNull(TagFile.readRating(File(tmp.root, "lipsa.mp3")))
    }

    @Test
    fun failedWriteLeavesOriginal() {
        val f = fixture("sine.mp3")
        val bytes = f.readBytes()
        f.parentFile!!.setWritable(false)
        try {
            assertTrue(TagFile.writeRating(f, 5) is WriteResult.Failed)
        } finally {
            f.parentFile!!.setWritable(true)
        }
        assertArrayEquals(bytes, f.readBytes())
        assertEquals(listOf(f.name), f.parentFile!!.list()!!.toList())
    }

    /** Emulator test 2026-12-07: a removed rating stayed in an mp3 whose ID3v2 tag held only that frame. */
    @Test
    fun clearOnMp3LeavesNoOwnFrame() {
        val f = fixture("sine.mp3")
        assertTrue(TagFile.writeRating(f, 5) is WriteResult.Ok)
        val r = TagFile.writeRating(f, null)
        assertTrue(r.toString(), r is WriteResult.Ok)
        assertNull(TagFile.readRating(f))
        val bytes = String(f.readBytes(), Charsets.ISO_8859_1)
        assertTrue("own POPM still in the file", !bytes.contains(TagFile.POPM_EMAIL))
    }

    /** Only the rating in the ID3v2 tag: removing it must not leave it behind, nor fail. */
    @Test
    fun clearWhenTheRatingIsTheOnlyFrame() {
        val f = fixture("sine.mp3")
        val af = AudioFileIO.read(f)
        (af as org.jaudiotagger.audio.mp3.MP3File).iD3v2Tag = org.jaudiotagger.tag.id3.ID3v23Tag()
        af.iD3v1Tag = null
        AudioFileIO.write(af)
        val original = f.readBytes()
        assertTrue(TagFile.writeRating(f, 5) is WriteResult.Ok)
        assertEquals(5, TagFile.readRating(f))
        val r = TagFile.writeRating(f, null)
        assertTrue(r.toString(), r is WriteResult.Ok)
        assertNull(TagFile.readRating(f))
        assertTrue("own POPM still in the file", !String(f.readBytes(), Charsets.ISO_8859_1).contains(TagFile.POPM_EMAIL))
        // The audio starts where it did before the rating: no leftover bytes in front of it.
        val audio = original.copyOfRange(id3Size(original), original.size)
        assertArrayEquals(audio, f.readBytes())
    }

    /**
     * Plan reparații C5: a tag that also holds a frame jaudiotagger does not keep (here an encrypted one) is never
     * cut away when the app's rating goes: the tag stays, with the other frame, and the rating reads as none.
     */
    @Test
    fun clearKeepsATagWithAFrameJaudiotaggerDropped() {
        val (f, audio) = onlyOwnRating()
        val b = f.readBytes()
        val size = id3Size(b)
        var end = size
        while (end > 10 && b[end - 1] == 0.toByte()) end--
        // ZZZZ, 4 bytes, v2.3 flags: encrypted (0x40 in the second flag byte), method byte then data.
        val extra = "ZZZZ".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0, 0, 0, 4, 0, 0x40, 1, 2, 3, 4)
        val body = b.copyOfRange(10, end) + extra
        val n = body.size
        val header = byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0,
            ((n shr 21) and 0x7F).toByte(), ((n shr 14) and 0x7F).toByte(), ((n shr 7) and 0x7F).toByte(), (n and 0x7F).toByte())
        f.writeBytes(header + body + audio)
        assertEquals(5, TagFile.readRating(f))
        val r = TagFile.writeRating(f, null)
        assertTrue(r.toString(), r is WriteResult.Ok)
        assertNull(TagFile.readRating(f))
        val after = f.readBytes()
        assertTrue("the other frame is kept", String(after, Charsets.ISO_8859_1).contains("ZZZZ"))
        assertArrayEquals(audio, after.copyOfRange(after.size - audio.size, after.size))
    }

    /** Plan reparații C5: with a frame the library would lose and no own frame to change, nothing is written. */
    @Test
    fun aFirstRatingIsRefusedWhenTheLibraryWouldLoseAFrame() {
        val f = fixture("sine.mp3")
        val af = AudioFileIO.read(f)
        (af as org.jaudiotagger.audio.mp3.MP3File).iD3v2Tag = org.jaudiotagger.tag.id3.ID3v23Tag()
        af.iD3v1Tag = null
        AudioFileIO.write(af)
        val plain = f.readBytes()
        val audio = plain.copyOfRange(id3Size(plain), plain.size)
        val body = "TIT2".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0, 0, 0, 4, 0, 0, 0) + "Abc".toByteArray(Charsets.ISO_8859_1) +
            "ZZZZ".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0, 0, 0, 4, 0, 0x40, 1, 2, 3, 4)
        val n = body.size
        f.writeBytes(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0, 0, 0, ((n shr 7) and 0x7F).toByte(), (n and 0x7F).toByte()) + body + audio)
        val before = f.readBytes()
        val r = TagFile.writeRating(f, 4)
        assertTrue(r.toString(), r is WriteResult.Failed)
        assertArrayEquals(before, f.readBytes())
    }

    /** A file whose ID3v2 tag holds only the app's rating, and the audio bytes that follow the tag. */
    private fun onlyOwnRating(): Pair<File, ByteArray> {
        val f = fixture("sine.mp3")
        val af = AudioFileIO.read(f)
        (af as org.jaudiotagger.audio.mp3.MP3File).iD3v2Tag = org.jaudiotagger.tag.id3.ID3v23Tag()
        af.iD3v1Tag = null
        AudioFileIO.write(af)
        val original = f.readBytes()
        val audio = original.copyOfRange(id3Size(original), original.size)
        assertTrue(TagFile.writeRating(f, 5) is WriteResult.Ok)
        return f to audio
    }

    private fun endsWith(b: ByteArray, tail: ByteArray) =
        b.size >= tail.size && b.copyOfRange(b.size - tail.size, b.size).contentEquals(tail)

    /** Final review 2026-12-07: a header that claims more bytes than the tag has must never cut into the audio. */
    @Test
    fun aHeaderClaimingTooMuchNeverCutsTheAudio() {
        val (f, audio) = onlyOwnRating()
        val b = f.readBytes()
        val size = id3Size(b) - 10 + 2000
        b[6] = ((size shr 21) and 0x7f).toByte(); b[7] = ((size shr 14) and 0x7f).toByte()
        b[8] = ((size shr 7) and 0x7f).toByte(); b[9] = (size and 0x7f).toByte()
        f.writeBytes(b)
        val r = TagFile.writeRating(f, null)
        assertTrue("audio cut after $r", endsWith(f.readBytes(), audio))
    }

    /** Final review 2026-12-07: the footer flag means nothing in a v2.3 tag; it must not cost 10 audio bytes. */
    @Test
    fun theFooterFlagOfAv23TagIsIgnored() {
        val (f, audio) = onlyOwnRating()
        val b = f.readBytes()
        assertEquals(3, b[3].toInt())
        b[5] = (b[5].toInt() or 0x10).toByte()
        f.writeBytes(b)
        val r = TagFile.writeRating(f, null)
        assertTrue("audio cut after $r", endsWith(f.readBytes(), audio))
    }

    /** Final review 2026-12-07: removing a rating the file never had is done at once, without touching the file. */
    @Test
    fun removingARatingThatIsNotThereLeavesTheFileAlone() {
        val f = fixture("sine.mp3")
        val af = AudioFileIO.read(f)
        (af as org.jaudiotagger.audio.mp3.MP3File).iD3v2Tag = null
        af.iD3v1Tag = null
        AudioFileIO.write(af)
        val before = f.readBytes()
        val r = TagFile.writeRating(f, null)
        assertTrue(r.toString(), r is WriteResult.Ok)
        assertArrayEquals(before, f.readBytes())
    }

    /** The same rating again does not rewrite the file (no copy, no new MediaStore row, no new date). */
    @Test
    fun theSameRatingAgainLeavesTheFileAlone() {
        val f = fixture("sine.mp3")
        assertTrue(TagFile.writeRating(f, 4) is WriteResult.Ok)
        val before = f.readBytes()
        val stamp = f.lastModified() - 5_000
        f.setLastModified(stamp)
        assertTrue(TagFile.writeRating(f, 4) is WriteResult.Ok)
        assertArrayEquals(before, f.readBytes())
        assertEquals(stamp, f.lastModified())
    }

    /**
     * Plan reparații C2: in m4a, other players keep stars in the freeform "----:com.apple.iTunes:RATING" atom
     * (0–100, sometimes 0–5); it is read like another player's POPM, and never changed.
     */
    @Test
    fun m4aFreeformRatingOfAnotherPlayerIsRead() {
        for ((value, stars) in listOf("80" to 4, "100" to 5, "3" to 3)) {
            val f = fixture("sine.m4a")
            val af = AudioFileIO.read(f)
            val tag = af.tagOrCreateAndSetDefault as org.jaudiotagger.tag.mp4.Mp4Tag
            tag.setField(org.jaudiotagger.tag.mp4.field.Mp4TagReverseDnsField("----:com.apple.iTunes:RATING", "com.apple.iTunes", "RATING", value))
            AudioFileIO.write(af)
            assertEquals(value, stars, TagFile.readRating(f))
            f.parentFile!!.deleteRecursively()
        }
    }

    /** Plan reparații C2: the app's stars also go to the freeform RATING (0–100), so other players see them. */
    @Test
    fun m4aStarsAreAlsoWrittenForOtherPlayers() {
        val f = fixture("sine.m4a")
        assertTrue(TagFile.writeRating(f, 4) is WriteResult.Ok)
        val tag = AudioFileIO.read(f).tag as org.jaudiotagger.tag.mp4.Mp4Tag
        assertEquals("80", tag.getFirst("----:com.apple.iTunes:RATING"))
        assertTrue(TagFile.writeRating(f, null) is WriteResult.Ok)
        assertEquals("", (AudioFileIO.read(f).tag as org.jaudiotagger.tag.mp4.Mp4Tag).getFirst("----:com.apple.iTunes:RATING"))
    }

    /** Clearing the app's stars leaves a RATING another player changed since. */
    @Test
    fun m4aClearKeepsARatingAnotherPlayerChanged() {
        val f = fixture("sine.m4a")
        TagFile.writeRating(f, 4)
        val af = AudioFileIO.read(f)
        (af.tag as org.jaudiotagger.tag.mp4.Mp4Tag).setField(org.jaudiotagger.tag.mp4.field.Mp4TagReverseDnsField("----:com.apple.iTunes:RATING", "com.apple.iTunes", "RATING", "40"))
        AudioFileIO.write(af)
        assertTrue(TagFile.writeRating(f, null) is WriteResult.Ok)
        assertEquals(2, TagFile.readRating(f))
    }

    private fun id3Size(b: ByteArray): Int =
        if (b.size > 10 && b[0] == 'I'.code.toByte() && b[1] == 'D'.code.toByte() && b[2] == '3'.code.toByte())
            10 + ((b[6].toInt() and 0x7f) shl 21 or ((b[7].toInt() and 0x7f) shl 14) or ((b[8].toInt() and 0x7f) shl 7) or (b[9].toInt() and 0x7f))
        else 0
}
