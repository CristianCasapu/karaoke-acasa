package ro.cristiancasapu.karaoke.library

import ro.cristiancasapu.karaoke.meta.Origin
import ro.cristiancasapu.karaoke.meta.SongInfo
import ro.cristiancasapu.karaoke.meta.Titles

/** Where a song's artist and title came from, in the owner's order (2026-12-06); PROVIDER: confirmed by /meta. */
enum class Source { APP, TAGS, FILE_NAME, RULES, AI, PROVIDER }

data class Identity(val artist: String, val title: String, val source: Source)

/** Tag values from YouTube downloads: the channel as artist, "Artist - Titlu (Official Video)" as title. */
object TagClean {
    private val CHANNEL = Regex("""(?i)(?:vevo|official|tv|records|music)$""")
    private val NUMBER = Regex("""[1-9]\d{0,3}""")

    fun artist(raw: String?): String? {
        val a = raw?.trim()?.takeUnless { it.isEmpty() || it == "<unknown>" } ?: return null
        return a.takeUnless { CHANNEL.containsMatchIn(a.replace(Regex("""\s+"""), "")) }
    }

    /** The title through the file-name rules: (artist it may carry, clean title), or null when nothing is left. */
    fun title(raw: String?): Pair<String?, String>? {
        val t = raw?.trim()?.takeUnless { it.isEmpty() } ?: return null
        val p = SongName.parse(t, fileName = false)
        // A file called "1989" says nothing; a tag that says "1989" is a title. "01" is a track number.
        if (!p.known || p.title.isBlank()) return if (NUMBER.matches(t)) null to t else null
        return p.artist to p.title
    }
}

/** Artist and title in the owner's order of sources; the AI (last) is the cleanup's own step. */
object SongIdentity {
    private val TARGET = Regex("""^(.+?) - (.+) - (?:melodie|negativ)$""")

    fun resolve(t: Track, info: SongInfo?, tagArtist: String?, tagTitle: String?): Identity? {
        val cleanTitle = TagClean.title(tagTitle)
        val tagA = TagClean.artist(tagArtist) ?: cleanTitle?.first
        if (info != null && info.trusted && !info.artist.isNullOrBlank() && !info.title.isNullOrBlank()) {
            if (info.effectiveOrigin != Origin.PROVIDER) return Identity(info.artist, info.title, Source.APP)
            // Names a provider confirmed are written as the song itself writes them (its tags, else its file name),
            // with the provider's diacritics: not its capitals, not another spelling of the artist (owner, 2026-12-08).
            val name = SongName.parse(t.file.nameWithoutExtension.trim()).takeIf { it.known }
            val own = listOfNotNull(cleanTitle?.let { it.second to tagA }, name?.let { it.title to it.artist })
                .firstOrNull { Titles.same(it.first, info.title) } ?: return Identity(info.artist, info.title, Source.APP)
            return Identity(Titles.artist(own.second, info.artist) ?: info.artist, Titles.spelling(own.first, info.title), Source.APP)
        }
        if (tagA != null && cleanTitle != null) return Identity(tagA, cleanTitle.second, Source.TAGS)
        val base = t.file.nameWithoutExtension.trim()
        TARGET.matchEntire(base)?.let { m -> return Identity(m.groupValues[1].trim(), m.groupValues[2].trim(), Source.FILE_NAME) }
        val p = SongName.parse(base)
        if (p.known && p.split && p.artist != null && p.title.isNotBlank()) return Identity(p.artist, p.title, Source.RULES)
        return null
    }
}
