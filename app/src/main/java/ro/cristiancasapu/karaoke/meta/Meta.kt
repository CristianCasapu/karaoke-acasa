package ro.cristiancasapu.karaoke.meta

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.lyrics.AtomicText
import ro.cristiancasapu.karaoke.lyrics.Sidecar
import ro.cristiancasapu.karaoke.lyrics.TitleGuess
import java.io.File
import java.io.IOException

/**
 * What a song is missing, found at playback (owner, 2026-12-06): kept in the app, the audio file is never touched.
 * [title]/[artist] only for songs without tags; [checked] means "asked, nothing sure was found".
 */
@Serializable
data class SongInfo(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val year: Int? = null,
    val checked: Boolean = false,
    /** Where the artist and title came from; null in entries written before 2026-12-07 (see [effectiveOrigin]). */
    val origin: Origin? = null,
    /** #54: who wrote the lyrics and the music, each list with its source (see [CreditRules.sure]). */
    val lyricist: List<String> = emptyList(),
    val lyricistSource: String? = null,
    val composer: List<String> = emptyList(),
    val composerSource: String? = null,
    /** Who sang the song first, when it is someone else. */
    val originalArtist: String? = null,
    /** How many times /meta was asked for the credits (see [CreditRules.needsAsking]). */
    val creditsAsked: Int = 0,
    /**
     * Owner, 2026-12-08: the server answered about a song with another title. What it gave (album, year, credits)
     * is shown in "Detalii" only: never written into the file, and the song keeps its own names.
     */
    val otherTitle: Boolean = false,
    /** The names were compared with what was asked; false in entries older than that rule (see [MetaRepository.ensure]). */
    val titleChecked: Boolean = false,
) {
    val effectiveOrigin: Origin get() = origin ?: when {
        album != null || year != null -> Origin.PROVIDER
        title != null -> Origin.AI
        else -> Origin.NONE
    }

    /** The owner's choice or a provider's confirmed answer: first in the order of sources (owner, 2026-12-06). */
    val trusted: Boolean get() = effectiveOrigin == Origin.OWNER || effectiveOrigin == Origin.PROVIDER
}

/** OWNER: typed or chosen by the owner; PROVIDER: confirmed by /meta; AI: read by the AI, unconfirmed; NONE: nothing. */
@Serializable
enum class Origin { OWNER, PROVIDER, AI, NONE }

/** `GET /api/v1/meta` of ringtone-api (contract: ringtone-api/docs/API.md). */
@Suppress("PropertyName")
@Serializable
data class ApiMeta(
    val title: String,
    val artist: String? = null,
    val album: String? = null,
    val year: Int? = null,
    val cover_url: String? = null,
    val source: String,
    /** 0.7.3+: the credits, kept raw and read leniently by [CreditRules.ofMeta]. */
    val composer: JsonElement? = null,
    val lyricist: JsonElement? = null,
    val original_artist: JsonElement? = null,
    val credits_source: JsonElement? = null,
)

sealed interface MetaResult {
    data class Found(val meta: ApiMeta) : MetaResult
    data object NotFound : MetaResult
    data object Offline : MetaResult
    data class Error(val message: String) : MetaResult
}

fun interface MetaFetcher {
    suspend fun fetch(artist: String?, title: String, durationSec: Double?): MetaResult
}

/** Downloads [url] into [to]; false when it could not. */
fun interface CoverDownloader {
    suspend fun download(url: String, to: File): Boolean
}

private val json = Json { ignoreUnknownKeys = true }

