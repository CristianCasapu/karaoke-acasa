package ro.cristiancasapu.karaoke.meta

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ro.cristiancasapu.karaoke.lyrics.ApiLyrics

class CreditsTest {
    private fun json(s: String) = Json.parseToJsonElement(s)

    @Test
    fun namesKeepFiveCleanStrings() {
        assertEquals(listOf("Ion Pop", "Ana Pop"), CreditRules.names(json("""[" Ion Pop ","","Ana Pop","   "]""")))
        assertEquals(5, CreditRules.names(json("""["a","b","c","d","e","f","g"]""")).size)
        assertEquals("n".repeat(100), CreditRules.names(json("[\"" + "n".repeat(300) + "\"]")).single())
        assertEquals(listOf("popular"), CreditRules.names(json("""["popular","popular"]""")))
    }

    @Test
    fun namesRefuseAnythingElse() {
        assertEquals(emptyList<String>(), CreditRules.names(null))
        assertEquals(emptyList<String>(), CreditRules.names(json("\"Ion Pop\"")))
        assertEquals(emptyList<String>(), CreditRules.names(json("""{"a":"b"}""")))
        assertEquals(listOf("Ion"), CreditRules.names(json("""[1,{"a":1},"Ion",null,["x"]]""")))
    }

    @Test
    fun yearOnlyAnIntegerInRange() {
        assertEquals(1999, CreditRules.year(json("1999")))
        assertNull(CreditRules.year(json("\"1999\"")))
        assertNull(CreditRules.year(json("999")))
        assertNull(CreditRules.year(json("2101")))
        assertNull(CreditRules.year(json("1999.5")))
        assertNull(CreditRules.year(json("null")))
        assertNull(CreditRules.year(null))
    }

    @Test
    fun onlyRealSourcesAreSure() {
        for (s in listOf("page", "genius", "musicbrainz")) assertTrue(s, CreditRules.sure(s))
        for (s in listOf(null, "ai", "none", "")) assertFalse("$s", CreditRules.sure(s))
    }

    @Test
    fun ofLyricsReadsTheVersionsCredits() {
        val a = ApiLyrics("genius", false, text = "x", lyricist = json("""["Ion Pop"]"""), composer = json("""["Ana Pop"]"""),
            credits_source = json("\"page\""), album = json("\" Drum \""), year = json("1999"))
        assertEquals(Credits(listOf("Ion Pop"), listOf("Ana Pop"), "Drum", 1999, "page"), CreditRules.ofLyrics(a))
        val odd = ApiLyrics("genius", false, text = "x", lyricist = json("\"Ion\""), credits_source = json("7"), album = json("[1]"), year = json("\"x\""))
        assertEquals(Credits(), CreditRules.ofLyrics(odd))
    }

    @Test
    fun albumAndYearOnlyFill() {
        val had = SongInfo(album = "Vechi", year = 1990)
        val merged = CreditRules.merge(had, Credits(album = "Nou", year = 2001, source = "page"))
        assertEquals("Vechi" to 1990, merged.album to merged.year)
        val empty = CreditRules.merge(SongInfo(), Credits(album = "Nou", year = 2001, source = "page"))
        assertEquals("Nou" to 2001, empty.album to empty.year)
    }

    private val mb = SongInfo(lyricist = listOf("Vechi"), lyricistSource = "musicbrainz", composer = listOf("Comp"), composerSource = "musicbrainz")
    private val ai = SongInfo(lyricist = listOf("Ghicit"), lyricistSource = "ai")

    @Test
    fun aPageCreditReplacesAMusicBrainzOne() {
        val m = CreditRules.merge(mb, Credits(lyricist = listOf("Din pagină"), source = "page"))
        assertEquals(listOf("Din pagină") to "page", m.lyricist to m.lyricistSource)
        // the composer the page did not name stays
        assertEquals(listOf("Comp") to "musicbrainz", m.composer to m.composerSource)
        val g = CreditRules.merge(mb, Credits(composer = listOf("G"), source = "genius"))
        assertEquals(listOf("G") to "genius", g.composer to g.composerSource)
    }

    @Test
    fun aMusicBrainzCreditDoesNotReplaceAnotherSureOne() {
        val page = SongInfo(lyricist = listOf("Din pagină"), lyricistSource = "page")
        assertEquals(page, CreditRules.merge(page, Credits(lyricist = listOf("Altul"), source = "musicbrainz")))
    }

    @Test
    fun aSureCreditReplacesAnAiGuess() {
        val m = CreditRules.merge(ai, Credits(lyricist = listOf("Sigur"), source = "musicbrainz"))
        assertEquals(listOf("Sigur") to "musicbrainz", m.lyricist to m.lyricistSource)
    }

    @Test
    fun anAiGuessNeverReplacesASureCredit() {
        assertEquals(mb, CreditRules.merge(mb, Credits(lyricist = listOf("Ghicit"), composer = listOf("Ghicit"), source = "ai")))
        // but it fills what is missing, marked as a guess
        val m = CreditRules.merge(SongInfo(), Credits(lyricist = listOf("Ghicit"), source = "ai"))
        assertEquals(listOf("Ghicit") to "ai", m.lyricist to m.lyricistSource)
    }

    @Test
    fun anEmptyListChangesNothing() {
        assertEquals(mb, CreditRules.merge(mb, Credits(source = "page")))
    }

    @Test
    fun theOriginalArtistOnlyFills() {
        assertEquals("Primul", CreditRules.merge(SongInfo(), Credits(originalArtist = "Primul")).originalArtist)
        assertEquals("Era", CreditRules.merge(SongInfo(originalArtist = "Era"), Credits(originalArtist = "Primul")).originalArtist)
    }

    @Test
    fun theTagComesFirstInTheRequest() {
        assertEquals("Din fișier", CreditRules.lyricistParam(" Din fișier ", mb))
        assertEquals("Vechi", CreditRules.lyricistParam(null, mb))
        assertEquals("Vechi", CreditRules.lyricistParam("  ", mb))
        assertEquals("A, B", CreditRules.lyricistParam(null, SongInfo(lyricist = listOf("A", "B"), lyricistSource = "page")))
        assertNull(CreditRules.lyricistParam(null, null))
        assertNull(CreditRules.lyricistParam(null, SongInfo()))
    }

    @Test
    fun anAiLyricistIsNotSent() {
        assertNull(CreditRules.lyricistParam(null, ai))
        assertNull(CreditRules.lyricistParam(null, SongInfo(lyricist = listOf("Fără sursă"))))
    }

    @Test
    fun theParamIsCutAt200() {
        val long = SongInfo(lyricist = List(5) { "n".repeat(100) }, lyricistSource = "page")
        assertEquals(200, CreditRules.lyricistParam(null, long)!!.length)
        assertEquals(200, CreditRules.lyricistParam("t".repeat(300), null)!!.length)
    }

    @Test
    fun askedOnceThenOnceMoreOnlyAfterNone() {
        assertTrue(CreditRules.needsAsking(SongInfo()))
        assertTrue(CreditRules.needsAsking(SongInfo(creditsAsked = 1)))
        assertFalse(CreditRules.needsAsking(SongInfo(creditsAsked = 1, lyricist = listOf("x"), lyricistSource = "ai")))
        assertFalse(CreditRules.needsAsking(SongInfo(creditsAsked = 2)))
        assertFalse(CreditRules.needsAsking(SongInfo(creditsAsked = 9)))
    }
}
