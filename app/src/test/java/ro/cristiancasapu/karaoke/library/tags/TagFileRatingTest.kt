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
}