class MetaApi(private val baseUrl: String, private val token: String, private val client: OkHttpClient) : MetaFetcher, CoverDownloader {
    override suspend fun fetch(artist: String?, title: String, durationSec: Double?): MetaResult = withContext(Dispatchers.IO) {
        val url = "$baseUrl/api/v1/meta".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("title", title.take(200))
            ?.apply { if (!artist.isNullOrBlank()) addQueryParameter("artist", artist.take(200)) }
            ?.apply { if (durationSec != null && durationSec > 0 && durationSec <= 3600) addQueryParameter("duration", durationSec.toString()) }
            ?.build() ?: return@withContext MetaResult.Error("adresă invalidă")
        try {
            // Cancellable (audit 2026-12-09): cut at its few seconds, the request really stops and the lyrics keep their minute.
            val r = with(ro.cristiancasapu.karaoke.lyrics.LyricsCalls) { client.newCall(Request.Builder().url(url).header("Authorization", "Bearer $token").build()).await() }
            when (r.first) {
                200 -> MetaResult.Found(json.decodeFromString<ApiMeta>(r.second))
                404 -> MetaResult.NotFound
                else -> MetaResult.Error("HTTP ${r.first}")
            }
        } catch (e: IOException) {
            MetaResult.Offline
        } catch (e: SerializationException) {
            MetaResult.Error("răspuns invalid")
        } catch (e: IllegalArgumentException) {
            MetaResult.Error("răspuns invalid")
        }
    }

    /** The cover is a public picture (YouTube Music / iTunes): no token is sent to it. */
    override suspend fun download(url: String, to: File): Boolean = withContext(Dispatchers.IO) {
        val u = url.toHttpUrlOrNull()?.takeIf { it.isHttps } ?: return@withContext false
        val tmp = File(to.parentFile, to.name + ".tmp")
        try {
            client.newCall(Request.Builder().url(u).build()).execute().use { r ->
                val body = r.body
                if (!r.isSuccessful || body == null || body.contentLength() > MAX_COVER) return@withContext false
                tmp.outputStream().use { out -> body.byteStream().copyTo(out) }
            }
            if (tmp.length() == 0L || tmp.length() > MAX_COVER) return@withContext false
            tmp.renameTo(to) || (to.delete() && tmp.renameTo(to))
        } catch (e: IOException) {
            false
        } finally {
            tmp.delete()
        }
    }

    private companion object { const val MAX_COVER = 5L * 1024 * 1024 }
}

/** The cover lives next to the song as a hidden file (".Song.jpg"), so it is not shown in the Gallery and follows the song. */
object Covers {
    fun of(audio: File) = File(audio.parentFile, ".${Sidecar.base(audio)}.jpg")
}

/** All [SongInfo], in one JSON file of the app (path -> info), written atomically. */
class MetaStore(private val file: File) {
    companion object {
        private val open = HashMap<String, MetaStore>()

        /** One instance per file in the process: the app and the cleanup work write the same map. */
        @Synchronized fun shared(file: File): MetaStore = open.getOrPut(file.absolutePath) { MetaStore(file) }
    }

    private val ser = MapSerializer(String.serializer(), SongInfo.serializer())
    private val map: MutableMap<String, SongInfo> = runCatching {
        if (file.isFile) json.decodeFromString(ser, file.readText()).toMutableMap() else mutableMapOf()
    }.getOrElse { mutableMapOf() }

    @Synchronized fun get(path: String): SongInfo? = map[path]
    @Synchronized fun all(): Map<String, SongInfo> = map.toMap()

    @Synchronized fun put(path: String, info: SongInfo) {
        map[path] = info
        save()
    }

    @Synchronized fun remove(vararg paths: String) {
        if (paths.count { map.remove(it) != null } > 0) save()
    }

    @Synchronized fun remap(moves: Map<String, String>) {
        val moved = moves.filterKeys { it in map }
        if (moved.isEmpty()) return
        for ((from, to) in moved) map.remove(from)?.let { map[to] = it }
        save()
    }

    private fun save() = AtomicText.write(file, json.encodeToString(ser, map))
}

/**
 * Asks the server once per song: a sure answer (or "nothing sure") is kept, a failure is asked again next time.
 *
 * Order (owner, 2026-12-06): the artist and title from the tags or the file name, the same two swapped (names are
 * sometimes "Titlu - Artist"), then the AI's reading of the file name ([aiGuess]). When nothing is found but the AI
 * read the name, a song without tags still gets that artist and title: better than the raw file name.
 */
class MetaRepository(private val store: MetaStore, private val fetcher: MetaFetcher, private val covers: CoverDownloader) {
    fun cached(path: String): SongInfo? = store.get(path)

