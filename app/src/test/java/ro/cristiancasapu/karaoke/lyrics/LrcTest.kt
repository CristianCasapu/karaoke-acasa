package ro.cristiancasapu.karaoke.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcTest {
    private val src = """
        [ar:Holograf]
        [ti:Acasă]
        [offset:+500]

        [00:01.00]Primul vers
        [00:05.50][01:10.25]Refren repetat
        o linie fără timp
        [00:09.123]Al treilea
    """.trimIndent()

    @Test
    fun parsesTagsOffsetAndRepeatedTimes() {
        val doc = Lrc.parse(src)
        assertEquals("Holograf", doc.tags["ar"])
        assertEquals(listOf(500L, 5000L, 8623L, 69750L), doc.lines.map { it.timeMs })
        assertEquals(listOf("Primul vers", "Refren repetat", "Al treilea", "Refren repetat"), doc.lines.map { it.text })
    }

    @Test
    fun writeThenParseKeepsTimesToTheMillisecond() {
        val doc = Lrc.parse(src)
        val again = Lrc.parse(Lrc.write(doc))
        assertEquals(doc.lines, again.lines)
        assertEquals("Holograf", again.tags["ar"])
    }

    @Test
    fun plainTextIsNotLrc() {
        assertEquals(false, Lrc.looksLikeLrc("Versul unu\nVersul doi"))
        assertEquals(true, Lrc.looksLikeLrc(src))
    }
}
