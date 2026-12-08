package ro.cristiancasapu.karaoke.library

/**
 * Artist and title from a file name, "Artist - Titlu" followed by text that is ignored (owner, 2026-12-06).
 *
 * Rules come from the owner's 400 negatives: vocal-removal tags "(Backing Track) (MDX v2 Voc FT) (transposed)",
 * YouTube ids "[vrLJI_8mf_I]", cuts "[cut_339sec]", "(Official Video)" in every spelling, NOU!, LIVE, COVER, years,
 * emoji, @channels, #tags, track numbers ("07 ", "128--"), and separators " - ", "Artist-Titlu" or wide gaps.
 * [Parsed.split] is false when no separator was found: the artist is unknown and the AI (server) may do better.
 */
object SongName {
    /** [known] is false for names that say nothing about the song ("YouTube", "AUD-2026…-WA0000", a hash). */
    data class Parsed(val artist: String?, val title: String, val split: Boolean, val known: Boolean = true)

    private val ANY_BRACKETS = Regex("""\([^()]*\)|\[[^\[\]]*\]|\{[^\{\}]*\}""") // escaped for Android's ICU (0.5.0 crashed)
    private val UNCLOSED = Regex("""\s[(\[][^)\]]*$""")
    private val PREFIX = Regex("""^(?:AudioTranscriberAI|y2mate\.com|ytmp3|savefrom\.net)[\s_-]*""", RegexOption.IGNORE_CASE)
    // A number in front is a track number only when it is written as one (owner, 2026-12-08: "20 de ani" keeps its
    // number): with a zero in front ("07 ", "007 "), or with a dot, a bracket or a dash after ("1. ", "3) ", "12 - ", "128--").
    private val TRACK_NO = Regex("""^(?:0\d{1,2}\s+|\d{1,3}(?:\s*[.)]\s*|\s*-{2}\s*|\s+-\s*|-\s+|-(?=\p{Lu})))(?=\p{L})""")
    // "@Unu - …", "@Unu și @Doi - …": the channels before the dash are the artists.
    private val LEAD_HANDLE = Regex("""^\s*(@[\p{L}\p{N}_.]+(?:\s*(?:și|si|&|,|x)\s*@[\p{L}\p{N}_.]+)*)\s*[-–—~:|]+\s*""", RegexOption.IGNORE_CASE)
    private val ONE_HANDLE = Regex("""@([\p{L}\p{N}_.]+)""")
    // "Titlu - Artist oficial": a channel's own upload names the artist after the title.
    private val OFFICIAL_TAIL = Regex("""^(.*\S)\s+(?:oficial|official)$""", RegexOption.IGNORE_CASE)
    // A TV channel or a studio after the title ("… Nunta TV", "… Studioul X&Y Oraș") is never part of it.
    private val CHANNEL_TAIL = Regex("""\s+(?:\p{Lu}\p{L}*\s+TV\b|Studio(?:ul)?\s).*$""")
    private val PHONE = Regex("""(?:\btel\.?[-:\s]*)?\b0\d{2,3}[-\s.]?\d{3}[-\s.]?\d{3,4}\b|\b\d{7,}\b""", RegexOption.IGNORE_CASE)
    private val GLUED_LIVE = Regex("""(?<=\p{Ll})(?:Live|LIVE)\b""")
    private val MEANINGLESS = Regex(
        """^(?:youtube|download|audio|video|track|untitled|new recording.*|snaptik.*|ytmp3.*|[0-9a-f]{12,}.*|""" +
            """(?:aud|vid|ptt|img)[-_ ]?\d{6,}.*|\d+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val HANDLE = Regex("""(?:^|\s)(?:by\s+)?[@#][\p{L}\p{N}_.]+""", RegexOption.IGNORE_CASE)

    // Words that are never part of a title when they stand alone.
    private const val WORDS =
        """official\s+(?:music\s+)?(?:video|audio|clip)|video\s*clip\s+oficial|videoclip(?:\s+oficial)?|""" +
            """oficial\s+(?:video|clip)|video\s+oficial|full\s+hd|hd|4k|hq|video|audio|clip|\d{3,4}p|live|cover|nou|new|hit|""" +
            """lyrics?|karaoke|negativ|playback|instrumental|backing\s+track|acompaniament"""
    private val NOISE = Regex("""(?<![\p{L}\p{N}])(?:$WORDS)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
    // A year is taken out only next to such a word ("NOU 2018", "2019 Live"): "Anul 2000" and "Decembrie 1989" are
    // titles (owner, 2026-12-08). TOOK marks the word that already took its own year, so it does not take the
    // one before it too ("Anul 2000 NOU 2019").
    private const val TOOK = '\u0001'
    private const val YEAR = """(?:19|20)\d{2}"""
    // In a file name, a year standing alone at the end of the artist, or of a title of three words or more, is
    // filler ("Titlu lung 2023"); short titles keep theirs ("Anul 2000", "1989"). Owner, 2026-12-08, interactive.
    private val YEAR_END = Regex("""\s+$YEAR$""")
    private const val LONG_TITLE = 3
    // "Titlu.mp4 (Backing Track)": the extension of the video the negative was made from.
    private val MEDIA_EXT = Regex("""\.(?:mp3|mp4|m4a|wav|wmv|avi|mkv|mov|flv|webm)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
    private val YEAR_AFTER = Regex("""(?<![\p{L}\p{N}])($WORDS)[\s!.,-]*\s$YEAR(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
    private val YEAR_BEFORE = Regex("""(?<![\p{L}\p{N}])$YEAR\s[\s!.,-]*(?=(?:$WORDS)(?![\p{L}\p{N}\u0001]))""", RegexOption.IGNORE_CASE)
    private val NOT_TEXT = Regex("""\s*[^\p{L}\p{N}\s'’.,!?&+\-–—|]+\s*""")
    private val FEAT = Regex("""\s+(?:ft\.?|feat\.?|featuring)\s+.*$""", RegexOption.IGNORE_CASE)
    private val SPACES = Regex("""[ \t]+""")
    // A dash with a space on at least one side: "Artist - Titlu", "Artist- Titlu", "Artist -Titlu".
    // One-sided only before a capital letter, so "De- ar fi" stays one title.
    private val DASH = Regex("""\s+[-–—|]+\s+|\s*[–—|]+\s*|(?<=\S)-\s+(?=\p{Lu})|\s+-(?=\p{Lu})""")
    private val WIDE_GAP = Regex("""\s{2,}""")
    // "Florin Zarnea-Un an trece": two or three capitalised words, a hyphen without spaces, a capital letter.
    private val GLUED = Regex("""^((?:\p{Lu}[\p{L}.']*\s+){1,2}\p{Lu}[\p{L}.']*)-(\p{Lu}.*)$""")

    /** [fileName] false for a title read from the tags: there a year at the end is part of the title. */
    fun parse(fileBase: String, fileName: Boolean = true): Parsed {
        var s = MEDIA_EXT.replace(PREFIX.replace(fileBase.trim(), ""), " ")
        // "@SanduFilimon - Pentru bani…": the channel is the artist.
        var handleArtist: String? = null
        LEAD_HANDLE.find(s)?.let { m ->
            handleArtist = ONE_HANDLE.replace(m.groupValues[1]) { h ->
                h.groupValues[1].replace(Regex("""[._]+"""), " ").replace(Regex("""(?<=\p{Ll})(?=\p{Lu})"""), " ").trim()
            }.let { SPACES.replace(it, " ").trim() }
            s = s.substring(m.range.last + 1)
        }
        // Brackets hold tags, ids and notes, never the title; nested ones go from the inside out.
        while (true) {
            val t = ANY_BRACKETS.replace(s, " ")
            if (t == s) break
            s = t
        }
        s = UNCLOSED.replace(s, "")
        s = s.replace('_', ' ')
        // Before the signs go: "3) Artist" is a track number by its bracket.
        s = TRACK_NO.replace(s.trim(), "")
        val bare = SPACES.replace(s, " ").trim()
        s = HANDLE.replace(s, " ")
        s = PHONE.replace(s, " ")
        s = GLUED_LIVE.replace(s, " ")
        s = NOT_TEXT.replace(s, " ")
        s = TRACK_NO.replace(s.trim(), "")
        // Double spaces between most words are just how the name was typed, not separators.
        if (WIDE_GAP.findAll(s).count() > 3) s = SPACES.replace(s, " ")

        val whole = tidy(s)
        if (whole.isEmpty() || MEANINGLESS.matches(whole) || MEANINGLESS.matches(bare)) return Parsed(null, whole.ifEmpty { fileBase.trim() }, split = false, known = false)
        if (handleArtist != null) return Parsed(handleArtist, tidy(CHANNEL_TAIL.replace(firstPart(s), "")).ifEmpty { whole }, split = true)
        val (artist, rest0) = split(s)
        val rest = CHANNEL_TAIL.replace(rest0.trim(), "")
        if (artist != null) OFFICIAL_TAIL.find(rest.trim())?.let { m ->
            val a2 = tidy(m.groupValues[1])
            val t2 = tidy(artist)
            if (a2.isNotEmpty() && t2.isNotEmpty()) return Parsed(a2, t2, true)
        }
        val title = tidy(FEAT.replace(rest.trim(), "")).let { if (fileName) titleWithoutYear(it) else it }
        val a = artist?.let { tidy(it) }?.let { if (fileName) artistWithoutYear(it) else it }?.takeIf { it.isNotEmpty() }
        if (title.isEmpty()) return Parsed(null, a ?: whole, false)
        return Parsed(a, title, a != null)
    }

    /** First separator wins; the title ends where the next one begins ("Artist - Titlu - TV show"). */
    private fun split(s: String): Pair<String?, String> {
        DASH.find(s)?.let { m ->
            val artist = s.substring(0, m.range.first)
            if (tidy(artist).isNotEmpty()) return artist to firstPart(s.substring(m.range.last + 1))
        }
        GLUED.find(s.trim())?.let { m -> return m.groupValues[1] to firstPart(m.groupValues[2]) }
        WIDE_GAP.find(s.trim())?.let { m ->
            val t = s.trim()
            val artist = t.substring(0, m.range.first)
            if (artist.isNotBlank() && artist.split(' ').size <= 6) return artist to firstPart(t.substring(m.range.last + 1))
        }
        return null to firstPart(s)
    }

    private fun firstPart(s: String): String {
        val t = s.trim()
        val cut = listOfNotNull(DASH.find(t)?.range?.first, WIDE_GAP.find(t)?.range?.first).minOrNull() ?: return t
        return t.substring(0, cut).ifBlank { t }
    }

    /**
     * A title or artist read from the tags, without the junk a negative carries there too: brackets, "karaoke",
     * "negativ", "backing track"… Empty when nothing else is left (plan reparații A2).
     */
    fun cleanTag(tag: String): String {
        var s = tag.trim()
        while (true) {
            val t = ANY_BRACKETS.replace(s, " ")
            if (t == s) break
            s = t
        }
        s = UNCLOSED.replace(s, "").replace('_', ' ')
        return tidy(FEAT.replace(s, ""))
    }

    private fun titleWithoutYear(t: String): String =
        if (YEAR_END.containsMatchIn(t) && t.split(' ').size > LONG_TITLE) tidy(YEAR_END.replace(t, "")) else t

    private fun artistWithoutYear(a: String): String = tidy(YEAR_END.replace(a, "")).ifEmpty { a }

    private fun tidy(s: String): String {
        var t = YEAR_AFTER.replace(s) { it.groupValues[1] + TOOK }
        t = YEAR_BEFORE.replace(t, " ").replace(TOOK.toString(), "")
        while (true) {
            val n = NOISE.replace(t, " ")
            if (n == t) break
            t = n
        }
        return ends(ends(SPACES.replace(t, " ")).replace(Regex("""\s+-\s*$"""), ""))
    }

    /**
     * Without the signs around a name. An apostrophe that ends or begins a word is part of it ("doru'", "'geaba");
     * a pair around the whole name is not.
     */
    private fun ends(s: String): String {
        var t = s.trim()
        while (true) {
            var n = t.trim('-', '.', ',', '!', '?', ' ', '&')
            if (n.length >= 2 && n.startsWith('\'') && n.endsWith('\'')) n = n.substring(1, n.length - 1)
            if (n.endsWith('\'') && !(n.length >= 2 && n[n.length - 2].isLetter())) n = n.dropLast(1)
            if (n.startsWith('\'') && !(n.length >= 2 && n[1].isLetter())) n = n.drop(1)
            if (n == t) return t
            t = n
        }
    }
}