    /**
     * [own]: the names the file itself has (its tags, else its name), read only when an entry older than the title
     * rule has to be checked: [guess] is made from the names on screen, which such an entry may have changed.
     */
    suspend fun ensure(track: Track, guess: TitleGuess, own: suspend () -> TitleGuess? = { null }, aiGuess: suspend () -> TitleGuess? = { null }): SongInfo? {
        var first = guess
        store.get(track.file.path)?.let { cached ->
            if (!CreditRules.needsAsking(cached)) return cached
            // An entry from before the title rule, named by the server: if that title is not one the file itself
            // has, it may be another song's. It is asked again as a new song, with the file's own names.
            val mine = if (cached.effectiveOrigin == Origin.PROVIDER && !cached.titleChecked && cached.title != null) own() else null
            val fromName = TitleGuess.from(null, null, track.file.name)
            if (mine == null) return credits(track, cached, guess)
            // The same title: the entry is rewritten as the song writes it (an older version kept the server's capitals).
            listOf(mine, fromName).firstOrNull { Titles.same(cached.title, it.title) }?.let { own ->
                return credits(track, cached.copy(title = Titles.spelling(own.title, cached.title!!), artist = Titles.artist(own.artist, cached.artist)), guess)
            }
            // "Titlu - Artist": the entry's title is what the file gives as the artist.
            if (listOfNotNull(mine.artist, fromName.artist).any { Titles.same(cached.title, it) }) return credits(track, cached, guess)
            first = mine
        }
        val duration = track.durationMs.takeIf { it > 0 }?.div(1000.0)
        val tries = buildList {
            add(first)
            if (!first.artist.isNullOrBlank()) add(TitleGuess(first.title, first.artist))
        }
        var failed = false
        // The first answer that was about another title: kept for "Detalii" when no reading finds the song itself.
        var other: ApiMeta? = null
        for (g in tries) {
            when (val r = fetcher.fetch(g.artist, g.title, duration)) {
                is MetaResult.Found -> if (Titles.same(r.meta.title, g.title)) return keep(track, found(track, r.meta, g)) else other = other ?: r.meta
                MetaResult.NotFound -> Unit
                else -> failed = true
            }
        }
        val ai = aiGuess()?.takeIf { it.title.isNotBlank() && it !in tries }
        if (ai != null) {
            when (val r = fetcher.fetch(ai.artist, ai.title, duration)) {
                is MetaResult.Found -> if (Titles.same(r.meta.title, ai.title)) return keep(track, found(track, r.meta, ai)) else other = other ?: r.meta
                MetaResult.NotFound -> Unit
                else -> failed = true
            }
        }
        if (failed && ai == null) return null // offline or a server error: ask again next time
        val read = ai.takeUnless { track.tagged }
        // Nothing matched, so there are no credits either: not asked again for them.
        val named = SongInfo(title = read?.title, artist = read?.artist, checked = true, origin = if (read != null) Origin.AI else Origin.NONE, creditsAsked = 2, titleChecked = true)
        return keep(track, other?.let { borrowed(named, it) } ?: named)
    }

    /** [info] with what an answer about another title gave: for "Detalii" only (see [SongInfo.otherTitle]). No cover. */
    private fun borrowed(info: SongInfo, m: ApiMeta): SongInfo =
        CreditRules.merge(info.withoutBorrowed().copy(album = m.album, year = m.year, otherTitle = true), CreditRules.ofMeta(m)).copy(creditsAsked = 2, titleChecked = true)

    /**
     * #54: a song the app already knows, asked once more only for its credits: its names, album and year stay (the
     * album and the year are filled when missing). Offline or a server error leaves it as it was, to ask again.
     */
    suspend fun credits(track: Track, cached: SongInfo, guess: TitleGuess): SongInfo {
        val duration = track.durationMs.takeIf { it > 0 }?.div(1000.0)
        val title = cached.title?.takeIf { it.isNotBlank() } ?: guess.title
        val artist = if (cached.title.isNullOrBlank()) guess.artist else cached.artist
        return when (val r = fetcher.fetch(artist, title, duration)) {
            is MetaResult.Found -> {
                val m = r.meta
                // About another title: nothing of it is added to a song the app already knows.
                if (!Titles.same(m.title, title)) return keep(track, cached.copy(creditsAsked = 2, titleChecked = true))
                val c = CreditRules.ofMeta(m).copy(album = m.album, year = m.year)
                if (m.cover_url != null && !Covers.of(track.file).isFile) covers.download(m.cover_url, Covers.of(track.file))
                keep(track, CreditRules.merge(cached, c).copy(creditsAsked = CreditRules.askedAfter(cached.creditsAsked, c.source), titleChecked = true))
            }
            MetaResult.NotFound -> keep(track, cached.copy(creditsAsked = 2, titleChecked = true))
            else -> cached
        }
    }

