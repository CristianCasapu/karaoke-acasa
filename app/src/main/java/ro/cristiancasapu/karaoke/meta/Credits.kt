package ro.cristiancasapu.karaoke.meta

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import ro.cristiancasapu.karaoke.library.tags.Tags
import ro.cristiancasapu.karaoke.lyrics.ApiLyrics

/** Who wrote a song, with the album and the year, as one answer of the server gives them (#54). */
data class Credits(
    val lyricist: List<String> = emptyList(),
    val composer: List<String> = emptyList(),
    val album: String? = null,
    val year: Int? = null,
    /** `page`, `genius`, `musicbrainz`, `ai`, `none`: where the names come from. */
    val source: String? = null,
    val originalArtist: String? = null,
)

/** The credits as "Detalii" shows them (#54): a guessed name is marked, one from the file's own tag never is. */
data class ShownCredits(
    val lyricist: String?,
    val composer: String?,
    val originalArtist: String?,
    val lyricistGuessed: Boolean,
    val composerGuessed: Boolean,
)

/**
 * The rules for credits (spec #54 §5.5, D-0008, D-0010). The server's fields come raw and are read leniently: a
 * field with an unexpected shape is simply absent. Names guessed by the AI are kept apart from the sure ones: they
 * are shown as a guess, never sent back to the server and never written into the file.
 */
object CreditRules {
    const val MAX_NAMES = 5
    const val MAX_NAME = 100
    const val MAX_PARAM = 200
    private const val MAX_ALBUM = 200
    private val FROM_THE_LYRICS_PAGE = setOf("page", "genius")

    fun sure(source: String?): Boolean = !source.isNullOrBlank() && source != "ai" && source != "none"

    private fun string(raw: JsonElement?): String? = (raw as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotEmpty() }

    fun names(raw: JsonElement?): List<String> =
        (raw as? JsonArray).orEmpty().mapNotNull { string(it)?.take(MAX_NAME)?.trim() }.distinct().take(MAX_NAMES)

    fun year(raw: JsonElement?): Int? =
        (raw as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toIntOrNull()?.takeIf { it in 1000..2100 }

    fun ofLyrics(a: ApiLyrics): Credits = Credits(
        lyricist = names(a.lyricist), composer = names(a.composer),
        album = string(a.album)?.take(MAX_ALBUM), year = year(a.year), source = string(a.credits_source),
    )

    /**
     * The credits a saved version brings. A version found only by its title may be another song with the same name:
     * its credits are kept only when the server matched the artist and the title, or the owner [chosen] it.
     */
    fun ofVersion(v: ro.cristiancasapu.karaoke.lyrics.ApiVersion, chosen: Boolean, asked: String? = null): Credits {
        // Saved by itself: also only when the version is about the title [asked] (owner, 2026-12-08).
        val sure = v.sureMatch && (v.title.isNullOrBlank() || asked.isNullOrBlank() || Titles.same(v.title, asked))
        return if (chosen || sure) ofLyrics(v.lyrics) else Credits()
    }

    /**
     * [info] with the credits of a version saved for the song. They are the song's own: what an answer about
     * another title had brought makes room for them.
     */
    fun withVersion(info: SongInfo, c: Credits): SongInfo {
        val brings = c.lyricist.isNotEmpty() || c.composer.isNotEmpty() || c.album != null || c.year != null || c.originalArtist != null
        return if (brings) merge(info.withoutBorrowed(), c) else info
    }

    fun ofMeta(m: ApiMeta): Credits = Credits(
        lyricist = names(m.lyricist), composer = names(m.composer), source = string(m.credits_source),
        originalArtist = string(m.original_artist)?.take(MAX_NAME),
    )

    /**
     * [info] with what [c] adds. The album and the year only fill what is missing. A list of names is taken when the
     * song has none, when it comes from the page of the lyrics, or when the song's own is a guess and this one is
     * not; an empty list never removes anything.
     */
    fun merge(info: SongInfo, c: Credits): SongInfo {
        fun takes(stored: List<String>, storedSource: String?, incoming: List<String>) =
            incoming.isNotEmpty() && (stored.isEmpty() || c.source in FROM_THE_LYRICS_PAGE || (!sure(storedSource) && sure(c.source)))
        val lyricist = takes(info.lyricist, info.lyricistSource, c.lyricist)
        val composer = takes(info.composer, info.composerSource, c.composer)
        // An album that came along with names the AI guessed is a guess too: it is not kept (D-0010).
        val trusted = c.source != "ai"
        return info.copy(
            album = info.album ?: c.album.takeIf { trusted },
            year = info.year ?: c.year.takeIf { trusted },
            lyricist = if (lyricist) c.lyricist else info.lyricist,
            lyricistSource = if (lyricist) c.source else info.lyricistSource,
            composer = if (composer) c.composer else info.composer,
            composerSource = if (composer) c.source else info.composerSource,
            originalArtist = info.originalArtist ?: c.originalArtist,
        )
    }

    /**
     * The songs the app already knew have no credits: each is asked once more, and once again when the server
     * answered that it was still looking for them (`credits_source: "none"`). Never a third time.
     */
    fun needsAsking(info: SongInfo): Boolean =
        info.creditsAsked == 0 || (info.creditsAsked == 1 && info.lyricistSource == null && info.composerSource == null)

    /** How many times the song counts as asked after an answer whose credits came from [source]. */
    fun askedAfter(before: Int, source: String?): Int = if (sure(source) || source == "ai") 2 else (before + 1).coerceAtMost(2)

    /**
     * What goes into the file's tags (D-0008): the names only when their source is sure, with the album and the
     * year the song has. Never the artist, the title or the cover. Null when there is nothing to write.
     */
    fun wantedTags(info: SongInfo): Tags? {
        if (info.otherTitle) return null
        val lyricist = info.lyricist.takeIf { it.isNotEmpty() && sure(info.lyricistSource) }?.joinToString(", ")
        val composer = info.composer.takeIf { it.isNotEmpty() && sure(info.composerSource) }?.joinToString(", ")
        if (lyricist == null && composer == null && info.album == null && info.year == null) return null
        return Tags(null, null, info.album, info.year, null, lyricist = lyricist, composer = composer)
    }

    /** What "Detalii" shows: the file's own tag first (never a guess), else what the app knows, a guess marked. */
    fun shown(tags: Tags?, info: SongInfo?): ShownCredits {
        fun stored(names: List<String>?) = names?.takeIf { it.isNotEmpty() }?.joinToString(", ")
        val lyricist = tags?.lyricist ?: stored(info?.lyricist)
        val composer = tags?.composer ?: stored(info?.composer)
        return ShownCredits(
            lyricist, composer, info?.originalArtist,
            // What an answer about another title brought is not known to be this song's: shown as a guess.
            lyricistGuessed = tags?.lyricist == null && lyricist != null && (!sure(info?.lyricistSource) || info?.otherTitle == true),
            composerGuessed = tags?.composer == null && composer != null && (!sure(info?.composerSource) || info?.otherTitle == true),
        )
    }

    /** The `lyricist` of a lyrics request: what the file's tag says, else the stored names when they are sure. */
    fun lyricistParam(tagLyricist: String?, info: SongInfo?): String? {
        tagLyricist?.trim()?.takeIf { it.isNotEmpty() }?.let { return it.take(MAX_PARAM) }
        if (info == null || info.otherTitle || info.lyricist.isEmpty() || !sure(info.lyricistSource)) return null
        return info.lyricist.joinToString(", ").take(MAX_PARAM)
    }
}
