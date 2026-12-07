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

    private fun id3Size(b: ByteArray): Int =
        if (b.size > 10 && b[0] == 'I'.code.toByte() && b[1] == 'D'.code.toByte() && b[2] == '3'.code.toByte())
            10 + ((b[6].toInt() and 0x7f) shl 21 or ((b[7].toInt() and 0x7f) shl 14) or ((b[8].toInt() and 0x7f) shl 7) or (b[9].toInt() and 0x7f))
        else 0
}
