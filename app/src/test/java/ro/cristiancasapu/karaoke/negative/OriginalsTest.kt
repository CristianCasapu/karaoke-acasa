package ro.cristiancasapu.karaoke.negative

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** #42: the original follows its negative when it is moved or renamed. */
class OriginalsTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun theOriginalFollowsAMoveAndARename() {
        val a = tmp.newFolder("Petrecere"); val b = tmp.newFolder("Arhiva")
        val neg = File(a, "Lumenar - Zefirul (negativ).mp3").apply { writeText("n") }
        Originals.of(neg).apply { parentFile!!.mkdirs(); writeText("o") }
        val moved = File(b, "Lumenar - Zefirul.mp3")
        Originals.follow(mapOf(neg to moved))
        assertEquals("o", Originals.of(moved).readText())
        assertFalse(Originals.of(neg).exists())
        assertTrue(File(Originals.of(moved).parentFile, ".nomedia").isFile)
    }

    @Test
    fun aNegativeWithoutOriginalIsLeftAlone() {
        val neg = File(tmp.newFolder("P"), "x.mp3").apply { writeText("n") }
        Originals.follow(mapOf(neg to File(neg.parentFile, "y.mp3")))
        assertFalse(File(neg.parentFile, ".originale").exists())
    }
}
