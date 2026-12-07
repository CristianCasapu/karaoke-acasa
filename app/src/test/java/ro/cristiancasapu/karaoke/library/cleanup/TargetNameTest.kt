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
        assertEquals("Cargo - Ploaia - negativ", TargetName.base("Cargo", "Ploaia", Kind.NEGATIVE))
        assertEquals("Holograf - Ochii tăi - melodie", TargetName.base("Holograf", "Ochii tăi", Kind.SONG))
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
        assertTrue(TargetName.isTarget("Cargo - Ploaia - negativ", Kind.NEGATIVE))
        assertTrue(TargetName.isTarget("Cargo  -  Ploaia - negativ", Kind.NEGATIVE))
        assertFalse(TargetName.isTarget("Cargo - Ploaia - negativ", Kind.SONG))
        assertFalse(TargetName.isTarget("Cargo - Ploaia", Kind.NEGATIVE))
        assertFalse(TargetName.isTarget("Cargo - Ploaia (Backing Track) - negativ", Kind.NEGATIVE))
    }

    @Test
    fun sameTargetInOneBatchGetsSuffix() {
        val dir = tmp.newFolder()
        val taken = mutableSetOf<String>()
        val a = TargetName.free(dir, "Cargo - Ploaia - negativ", "mp3", taken).also { taken += "$it.mp3" }
        val b = TargetName.free(dir, "Cargo - Ploaia - negativ", "mp3", taken).also { taken += "$it.mp3" }
        assertEquals("Cargo - Ploaia - negativ", a)
        assertEquals("Cargo - Ploaia - negativ (2)", b)
    }

    @Test
    fun existingFileGetsSuffix() {
        val dir = tmp.newFolder()
        dir.resolve("Cargo - Ploaia - negativ.mp3").writeText("x")
        dir.resolve("Cargo - Ploaia - negativ (2).mp3").writeText("x")
        assertEquals("Cargo - Ploaia - negativ (3)", TargetName.free(dir, "Cargo - Ploaia - negativ", "mp3", emptySet()))
        assertEquals("Cargo - Ploaia - negativ", TargetName.free(dir, "Cargo - Ploaia - negativ", "mp4", emptySet()))
    }

    @Test
    fun aSuffixedDuplicateIsAlreadyInFormat() {
        assertTrue(TargetName.isTarget("Cargo - Ploaia - melodie (2)", Kind.SONG))
        assertTrue(TargetName.isTarget("Cargo - Ploaia - negativ (13)", Kind.NEGATIVE))
        assertFalse(TargetName.isTarget("Cargo - Ploaia (Live) - melodie (2)", Kind.SONG))
    }
}
