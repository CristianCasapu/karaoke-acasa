package ro.cristiancasapu.karaoke.library.tags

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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26])
class TagFileTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun fixture(name: String): File {
        val f = File(tmp.newFolder(), name)
        javaClass.getResourceAsStream("/tags/$name")!!.use { i -> f.outputStream().use { i.copyTo(it) } }
        return f
    }

    /** A 1x1 PNG. */
    private val png = byteArrayOf(
        -119, 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 13, 73, 72, 68, 82, 0, 0, 0, 1, 0, 0, 0, 1, 8, 6, 0, 0, 0, 31, 21,
        -60, -119, 0, 0, 0, 13, 73, 68, 65, 84, 120, -38, 99, -8, -1, -1, 63, 0, 5, -2, 2, -2, -89, 53, -127, -124,
        0, 0, 0, 0, 73, 69, 78, 68, -82, 66, 96, -126,
    )

    private val all = setOf(Field.ARTIST, Field.TITLE, Field.ALBUM, Field.YEAR, Field.COVER)

    private fun roundTrip(name: String) {
        val f = fixture(name)
        val r = TagFile.write(f, Tags("Lumenar", "Zefirul", "Spiritus Sanctus", 1995, png), all)
        assertTrue(r.toString(), r is WriteResult.Ok)
        val t = TagFile.read(f)!!
        assertEquals(listOf("Lumenar", "Zefirul", "Spiritus Sanctus", 1995), listOf(t.artist, t.title, t.album, t.year))
        assertArrayEquals(png, t.cover)
        assertTrue(f.parentFile!!.listFiles()!!.none { it.name.contains(".tmp") })
    }

    @Test fun writesAndReadsBackMp3() = roundTrip("sine.mp3")

    @Test fun writesAndReadsBackM4a() = roundTrip("sine.m4a")

    @Test
    fun unsureFillsOnlyEmpty() {
        val f = fixture("sine.mp3")
        TagFile.write(f, Tags(null, "Titlul meu", null, null, null), all)
        TagFile.write(f, Tags("Lumenar", "Alt titlu", "Album", 2001, null), emptySet())
        val t = TagFile.read(f)!!
        assertEquals("Titlul meu", t.title)
        assertEquals("Lumenar", t.artist)
        assertEquals("Album", t.album)
        assertEquals(2001, t.year)
    }

    @Test
    fun confirmedOverwritesArtistAndTitleOnly() {
        val f = fixture("sine.m4a")
        TagFile.write(f, Tags("Vechi", "Vechi", "Albumul meu", 1990, null), all)
        TagFile.write(f, Tags("Lumenar", "Zefirul", "Alt album", 2000, null), setOf(Field.ARTIST, Field.TITLE))
        val t = TagFile.read(f)!!
        assertEquals(listOf("Lumenar", "Zefirul", "Albumul meu", 1990), listOf(t.artist, t.title, t.album, t.year))
    }

    @Test
    fun failedWriteLeavesOriginalUntouched() {
        val f = fixture("sine.mp3")
        val before = f.readBytes()
        f.parentFile!!.setWritable(false)
        try {
            val r = TagFile.write(f, Tags("Lumenar", "Zefirul", null, null, null), all)
            assertTrue(r is WriteResult.Failed)
        } finally {
            f.parentFile!!.setWritable(true)
        }
        assertArrayEquals(before, f.readBytes())
        assertTrue(f.parentFile!!.listFiles()!!.none { it.name.contains(".tmp") })
    }

    @Test
    fun beforeHoldsOldValuesForUndo() {
        val f = fixture("sine.mp3")
        TagFile.write(f, Tags("Vechi", "Titlu vechi", null, null, null), all)
        val r = TagFile.write(f, Tags("Lumenar", "Zefirul", "Album", 1995, null), all) as WriteResult.Ok
        assertEquals("Vechi", r.before.artist)
        assertEquals("Titlu vechi", r.before.title)
        assertNull(r.before.album)
    }
}
