package ro.cristiancasapu.karaoke.library.tags

import org.jaudiotagger.audio.AudioFileIO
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

/** #54, D-0008: who wrote the verses and the music goes into the file's own tags, only where they are empty. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class TagFileCreditsTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun fixture(name: String): File {
        val f = File(tmp.newFolder(), name)
        javaClass.getResourceAsStream("/tags/$name")!!.use { i -> f.outputStream().use { i.copyTo(it) } }
        return f
    }

    private fun credits(lyricist: String? = "Ion Pădureanu, Ana Vale", composer: String? = "Dan Munte", album: String? = null, year: Int? = null) =
        Tags(null, null, album, year, null, lyricist = lyricist, composer = composer)

    private fun roundTrip(name: String) {
        val f = fixture(name)
        val r = TagFile.write(f, credits(album = "Albumul verii", year = 1998), emptySet(), keepFrames = true)
        assertTrue(r.toString(), r is WriteResult.Ok)
        val t = TagFile.read(f)!!
        assertEquals(listOf("Ion Pădureanu, Ana Vale", "Dan Munte", "Albumul verii", 1998), listOf(t.lyricist, t.composer, t.album, t.year))
        assertTrue(f.parentFile!!.listFiles()!!.none { it.name.contains(".tmp") })
    }

    @Test fun lyricistAndComposerAreWrittenToMp3() = roundTrip("sine.mp3")

    @Test fun lyricistAndComposerAreWrittenToMp4() = roundTrip("sine.m4a")

    @Test
    fun filledFieldsAreNotOverwritten() {
        for (name in listOf("sine.mp3", "sine.m4a")) {
            val f = fixture(name)
            TagFile.write(f, Tags("Lumenar", "Zefirul", "Albumul meu", 1990, null, lyricist = "Scris de mine"), Field.entries.toSet())
            val r = TagFile.write(f, credits(album = "Alt album", year = 2001), emptySet(), keepFrames = true)
            assertTrue(r.toString(), r is WriteResult.Ok)
            val t = TagFile.read(f)!!
            assertEquals(name, listOf("Lumenar", "Zefirul", "Albumul meu", 1990, "Scris de mine", "Dan Munte"), listOf(t.artist, t.title, t.album, t.year, t.lyricist, t.composer))
        }
    }

    private fun id3Size(b: ByteArray): Int =
        if (b.size < 10 || b[0] != 'I'.code.toByte() || b[1] != 'D'.code.toByte() || b[2] != '3'.code.toByte()) 0
        else 10 + (((b[6].toInt() and 0x7F) shl 21) or ((b[7].toInt() and 0x7F) shl 14) or ((b[8].toInt() and 0x7F) shl 7) or (b[9].toInt() and 0x7F))

    /** An mp3 with an empty ID3v2.3 tag and nothing after the sound, and that sound. */
    private fun bareMp3(): Pair<File, ByteArray> {
        val f = fixture("sine.mp3")
        val af = AudioFileIO.read(f)
        (af as org.jaudiotagger.audio.mp3.MP3File).iD3v2Tag = org.jaudiotagger.tag.id3.ID3v23Tag()
        af.iD3v1Tag = null
        AudioFileIO.write(af)
        val b = f.readBytes()
        return f to b.copyOfRange(id3Size(b), b.size)
    }

    @Test
    fun theAudioIsUntouchedByACreditsWrite() {
        val (f, audio) = bareMp3()
        val r = TagFile.write(f, credits(album = "Albumul verii", year = 1998), emptySet(), keepFrames = true)
        assertTrue(r.toString(), r is WriteResult.Ok)
        val after = f.readBytes()
        assertEquals("Ion Pădureanu, Ana Vale", TagFile.read(f)!!.lyricist)
        assertArrayEquals(audio, after.copyOfRange(id3Size(after), after.size))
    }

    private fun mdat(b: ByteArray): ByteArray {
        val s = String(b, Charsets.ISO_8859_1)
        val i = s.indexOf("mdat")
        val size = ((b[i - 4].toInt() and 0xFF) shl 24) or ((b[i - 3].toInt() and 0xFF) shl 16) or ((b[i - 2].toInt() and 0xFF) shl 8) or (b[i - 1].toInt() and 0xFF)
        return b.copyOfRange(i + 4, i - 4 + size)
    }

    @Test
    fun theSoundOfAnMp4IsUntouchedToo() {
        val f = fixture("sine.m4a")
        val sound = mdat(f.readBytes())
        assertTrue(sound.size > 1000)
        val r = TagFile.write(f, credits(), emptySet(), keepFrames = true)
        assertTrue(r.toString(), r is WriteResult.Ok)
        assertArrayEquals(sound, mdat(f.readBytes()))
    }

    @Test
    fun restoreRemovesWhatWasAdded() {
        for (name in listOf("sine.mp3", "sine.m4a")) {
            val f = fixture(name)
            val r = TagFile.write(f, credits(), emptySet(), keepFrames = true) as WriteResult.Ok
            assertNull(r.before.lyricist)
            assertTrue(TagFile.restore(f, r.before, Field.entries.toSet()) is WriteResult.Ok)
            val t = TagFile.read(f)!!
            assertNull(name, t.lyricist)
            assertNull(name, t.composer)
        }
    }

    /**
     * Undoing a cleanup gives back the artist, title, album, year and cover its journal remembers. The credits are
     * not in that journal: they stay in the file.
     */
    @Test
    fun undoingACleanupKeepsTheCredits() {
        for (name in listOf("sine.mp3", "sine.m4a")) {
            val f = fixture(name)
            val cleanup = TagFile.write(f, Tags("Lumenar", "Zefirul", "Albumul verii", 1998, null), TagFile.BASIC) as WriteResult.Ok
            TagFile.write(f, credits(), emptySet(), keepFrames = true)
            val journal = Tags(cleanup.before.artist, cleanup.before.title, cleanup.before.album, cleanup.before.year, cleanup.before.cover)
            assertTrue(TagFile.restore(f, journal) is WriteResult.Ok)
            val t = TagFile.read(f)!!
            assertEquals(name, listOf(cleanup.before.artist, cleanup.before.title, cleanup.before.album, cleanup.before.year), listOf(t.artist, t.title, t.album, t.year))
            assertEquals(name, listOf("Ion Pădureanu, Ana Vale", "Dan Munte"), listOf(t.lyricist, t.composer))
        }
    }

    /** What the file already says is not written again: no copy, no new date for the song. */
    @Test
    fun aWriteThatChangesNothingLeavesTheFileAlone() {
        val f = fixture("sine.mp3")
        TagFile.write(f, credits(album = "Albumul verii", year = 1998), emptySet(), keepFrames = true)
        f.setLastModified(1_600_000_000_000)
        val before = f.readBytes()
        val r = TagFile.write(f, credits(lyricist = "Altcineva", composer = "Altul", album = "Alt album", year = 2001), emptySet(), keepFrames = true)
        assertTrue(r.toString(), r is WriteResult.Ok)
        assertArrayEquals(before, f.readBytes())
        assertEquals(1_600_000_000_000, f.lastModified())
    }

    /**
     * Like the stars (plan reparații C5): a tag with a frame the library does not keep (here an encrypted one) is
     * never rewritten for the credits: nothing is written, the file stays as it was.
     */
    @Test
    fun creditsAreRefusedWhenTheLibraryWouldLoseAFrame() {
        val (f, audio) = bareMp3()
        val body = "TIT2".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0, 0, 0, 4, 0, 0, 0) + "Abc".toByteArray(Charsets.ISO_8859_1) +
            "ZZZZ".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0, 0, 0, 4, 0, 0x40, 1, 2, 3, 4)
        val n = body.size
        f.writeBytes(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0, 0, 0, ((n shr 7) and 0x7F).toByte(), (n and 0x7F).toByte()) + body + audio)
        val before = f.readBytes()
        val r = TagFile.write(f, credits(), emptySet(), keepFrames = true)
        assertTrue(r.toString(), r is WriteResult.Failed)
        assertArrayEquals(before, f.readBytes())
        assertTrue(f.parentFile!!.listFiles()!!.none { it.name.contains(".tmp") })
    }
}
