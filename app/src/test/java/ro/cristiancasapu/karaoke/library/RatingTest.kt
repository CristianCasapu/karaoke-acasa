package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Spec „Favorite și stele”: the scale in files, the stored marks, the favourites order. */
class RatingTest {
    @Test
    fun popmScaleBothWays() {
        assertEquals(listOf(1, 64, 128, 196, 255), (1..5).map { RatingScale.toPopm(it) })
        assertNull(RatingScale.fromPopm(0))
        assertEquals(1, RatingScale.fromPopm(31))
        assertEquals(2, RatingScale.fromPopm(32))
        assertEquals(3, RatingScale.fromPopm(159))
        assertEquals(4, RatingScale.fromPopm(160))
        assertEquals(5, RatingScale.fromPopm(224))
        assertNull(RatingScale.fromPopm(-1))
        assertNull(RatingScale.fromPopm(256))
        (1..5).forEach { assertEquals(it, RatingScale.fromPopm(RatingScale.toPopm(it))) }
    }

    @Test
    fun mp4ScaleBothWays() {
        assertEquals(80, RatingScale.toMp4(4))
        assertEquals(4, RatingScale.fromMp4(80))
        assertNull(RatingScale.fromMp4(0))
        assertNull(RatingScale.fromMp4(101))
        assertEquals(3, RatingScale.fromMp4(50))
        (1..5).forEach { assertEquals(it, RatingScale.fromMp4(RatingScale.toMp4(it))) }
    }

    @Test
    fun marksRoundTripAndIgnoreGarbage() {
        assertEquals(mapOf("/m/a.mp3" to 5), RatingMarks.decode(RatingMarks.encode(mapOf("/m/a.mp3" to 5))))
        assertTrue(RatingMarks.decode(setOf("x", "/a\t9", "/b\tzz", "/c\t0")).isEmpty())
    }

    @Test
    fun remapFollowsMoves() {
        val moved = RatingMarks.remap(RatingMarks.encode(mapOf("/m/a.mp3" to 4)), mapOf("/m/a.mp3" to "/m/b.mp3"))
        assertEquals(mapOf("/m/b.mp3" to 4), RatingMarks.decode(moved))
    }

    @Test
    fun favoritesOrderFiveThenFourAlphabetic() {
        fun t(name: String) = Track(File("/m/$name.mp3"), name, null, 1000, 0)
        val b = t("B"); val a = t("a"); val c = t("C"); val d = t("D")
        val ratings = mapOf(b.file.path to 5, a.file.path to 4, c.file.path to 5, d.file.path to 3)
        assertEquals(listOf(b, c, a), Favorites.of(listOf(d, c, a, b), ratings))
    }
}
