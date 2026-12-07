package ro.cristiancasapu.karaoke.library.cleanup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ro.cristiancasapu.karaoke.library.Kind

class TargetNameTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun formatsWithKind() {
        assertEquals("Lumenar - Zefirul - negativ", TargetName.base("Lumenar", "Zefirul", Kind.NEGATIVE))
        assertEquals("Orizont - Norii tăi - melodie", TargetName.base("Orizont", "Norii tăi", Kind.SONG))
    }

    @Test
    fun forbiddenCharsBecomeSpaces() {
        assertEquals("AC DC - Live - melodie", TargetName.base("AC/DC:", "Live?", Kind.SONG))
        assertEquals("A B - C D - negativ", TargetName.base(" A  \"B\" ", "C*<>|D\u0001", Kind.NEGATIVE))
    }

    @Test
    fun longTitleIsCutFirst() {
        val artist = "Ș".repeat(40)
        val base = TargetName.base(artist, "ă".repeat(300), Kind.NEGATIVE)
        assertTrue((base + ".mp3").toByteArray(Charsets.UTF_8).size <= 180)
        assertTrue(base.startsWith("$artist - ă"))
        assertTrue(base.endsWith(" - negativ"))
    }

    @Test
    fun isTargetIgnoresSpacing() {
        assertTrue(TargetName.isTarget("Lumenar - Zefirul - negativ", Kind.NEGATIVE))
        assertTrue(TargetName.isTarget("Lumenar  -  Zefirul - negativ", Kind.NEGATIVE))
        assertFalse(TargetName.isTarget("Lumenar - Zefirul - negativ", Kind.SONG))
        assertFalse(TargetName.isTarget("Lumenar - Zefirul", Kind.NEGATIVE))
        assertFalse(TargetName.isTarget("Lumenar - Zefirul (Backing Track) - negativ", Kind.NEGATIVE))
    }

    @Test
    fun sameTargetInOneBatchGetsSuffix() {
        val dir = tmp.newFolder()
        val taken = mutableSetOf<String>()
        val a = TargetName.free(dir, "Lumenar - Zefirul - negativ", "mp3", taken).also { taken += "$it.mp3" }
        val b = TargetName.free(dir, "Lumenar - Zefirul - negativ", "mp3", taken).also { taken += "$it.mp3" }
        assertEquals("Lumenar - Zefirul - negativ", a)
        assertEquals("Lumenar - Zefirul - negativ (2)", b)
    }

    @Test
    fun existingFileGetsSuffix() {
        val dir = tmp.newFolder()
        dir.resolve("Lumenar - Zefirul - negativ.mp3").writeText("x")
        dir.resolve("Lumenar - Zefirul - negativ (2).mp3").writeText("x")
        assertEquals("Lumenar - Zefirul - negativ (3)", TargetName.free(dir, "Lumenar - Zefirul - negativ", "mp3", emptySet()))
        assertEquals("Lumenar - Zefirul - negativ", TargetName.free(dir, "Lumenar - Zefirul - negativ", "mp4", emptySet()))
    }

    @Test
    fun aSuffixedDuplicateIsAlreadyInFormat() {
        assertTrue(TargetName.isTarget("Lumenar - Zefirul - melodie (2)", Kind.SONG))
        assertTrue(TargetName.isTarget("Lumenar - Zefirul - negativ (13)", Kind.NEGATIVE))
        assertFalse(TargetName.isTarget("Lumenar - Zefirul (Live) - melodie (2)", Kind.SONG))
    }
}