    /**
     * #49, "Caută manual": album, year and cover asked with the names the owner typed; those names stay (OWNER).
     * Null when nothing is found or the server cannot be reached: what the song has is kept.
     */
    suspend fun details(track: Track, owner: TitleGuess): SongInfo? {
        val duration = track.durationMs.takeIf { it > 0 }?.div(1000.0)
        val m = (fetcher.fetch(owner.artist, owner.title, duration) as? MetaResult.Found)?.meta ?: return null
        val names = store.get(track.file.path).ownedBy(owner.artist, owner.title)
        if (!Titles.same(m.title, owner.title)) return keep(track, borrowed(names, m))
        m.cover_url?.let { covers.download(it, Covers.of(track.file)) }
        val c = CreditRules.ofMeta(m)
        val owned = names.withoutBorrowed().copy(album = m.album, year = m.year)
        return keep(track, CreditRules.merge(owned, c).copy(creditsAsked = CreditRules.askedAfter(owned.creditsAsked, c.source), titleChecked = true))
    }

    /**
     * [asked]: the names the server was asked for. The song keeps that writing, with the server's diacritics; its
     * own artist is not replaced by another one, and a song that names none takes the server's.
     */
    private suspend fun found(track: Track, m: ApiMeta, asked: TitleGuess): SongInfo {
        m.cover_url?.let { covers.download(it, Covers.of(track.file)) }
        val c = CreditRules.ofMeta(m)
        val info = SongInfo(title = Titles.spelling(asked.title, m.title), artist = Titles.artist(asked.artist, m.artist), album = m.album, year = m.year, origin = Origin.PROVIDER)
        return CreditRules.merge(info, c).copy(creditsAsked = CreditRules.askedAfter(0, c.source), titleChecked = true)
    }

    private suspend fun keep(track: Track, info: SongInfo): SongInfo {
        withContext(Dispatchers.IO) { store.put(track.file.path, info) }
        return info
    }
}

/** [this] without what an answer about another title brought (see [SongInfo.otherTitle]). */
fun SongInfo.withoutBorrowed(): SongInfo = if (!otherTitle) this else copy(
    album = null, year = null, lyricist = emptyList(), lyricistSource = null, composer = emptyList(), composerSource = null,
    originalArtist = null, otherTitle = false,
)

/** A track with what the app found for it: confirmed details always, an AI reading only where the name says nothing. */
fun Track.with(info: SongInfo?): Track = when {
    info == null -> this
    info.trusted -> copy(title = info.title ?: title, artist = info.artist ?: artist)
    // The AI comes last (#47): it names an untagged song only when the file name gave no artist.
    !tagged && artist == null -> copy(title = info.title ?: title, artist = info.artist ?: artist)
    else -> this
}

/** "Caută manual": the owner said who sings and what; kept first in the order of sources. */
fun SongInfo?.ownedBy(artist: String?, title: String): SongInfo {
    val old = this ?: SongInfo()
    fun same(was: String?, said: String?) = was == null || said == null || was.trim().equals(said.trim(), ignoreCase = true)
    // Another song now: who wrote the old one is not kept, and the server is asked again for the new names (#54).
    val base = if (same(old.artist, artist) && same(old.title, title)) old
    else old.withoutBorrowed().copy(lyricist = emptyList(), lyricistSource = null, composer = emptyList(), composerSource = null, originalArtist = null, creditsAsked = 0, titleChecked = false)
    return base.copy(artist = artist, title = title, origin = Origin.OWNER, checked = true)
}
