package ro.cristiancasapu.karaoke.meta

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ro.cristiancasapu.karaoke.library.FileOps
import ro.cristiancasapu.karaoke.library.MoveResult
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.library.tags.Tags
import ro.cristiancasapu.karaoke.lyrics.TitleGuess
import java.io.File

class MetaTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = MockWebServer().apply { start() }
    private val base = server.url("/").toString().trimEnd('/')
    private val api = MetaApi(base, "tok", OkHttpClient())

    @After fun stop() = server.shutdown()

    private fun song(name: String = "Orizont - Norii tai.mp3") = tmp.newFolder().resolve(name).apply { writeText("AUDIO") }

    @Test
    fun storeKeepsInfoAcrossRestartsAndFollowsMovedSongs() {
        val f = File(tmp.root, "meta.json")
        val a = MetaStore(f)
        a.put("/m/a.mp3", SongInfo(title = "Norii tăi", artist = "Orizont", album = "Undeva departe", year = 1996))
        a.put("/m/b.mp3", SongInfo(checked = true))
        val b = MetaStore(f)
        assertEquals("Undeva departe", b.get("/m/a.mp3")!!.album)
        assertTrue(b.get("/m/b.mp3")!!.checked)
        b.remap(mapOf("/m/a.mp3" to "/m/Pop/a.mp3"))
        val c = MetaStore(f)
        assertNull(c.get("/m/a.mp3"))
        assertEquals(1996, c.get("/m/Pop/a.mp3")!!.year)
        assertFalse(File(tmp.root, ".meta.json.tmp").exists())
    }

    @Test
    fun aBrokenStoreFileStartsEmpty() {
        val f = File(tmp.root, "meta.json").apply { writeText("{nu e json") }
        assertNull(MetaStore(f).get("/m/a.mp3"))
    }

    @Test
    fun apiReadsTheAnswerAndSendsTheQuestion() = runTest {
        server.enqueue(MockResponse().setBody("""{"title":"Norii tăi","artist":"Orizont","album":"Undeva departe","year":null,"cover_url":null,"source":"ytmusic","nou":1}"""))
        val r = api.fetch("Orizont", "Norii tai", 232.0) as MetaResult.Found
        assertEquals("Undeva departe", r.meta.album)
        val req = server.takeRequest()
        assertEquals("/api/v1/meta", req.requestUrl!!.encodedPath)
        assertEquals("Orizont", req.requestUrl!!.queryParameter("artist"))
        assertEquals("Bearer tok", req.getHeader("Authorization"))
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"error":{"code":"META_NOT_FOUND","message":"x"}}"""))
        assertEquals(MetaResult.NotFound, api.fetch(null, "Nimic", null))
        val down = MockWebServer().apply { start() }
        val url = down.url("/").toString().trimEnd('/')
        down.shutdown()
        assertEquals(MetaResult.Offline, MetaApi(url, "tok", OkHttpClient()).fetch(null, "x", null))
    }

    private fun repo(store: MetaStore, result: MetaResult) =
        MetaRepository(store, { _, _, _ -> result }, { url, to -> if (url == "$base/c.jpg") to.writeText("JPEG").let { true } else false })

    @Test
    fun anUntaggedSongGetsTitleArtistAlbumAndCover() = runTest {
        val audio = song()
        val store = MetaStore(File(tmp.root, "meta.json"))
        val found = MetaResult.Found(ApiMeta("Norii tăi", "Orizont", "Undeva departe", 1996, "$base/c.jpg", "ytmusic"))
        val info = repo(store, found).ensure(Track(audio, "Norii tai", "Orizont", 232_000, 0, tagged = false), TitleGuess("Orizont", "Norii tai"))!!
        assertEquals("Norii tăi" to "Orizont", info.title to info.artist)
        assertEquals("Undeva departe", info.album)
        assertEquals("JPEG", Covers.of(audio).readText())
        assertTrue(Covers.of(audio).name.startsWith("."))
        assertEquals(info, store.get(audio.path))
    }

    @Test
    fun notFoundIsRememberedButOfflineIsAskedAgain() = runTest {
        val audio = song()
        val store = MetaStore(File(tmp.root, "meta.json"))
        var calls = 0
        val offline = MetaRepository(store, { _, _, _ -> calls++; MetaResult.Offline }, { _, _ -> false })
        assertNull(offline.ensure(Track(audio, "x", null, 1, 0), TitleGuess(null, "x")))
        assertNull(store.get(audio.path))
        val none = MetaRepository(store, { _, _, _ -> calls++; MetaResult.NotFound }, { _, _ -> false })
        none.ensure(Track(audio, "x", null, 1, 0), TitleGuess(null, "x"))
        none.ensure(Track(audio, "x", null, 1, 0), TitleGuess(null, "x"))
        assertEquals(2, calls)
        assertTrue(store.get(audio.path)!!.checked)
    }

    @Test
    fun theCoverMovesAndIsRenamedWithItsSong() {
        val audio = song("Stejarul.mp3")
        Covers.of(audio).writeText("JPEG")
        val dest = tmp.newFolder("Pop")
        val moved = (FileOps.move(listOf(audio), dest) as MoveResult.Done).moved.single()
        assertEquals("JPEG", Covers.of(moved).readText())
        val renamed = (FileOps.rename(moved, "Norii tai") as ro.cristiancasapu.karaoke.library.FileOpResult.Ok).file
        assertEquals("JPEG", Covers.of(renamed).readText())
        assertFalse(Covers.of(moved).exists())
    }

    @Test
    fun aSwappedNameIsTriedThenTheAiReading() = runTest {
        val audio = song("Zefirul - Lumenar.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        val asked = mutableListOf<Pair<String?, String>>()
        val repo = MetaRepository(store, { a, t, _ ->
            asked += a to t
            if (a == "Lumenar") MetaResult.Found(ApiMeta("Zefirul", "Lumenar", "Spiritus Sancti", 1995, null, "itunes")) else MetaResult.NotFound
        }, { _, _ -> false })
        val info = repo.ensure(Track(audio, "Zefirul - Lumenar", null, 1, 0), TitleGuess("Zefirul", "Lumenar"))!!
        assertEquals(listOf<Pair<String?, String>>("Zefirul" to "Lumenar", "Lumenar" to "Zefirul"), asked)
        assertEquals("Spiritus Sancti", info.album)
    }

    @Test
    fun whenNothingIsFoundTheAiReadingStillNamesTheSong() = runTest {
        val audio = song("Costel Vlăsceanu Hora din Vale (Backing Track).mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        val asked = mutableListOf<String>()
        val repo = MetaRepository(store, { _, t, _ -> asked += t; MetaResult.NotFound }, { _, _ -> false })
        val track = Track(audio, "Costel Vlăsceanu Hora din Vale", null, 1, 0)
        val info = repo.ensure(track, TitleGuess(null, "Costel Vlăsceanu Hora din Vale")) {
            TitleGuess("Costel Vlăsceanu", "Hora din Vale")
        }!!
        assertEquals(listOf("Costel Vlăsceanu Hora din Vale", "Hora din Vale"), asked)
        assertEquals("Hora din Vale" to "Costel Vlăsceanu", info.title to info.artist)
        assertTrue(info.checked)
        assertEquals("Hora din Vale", track.with(info).title)
    }

    @Test
    fun oldEntriesGetAnOriginOnRead() {
        val f = File(tmp.root, "old.json")
        f.writeText("""{"/a.mp3":{"title":"T","artist":"A","album":"Al","year":1995},"/b.mp3":{"title":"T","artist":"A","checked":true},"/c.mp3":{"checked":true}}""")
        val s = MetaStore(f)
        assertEquals(Origin.PROVIDER, s.get("/a.mp3")!!.effectiveOrigin)
        assertEquals(Origin.AI, s.get("/b.mp3")!!.effectiveOrigin)
        assertEquals(Origin.NONE, s.get("/c.mp3")!!.effectiveOrigin)
    }

    @Test
    fun providerTitleAndArtistAreKeptEvenForATaggedSong() = runTest {
        val audio = song()
        val store = MetaStore(File(tmp.root, "meta.json"))
        val found = MetaResult.Found(ApiMeta("Norii tăi", "Orizont", "Undeva departe", 1996, null, "itunes"))
        val info = repo(store, found).ensure(Track(audio, "Norii tai", "Orizont", 1, 0, tagged = true), TitleGuess("Orizont", "Norii tai"))!!
        assertEquals("Norii tăi" to "Orizont", info.title to info.artist)
        assertEquals(Origin.PROVIDER, info.origin)
        assertEquals("Norii tăi", Track(audio, "Norii tai", "Orizont", 1, 0, tagged = true).with(info).title)
    }

    /** #47, owner's order (2026-12-06): app, tags, file name, guessing, AI last: the AI fills only what the name lacks. */
    @Test
    fun anAiReadingNeverOverridesAnArtistTheFileNameGave() {
        val t = Track(File("/Orizont - Norii tai.mp3"), "Norii tai", "Orizont", 1, 0)
        assertEquals("Norii tai" to "Orizont", t.with(SongInfo(title = "Alt", artist = "Altul", origin = Origin.AI)).let { it.title to it.artist })
    }

    /** #49: after "Caută manual", the album, year and cover are asked again with the names the owner typed. */
    @Test
    fun theOwnersNamesBringTheAlbumYearAndCover() = runTest {
        val audio = song("Piesa 7.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        store.put(audio.path, SongInfo(checked = true, origin = Origin.NONE))
        val asked = mutableListOf<Pair<String?, String>>()
        val repo = MetaRepository(store, { a, t, _ -> asked += a to t; MetaResult.Found(ApiMeta("Norii Tăi", "ORIZONT", "Undeva departe", 1996, "$base/c.jpg", "itunes")) },
            { url, to -> if (url == "$base/c.jpg") to.writeText("JPEG").let { true } else false })
        val info = repo.details(Track(audio, "Piesa 7", null, 232_000, 0), TitleGuess("Orizont", "Norii tăi"))!!
        assertEquals(listOf<Pair<String?, String>>("Orizont" to "Norii tăi"), asked)
        assertEquals("Norii tăi" to "Orizont", info.title to info.artist)
        assertEquals(Origin.OWNER, info.origin)
        assertEquals("Undeva departe" to 1996, info.album to info.year)
        assertEquals("JPEG", Covers.of(audio).readText())
        assertEquals(info, store.get(audio.path))
    }

    @Test
    fun theOwnersNamesStayWhenNothingIsFound() = runTest {
        val audio = song("Piesa 7.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        val repo = MetaRepository(store, { _, _, _ -> MetaResult.NotFound }, { _, _ -> false })
        assertNull(repo.details(Track(audio, "Piesa 7", null, 1, 0), TitleGuess("Orizont", "Norii tăi")))
    }

    @Test
    fun anAiReadingNeverRenamesATaggedSong() {
        val t = Track(File("/x.mp3"), "Norii tăi", "Orizont", 1, 0, tagged = true)
        assertEquals("Norii tăi", t.with(SongInfo(title = "Alt", artist = "Altul", origin = Origin.AI)).title)
    }

    // ---- #54: credits ----

    private fun el(s: String) = kotlinx.serialization.json.Json.parseToJsonElement(s)
    private fun withCredits(source: String?, lyricist: String = """["Ion Pop"]""", title: String = "Norii tăi") = ApiMeta(
        title, "Orizont", "Undeva departe", 1996, null, "ytmusic",
        composer = el("""["Ana Pop"]"""), lyricist = el(lyricist), original_artist = el("\"Primii\""),
        credits_source = source?.let { el("\"$it\"") },
    )
    private val track get() = Track(song(), "Norii tai", "Orizont", 232_000, 0, tagged = false)
    private val guess = TitleGuess("Orizont", "Norii tai")

    @Test
    fun apiReadsCreditsAndSurvivesOddOnes() = runTest {
        server.enqueue(MockResponse().setBody("""{"title":"T","artist":"A","album":null,"year":null,"cover_url":null,"source":"ytmusic","composer":["C"],"lyricist":["L"],"original_artist":null,"credits_source":"musicbrainz"}"""))
        val ok = (api.fetch("A", "T", null) as MetaResult.Found).meta
        assertEquals(Credits(listOf("L"), listOf("C"), source = "musicbrainz"), CreditRules.ofMeta(ok))
        server.enqueue(MockResponse().setBody("""{"title":"T","artist":"A","source":"ytmusic","composer":"C","lyricist":7,"original_artist":["x"],"credits_source":{}}"""))
        val odd = (api.fetch("A", "T", null) as MetaResult.Found).meta
        assertEquals("T", odd.title)
        assertEquals(Credits(), CreditRules.ofMeta(odd))
    }

    @Test
    fun aFirstAnswerBringsCredits() = runTest {
        val t = track
        val store = MetaStore(File(tmp.root, "meta.json"))
        val info = repo(store, MetaResult.Found(withCredits("musicbrainz"))).ensure(t, guess)!!
        assertEquals(listOf("Ion Pop") to "musicbrainz", info.lyricist to info.lyricistSource)
        assertEquals(listOf("Ana Pop") to "musicbrainz", info.composer to info.composerSource)
        assertEquals("Primii", info.originalArtist)
        assertEquals(2, info.creditsAsked)
        assertEquals(info, MetaStore(File(tmp.root, "meta.json")).get(t.file.path))
    }

    @Test
    fun aKnownSongIsAskedOnceForCredits() = runTest {
        val t = track
        val store = MetaStore(File(tmp.root, "meta.json"))
        // what 0.8.0 stored: the owner's names, an album, no credits
        store.put(t.file.path, SongInfo(title = "Al meu", artist = "Eu", album = "Vechi", year = 1990, origin = Origin.OWNER, checked = true))
        val asked = mutableListOf<Pair<String?, String>>()
        val r = MetaRepository(store, { a, ti, _ -> asked += a to ti; MetaResult.Found(withCredits("page", title = "Al meu")) }, { _, _ -> false })
        val info = r.ensure(t, guess)!!
        assertEquals(listOf("Eu" to "Al meu"), asked)
        assertEquals("Al meu" to "Eu", info.title to info.artist)
        assertEquals("Vechi" to 1990, info.album to info.year)
        assertEquals(Origin.OWNER, info.origin)
        assertEquals(listOf("Ion Pop"), info.lyricist)
        r.ensure(t, guess)
        assertEquals(1, asked.size)
    }

    @Test
    fun anAnswerWithNoneIsAskedOnceMore() = runTest {
        val t = track
        val store = MetaStore(File(tmp.root, "meta.json"))
        var calls = 0
        val none = MetaRepository(store, { _, _, _ -> calls++; MetaResult.Found(withCredits("none", "[]").copy(composer = el("[]"))) }, { _, _ -> false })
        assertEquals(1, none.ensure(t, guess)!!.creditsAsked)
        assertEquals(2, none.ensure(t, guess)!!.creditsAsked)
        none.ensure(t, guess)
        assertEquals(2, calls)
    }

    @Test
    fun notAskedAgainAfterNotFound() = runTest {
        val t = track
        val store = MetaStore(File(tmp.root, "meta.json"))
        store.put(t.file.path, SongInfo(album = "Vechi", origin = Origin.PROVIDER))
        var calls = 0
        val r = MetaRepository(store, { _, _, _ -> calls++; MetaResult.NotFound }, { _, _ -> false })
        assertEquals("Vechi", r.ensure(t, guess)!!.album)
        r.ensure(t, guess)
        assertEquals(1, calls)
    }

    @Test
    fun offlineLeavesTheSongAsItWas() = runTest {
        val t = track
        val store = MetaStore(File(tmp.root, "meta.json"))
        val had = SongInfo(album = "Vechi", origin = Origin.PROVIDER)
        store.put(t.file.path, had)
        var calls = 0
        val r = MetaRepository(store, { _, _, _ -> calls++; MetaResult.Offline }, { _, _ -> false })
        assertEquals(had, r.ensure(t, guess))
        assertEquals(had, store.get(t.file.path))
        r.ensure(t, guess)
        assertEquals(2, calls) // asked again next time
    }

    @Test
    fun anAiCreditIsKeptAsAGuess() = runTest {
        val t = track
        val store = MetaStore(File(tmp.root, "meta.json"))
        val info = repo(store, MetaResult.Found(withCredits("ai"))).ensure(t, guess)!!
        assertEquals("ai", info.lyricistSource)
        assertEquals(2, info.creditsAsked)
        assertNull(CreditRules.lyricistParam(null, info))
    }

    @Test
    fun anOldStoreFileStillLoads() {
        val f = File(tmp.root, "old.json")
        f.writeText("""{"/a.mp3":{"title":"T","artist":"A","album":"Al","year":1995,"origin":"PROVIDER"}}""")
        val info = MetaStore(f).get("/a.mp3")!!
        assertEquals(emptyList<String>(), info.lyricist)
        assertEquals(0, info.creditsAsked)
        assertTrue(CreditRules.needsAsking(info))
    }

    @Test
    fun theOwnersNamesBringTheCreditsToo() = runTest {
        val t = track
        val store = MetaStore(File(tmp.root, "meta.json"))
        val info = repo(store, MetaResult.Found(withCredits("musicbrainz"))).details(t, TitleGuess("Eu", "Al meu"))!!
        assertEquals("Al meu" to "Eu", info.title to info.artist)
        assertEquals(listOf("Ion Pop") to "musicbrainz", info.lyricist to info.lyricistSource)
        assertEquals(2, info.creditsAsked)
    }

    // ---- owner, 2026-12-08: only an answer about the same title names the song and reaches its file

    private fun other(title: String = "100 de zile") = ApiMeta(
        title, "Altcineva", "Alt album", 2019, "$base/c.jpg", "itunes",
        lyricist = el("""["Alt Textier"]"""), credits_source = el("\"page\""),
    )

    @Test
    fun anAnswerAboutAnotherTitleNamesNothingAndStaysOutOfTheFile() = runTest {
        val audio = song("Orizont - 20 de zile.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        val t = Track(audio, "20 de zile", "Orizont", 232_000, 0, tagged = true)
        val info = repo(store, MetaResult.Found(other())).ensure(t, TitleGuess("Orizont", "20 de zile"))!!
        assertEquals(listOf(null, null), listOf(info.title, info.artist))
        assertTrue(info.otherTitle)
        // shown in "Detalii"...
        assertEquals("Alt album" to 2019, info.album to info.year)
        assertEquals(listOf("Alt Textier"), info.lyricist)
        // ...but never written, never sent, never the song's name or cover
        assertNull(CreditRules.wantedTags(info))
        assertNull(CreditRules.lyricistParam(null, info))
        assertEquals("20 de zile" to "Orizont", t.with(info).let { it.title to it.artist })
        assertFalse(Covers.of(audio).exists())
        assertEquals(info, store.get(audio.path))
        assertFalse(CreditRules.needsAsking(info))
    }

    @Test
    fun theSameTitleWrittenAnotherWayIsTheSong() = runTest {
        val audio = song("Orizont - Norii tai.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        val m = ApiMeta("Norii tăi (Live)", "Orizont", "Undeva departe", 1996, null, "itunes")
        val info = repo(store, MetaResult.Found(m)).ensure(Track(audio, "Norii tai", "Orizont", 1, 0, tagged = true), TitleGuess("Orizont", "Norii tai"))!!
        assertFalse(info.otherTitle)
        // the song's own writing, with the diacritics the server knows; "(Live)" is not its name
        assertEquals("Norii tăi", info.title)
        assertEquals("Undeva departe", CreditRules.wantedTags(info)!!.album)
    }

    @Test
    fun afterAnotherTitleTheOtherReadingsAreStillTried() = runTest {
        val audio = song("Zefirul - Lumenar.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        val repo = MetaRepository(store, { a, _, _ ->
            if (a == "Lumenar") MetaResult.Found(ApiMeta("Zefirul", "Lumenar", "Spiritus Sancti", 1995, null, "itunes")) else MetaResult.Found(other())
        }, { _, _ -> false })
        val info = repo.ensure(Track(audio, "Zefirul - Lumenar", null, 1, 0), TitleGuess("Zefirul", "Lumenar"))!!
        assertEquals("Zefirul" to "Lumenar", info.title to info.artist)
        assertFalse(info.otherTitle)
        assertEquals("Spiritus Sancti", info.album)
    }

    @Test
    fun withAnotherTitleAnUntaggedSongKeepsTheAiReading() = runTest {
        val audio = song("a1b2c3.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        val repo = MetaRepository(store, { _, _, _ -> MetaResult.Found(other()) }, { _, _ -> false })
        val info = repo.ensure(Track(audio, "a1b2c3", null, 1, 0), TitleGuess(null, "a1b2c3")) { TitleGuess("Orizont", "20 de zile") }!!
        assertEquals("20 de zile" to "Orizont", info.title to info.artist)
        assertEquals(Origin.AI, info.origin)
        assertTrue(info.otherTitle)
        assertNull(CreditRules.wantedTags(info))
    }

    @Test
    fun aQuestionForCreditsAnsweredAboutAnotherTitleAddsNothing() = runTest {
        val t = track
        val store = MetaStore(File(tmp.root, "meta.json"))
        val before = SongInfo(title = "Al meu", artist = "Eu", album = "Vechi", year = 1990, origin = Origin.OWNER, checked = true)
        store.put(t.file.path, before)
        val info = MetaRepository(store, { _, _, _ -> MetaResult.Found(other()) }, { _, _ -> false }).ensure(t, guess)!!
        assertEquals(before.copy(creditsAsked = 2, titleChecked = true), info)
        assertEquals("Vechi", CreditRules.wantedTags(info)!!.album)
    }

    @Test
    fun anOlderEntryNamedByTheServerIsAskedAgainWithTheSongsOwnNames() = runTest {
        val audio = song("Orizont - 20 de zile.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        // what an older version stored: the server's title, which was another song's
        store.put(audio.path, SongInfo(title = "100 de zile", artist = "Altcineva", album = "Alt album", year = 2019, origin = Origin.PROVIDER))
        val asked = mutableListOf<Pair<String?, String>>()
        val right = ApiMeta("20 de zile", "Orizont", "Zile", 2001, null, "itunes", lyricist = el("""["Ion Pop"]"""), credits_source = el("\"page\""))
        val repo = MetaRepository(store, { a, ti, _ -> asked += a to ti; if (ti == "20 de zile") MetaResult.Found(right) else MetaResult.Found(other()) }, { _, _ -> false })
        val shown = Track(audio, "100 de zile", "Altcineva", 1, 0, tagged = true)
        val info = repo.ensure(shown, TitleGuess("Altcineva", "100 de zile"), own = { TitleGuess("Orizont", "20 de zile") })!!
        assertEquals(listOf<Pair<String?, String>>("Orizont" to "20 de zile"), asked)
        assertEquals("20 de zile" to "Orizont", info.title to info.artist)
        assertEquals("Zile" to 2001, info.album to info.year)
        assertEquals(listOf("Ion Pop"), info.lyricist)
        assertTrue(info.titleChecked)
    }

    @Test
    fun anOlderEntryWithTheSongsOwnTitleIsOnlyAskedForCredits() = runTest {
        val audio = song("Orizont - Norii tai.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        store.put(audio.path, SongInfo(title = "Norii tăi", artist = "Orizont", album = "Undeva departe", year = 1996, origin = Origin.PROVIDER))
        val asked = mutableListOf<Pair<String?, String>>()
        val repo = MetaRepository(store, { a, ti, _ -> asked += a to ti; MetaResult.Found(withCredits("page")) }, { _, _ -> false })
        // the file has no tags: its name is what it has
        val info = repo.ensure(Track(audio, "Norii tăi", "Orizont", 1, 0), TitleGuess("Orizont", "Norii tăi"), own = { TitleGuess("Orizont", "Norii tai") })!!
        assertEquals(listOf<Pair<String?, String>>("Orizont" to "Norii tăi"), asked)
        assertEquals("Undeva departe", info.album)
        assertEquals(listOf("Ion Pop"), info.lyricist)
    }

    @Test
    fun theOwnersNamesAnsweredAboutAnotherTitleStayOutOfTheFile() = runTest {
        val audio = song("Orizont - 20 de zile.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        val t = Track(audio, "20 de zile", "Orizont", 1, 0, tagged = true)
        val info = repo(store, MetaResult.Found(other())).details(t, TitleGuess("Orizont", "20 de zile"))!!
        assertEquals("20 de zile" to "Orizont", info.title to info.artist)
        assertEquals(Origin.OWNER, info.origin)
        assertTrue(info.otherTitle)
        assertEquals("Alt album", info.album)
        assertNull(CreditRules.wantedTags(info))
        assertFalse(Covers.of(audio).exists())
    }

    @Test
    fun aRightAnswerReplacesWhatAnotherTitleBrought() = runTest {
        val audio = song("Orizont - 20 de zile.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        val t = Track(audio, "20 de zile", "Orizont", 1, 0, tagged = true)
        repo(store, MetaResult.Found(other())).ensure(t, TitleGuess("Orizont", "20 de zile"))
        val right = ApiMeta("20 de zile", "Orizont", null, 2001, null, "itunes")
        val info = repo(store, MetaResult.Found(right)).details(t, TitleGuess("Orizont", "20 de zile"))!!
        assertFalse(info.otherTitle)
        assertEquals(listOf(null, 2001), listOf(info.album, info.year))
        assertEquals(emptyList<String>(), info.lyricist)
        assertEquals(listOf(null, 2001, null, null), CreditRules.wantedTags(info)!!.let { listOf(it.album, it.year, it.lyricist, it.composer) })
    }

    @Test
    fun newNamesFromTheOwnerDropWhatAnotherTitleBrought() {
        val borrowed = SongInfo(album = "Alt album", year = 2019, lyricist = listOf("Alt Textier"), lyricistSource = "page", otherTitle = true, origin = Origin.AI, title = "Ceva", artist = "Cineva", creditsAsked = 2)
        val owned = borrowed.ownedBy("Orizont", "20 de zile")
        assertEquals(SongInfo(title = "20 de zile", artist = "Orizont", origin = Origin.OWNER, checked = true), owned)
    }

    @Test
    fun theServersCapitalsDoNotRenameTheSong() = runTest {
        val audio = song("Orizont - 20 de zile.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        val m = ApiMeta("20 De Zile", "Orizont", "Zile", 2001, null, "itunes")
        val t = Track(audio, "20 de zile", "Orizont", 1, 0, tagged = false)
        val info = repo(store, MetaResult.Found(m)).ensure(t, TitleGuess("Orizont", "20 de zile"))!!
        assertEquals("20 de zile", info.title)
        assertEquals("20 de zile", t.with(info).title)
    }

    @Test
    fun theSongsOwnArtistIsNotReplacedByTheServers() = runTest {
        val audio = song("Dinu Calan - Norii tai.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        val m = ApiMeta("Norii tăi", "Dinu Calin", "Undeva", 1996, null, "itunes")
        val info = repo(store, MetaResult.Found(m)).ensure(Track(audio, "Norii tai", "Dinu Calan", 1, 0), TitleGuess("Dinu Calan", "Norii tai"))!!
        assertEquals("Norii tăi" to "Dinu Calan", info.title to info.artist)
        val alone = song("Norii tai.mp3")
        val named = repo(store, MetaResult.Found(m)).ensure(Track(alone, "Norii tai", null, 1, 0), TitleGuess(null, "Norii tai"))!!
        assertEquals("Dinu Calin", named.artist)
    }

    @Test
    fun anOlderEntryIsRewrittenAsTheSongWritesIt() = runTest {
        val audio = song("Orizont - 20 de zile.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        store.put(audio.path, SongInfo(title = "20 De Zile", artist = "ORIZONT", album = "Zile", year = 2001, origin = Origin.PROVIDER))
        val repo = MetaRepository(store, { _, _, _ -> MetaResult.NotFound }, { _, _ -> false })
        val info = repo.ensure(Track(audio, "20 De Zile", "ORIZONT", 1, 0), TitleGuess("ORIZONT", "20 De Zile"), own = { TitleGuess("Orizont", "20 de zile") })!!
        assertEquals("20 de zile" to "Orizont", info.title to info.artist)
        assertEquals("Zile", info.album)
        assertEquals(info, store.get(audio.path))
    }
}
