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
}
