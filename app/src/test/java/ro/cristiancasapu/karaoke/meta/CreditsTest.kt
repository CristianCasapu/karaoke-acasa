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

    // ---- into the file's tags (D-0008) and into "Detalii" (D-0010) ----

    @Test
    fun wantedTagsJoinTheSureNames() {
        val t = CreditRules.wantedTags(SongInfo(album = "Albumul verii", year = 1998, lyricist = listOf("A", "B"), lyricistSource = "page", composer = listOf("C"), composerSource = "musicbrainz"))!!
        assertEquals(listOf("A, B", "C", "Albumul verii", 1998), listOf(t.lyricist, t.composer, t.album, t.year))
        // Never the artist, the title or the cover: those are the cleanup's to write, with its journal.
        assertEquals(listOf(null, null, null), listOf(t.artist, t.title, t.cover))
    }

    @Test
    fun anAiLyricistIsNeverInTheWantedTags() {
        assertNull(CreditRules.wantedTags(ai))
        val t = CreditRules.wantedTags(ai.copy(composer = listOf("Sigur"), composerSource = "genius"))!!
        assertNull(t.lyricist)
        assertEquals("Sigur", t.composer)
    }

    @Test
    fun nothingSureMeansNothingWanted() {
        assertNull(CreditRules.wantedTags(SongInfo()))
        assertNull(CreditRules.wantedTags(SongInfo(lyricist = listOf("Fără sursă"), originalArtist = "Primul")))
    }

    /** An album that came with names the AI guessed is a guess too: it is not kept, so it never reaches the file. */
    @Test
    fun anAiAlbumIsNotKept() {
        val guessed = CreditRules.merge(SongInfo(), Credits(lyricist = listOf("Ghicit"), album = "Poate", year = 1990, source = "ai"))
        assertEquals(listOf(null, null), listOf(guessed.album, guessed.year))
        assertEquals(listOf("Ghicit"), guessed.lyricist)
        val sure = CreditRules.merge(SongInfo(), Credits(album = "Albumul verii", year = 1998, source = "genius"))
        assertEquals(listOf("Albumul verii", 1998), listOf(sure.album, sure.year))
    }

    private fun tags(lyricist: String? = null, composer: String? = null) = ro.cristiancasapu.karaoke.library.tags.Tags(null, null, null, null, null, lyricist = lyricist, composer = composer)

    @Test
    fun shownCreditsComeFromTheSongsInfo() {
        val s = CreditRules.shown(null, mb.copy(originalArtist = "Primul"))
        assertEquals(ShownCredits("Vechi", "Comp", "Primul", lyricistGuessed = false, composerGuessed = false), s)
    }

    @Test
    fun anAiCreditIsShownAsAGuess() {
        val s = CreditRules.shown(tags(), ai.copy(composer = listOf("Sigur"), composerSource = "page"))
        assertEquals(ShownCredits("Ghicit", "Sigur", null, lyricistGuessed = true, composerGuessed = false), s)
    }

    @Test
    fun theTagWinsAndIsNotAGuess() {
        val s = CreditRules.shown(tags(lyricist = "Din fișier"), ai)
        assertEquals(ShownCredits("Din fișier", null, null, lyricistGuessed = false, composerGuessed = false), s)
    }

    @Test
    fun aSongWithoutCreditsShowsNone() {
        assertEquals(ShownCredits(null, null, null, lyricistGuessed = false, composerGuessed = false), CreditRules.shown(null, null))
    }

    /**
     * A version found only by its title may be another song with the same name (ringtone-api 0.9.0, `match`): saved
     * by itself, its credits wait. They are kept when the server matched artist and title, or the owner chose it.
     */
    @Test
    fun creditsOfAnUnsureVersionWaitForTheOwnersChoice() {
        fun version(match: String?) = ro.cristiancasapu.karaoke.lyrics.ApiVersion(
            id = "1", lyrics = ApiLyrics(source = "genius", synced = false, text = "Un vers", lyricist = json("""["Ion Pădureanu"]"""), credits_source = json("\"genius\""), album = json("\"Albumul verii\"")),
            match = match?.let { json("\"$it\"") },
        )
        assertEquals(listOf("Ion Pădureanu"), CreditRules.ofVersion(version("artist_title"), chosen = false).lyricist)
        for (m in listOf("title_only", "canonical", "ai", null)) {
            assertEquals("match $m", Credits(), CreditRules.ofVersion(version(m), chosen = false))
            assertEquals("match $m", "Albumul verii", CreditRules.ofVersion(version(m), chosen = true).album)
        }
    }

    /**
     * Review finding 3: the owner says the song is another one ("Caută manual", "Caută informațiile"). What the app
     * believed about who wrote it belonged to the old names: it goes, and the server is asked again.
     */
    @Test
    fun aNewIdentityFromTheOwnerDropsTheOldCredits() {
        val before = mb.copy(artist = "Formația Veche", title = "Cântecul vechi", originalArtist = "Primul", album = "Albumul verii", creditsAsked = 2)
        val owned = before.ownedBy("Formația Veche", "Alt cântec")
        assertEquals(listOf(emptyList<String>(), null, emptyList<String>(), null, null), listOf(owned.lyricist, owned.lyricistSource, owned.composer, owned.composerSource, owned.originalArtist))
        assertEquals(0, owned.creditsAsked)
        assertEquals(Origin.OWNER, owned.origin)
    }

    @Test
    fun theSameNamesFromTheOwnerKeepTheCredits() {
        val before = mb.copy(artist = "Formația Veche", title = "Cântecul vechi", creditsAsked = 2)
        val owned = before.ownedBy(" formația veche ", "Cântecul Vechi")
        assertEquals(before.lyricist, owned.lyricist)
        assertEquals(before.composer, owned.composer)
        assertEquals(2, owned.creditsAsked)
        // Names said for the first time (the app had only read the file name) are not a change of song.
        val first = mb.copy(artist = null, title = null).ownedBy("Formația Veche", "Cântecul vechi")
        assertEquals(mb.lyricist, first.lyricist)
    }

    // ---- owner, 2026-12-08: only what is about the same title reaches the file

    private val borrowed = SongInfo(album = "Alt album", year = 2019, lyricist = listOf("Alt Textier"), lyricistSource = "page", composer = listOf("Alt Compozitor"), composerSource = "page", originalArtist = "Alții", otherTitle = true, creditsAsked = 2)

    @Test
    fun whatAnotherTitleBroughtIsShownAsAGuess() {
        val s = CreditRules.shown(null, borrowed)
        assertEquals("Alt Textier" to "Alt Compozitor", s.lyricist to s.composer)
        assertTrue(s.lyricistGuessed && s.composerGuessed)
    }

    @Test
    fun withoutBorrowedKeepsOnlyWhatIsTheSongs() {
        assertEquals(SongInfo(title = "Al meu", creditsAsked = 2), borrowed.copy(title = "Al meu").withoutBorrowed())
        assertEquals(mb, mb.withoutBorrowed())
    }

    @Test
    fun aSavedVersionsCreditsReplaceWhatAnotherTitleBrought() {
        val next = CreditRules.withVersion(borrowed, Credits(lyricist = listOf("Ion Pop"), album = "Albumul verii", source = "genius"))
        assertFalse(next.otherTitle)
        assertEquals("Albumul verii", next.album)
        assertNull(next.year)
        assertEquals(listOf("Ion Pop") to emptyList<String>(), next.lyricist to next.composer)
        assertEquals("Ion Pop", CreditRules.wantedTags(next)!!.lyricist)
        // a version that brings nothing changes nothing
        assertEquals(borrowed, CreditRules.withVersion(borrowed, Credits(source = "none")))
        assertEquals(mb.copy(album = "Albumul verii"), CreditRules.withVersion(mb, Credits(album = "Albumul verii", source = "page")))
    }

    @Test
    fun aVersionSavedByItselfBringsCreditsOnlyForTheTitleAsked() {
        fun version(title: String?) = ro.cristiancasapu.karaoke.lyrics.ApiVersion(
            id = "1", title = title,
            lyrics = ApiLyrics(source = "genius", synced = false, text = "Un vers", lyricist = json("""["Ion Pop"]"""), credits_source = json("\"genius\"")),
            match = json("\"artist_title\""),
        )
        assertEquals(listOf("Ion Pop"), CreditRules.ofVersion(version("20 de zile (Live)"), chosen = false, asked = "20 de zile").lyricist)
        assertEquals(Credits(), CreditRules.ofVersion(version("100 de zile"), chosen = false, asked = "20 de zile"))
        // the owner's own choice needs no such check; a version without a title is judged by its match alone
        assertEquals(listOf("Ion Pop"), CreditRules.ofVersion(version("100 de zile"), chosen = true, asked = "20 de zile").lyricist)
        assertEquals(listOf("Ion Pop"), CreditRules.ofVersion(version(null), chosen = false, asked = "20 de zile").lyricist)
    }
}
