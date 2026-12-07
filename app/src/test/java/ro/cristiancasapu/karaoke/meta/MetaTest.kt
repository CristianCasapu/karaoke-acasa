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

    private fun song(name: String = "Holograf - Ochii tai.mp3") = tmp.newFolder().resolve(name).apply { writeText("AUDIO") }

    @Test
    fun storeKeepsInfoAcrossRestartsAndFollowsMovedSongs() {
        val f = File(tmp.root, "meta.json")
        val a = MetaStore(f)
        a.put("/m/a.mp3", SongInfo(title = "Ochii tăi", artist = "Holograf", album = "Undeva departe", year = 1996))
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
        server.enqueue(MockResponse().setBody("""{"title":"Ochii tăi","artist":"Holograf","album":"Undeva departe","year":null,"cover_url":null,"source":"ytmusic","nou":1}"""))
        val r = api.fetch("Holograf", "Ochii tai", 232.0) as MetaResult.Found
        assertEquals("Undeva departe", r.meta.album)
        val req = server.takeRequest()
        assertEquals("/api/v1/meta", req.requestUrl!!.encodedPath)
        assertEquals("Holograf", req.requestUrl!!.queryParameter("artist"))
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
        val found = MetaResult.Found(ApiMeta("Ochii tăi", "Holograf", "Undeva departe", 1996, "$base/c.jpg", "ytmusic"))
        val info = repo(store, found).ensure(Track(audio, "Ochii tai", "Holograf", 232_000, 0, tagged = false), TitleGuess("Holograf", "Ochii tai"))!!
        assertEquals("Ochii tăi" to "Holograf", info.title to info.artist)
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
        val audio = song("Ochii.mp3")
        Covers.of(audio).writeText("JPEG")
        val dest = tmp.newFolder("Pop")
        val moved = (FileOps.move(listOf(audio), dest) as MoveResult.Done).moved.single()
        assertEquals("JPEG", Covers.of(moved).readText())
        val renamed = (FileOps.rename(moved, "Ochii tai") as ro.cristiancasapu.karaoke.library.FileOpResult.Ok).file
        assertEquals("JPEG", Covers.of(renamed).readText())
        assertFalse(Covers.of(moved).exists())
    }

    @Test
    fun aSwappedNameIsTriedThenTheAiReading() = runTest {
        val audio = song("Ploaia - Cargo.mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        val asked = mutableListOf<Pair<String?, String>>()
        val repo = MetaRepository(store, { a, t, _ ->
            asked += a to t
            if (a == "Cargo") MetaResult.Found(ApiMeta("Ploaia", "Cargo", "Spiritus Sancti", 1995, null, "itunes")) else MetaResult.NotFound
        }, { _, _ -> false })
        val info = repo.ensure(Track(audio, "Ploaia - Cargo", null, 1, 0), TitleGuess("Ploaia", "Cargo"))!!
        assertEquals(listOf<Pair<String?, String>>("Ploaia" to "Cargo", "Cargo" to "Ploaia"), asked)
        assertEquals("Spiritus Sancti", info.album)
    }

    @Test
    fun whenNothingIsFoundTheAiReadingStillNamesTheSong() = runTest {
        val audio = song("Fadubibi Vepuvisi Sazi ca la Volorafi (Backing Track).mp3")
        val store = MetaStore(File(tmp.root, "meta.json"))
        val asked = mutableListOf<String>()
        val repo = MetaRepository(store, { _, t, _ -> asked += t; MetaResult.NotFound }, { _, _ -> false })
        val track = Track(audio, "Fadubibi Vepuvisi Sazi ca la Volorafi", null, 1, 0)
        val info = repo.ensure(track, TitleGuess(null, "Fadubibi Vepuvisi Sazi ca la Volorafi")) {
            TitleGuess("Fadubibi Vepuvisi", "Sazi ca la Volorafi")
        }!!
        assertEquals(listOf("Fadubibi Vepuvisi Sazi ca la Volorafi", "Sazi ca la Volorafi"), asked)
        assertEquals("Sazi ca la Volorafi" to "Constantin Enceanu", info.title to info.artist)
        assertTrue(info.checked)
        assertEquals("Sazi ca la Volorafi", track.with(info).title)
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
        val found = MetaResult.Found(ApiMeta("Ochii tăi", "Holograf", "Undeva departe", 1996, null, "itunes"))
        val info = repo(store, found).ensure(Track(audio, "Ochii tai", "Holograf", 1, 0, tagged = true), TitleGuess("Holograf", "Ochii tai"))!!
        assertEquals("Ochii tăi" to "Holograf", info.title to info.artist)
        assertEquals(Origin.PROVIDER, info.origin)
        assertEquals("Ochii tăi", Track(audio, "Ochii tai", "Holograf", 1, 0, tagged = true).with(info).title)
    }

    @Test
    fun anAiReadingNeverRenamesATaggedSong() {
        val t = Track(File("/x.mp3"), "Ochii tăi", "Holograf", 1, 0, tagged = true)
        assertEquals("Ochii tăi", t.with(SongInfo(title = "Alt", artist = "Altul", origin = Origin.AI)).title)
    }
}
