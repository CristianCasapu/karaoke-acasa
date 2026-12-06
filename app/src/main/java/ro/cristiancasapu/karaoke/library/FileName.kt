package ro.cristiancasapu.karaoke.library

import java.io.File

/** "Artist - Titlu" from a file name, for songs without tags (owner, 2026-12-06). */
object FileName {
    data class Parsed(val artist: String?, val title: String)

    private val TRACK_NO = Regex("""^\d{1,3}\s*[.\-–)]?\s+""")
    private val DASH = Regex("""\s+[-–—]\s+""")
    private val JUNK = Regex(
        """\s*[(\[](?:official\s*(?:music\s*)?(?:video|audio|lyric\s*video)?|lyrics?(?:\s*video)?|videoclip\s*oficial|audio|video|hd|hq|4k|\d{3,4}p)[)\]]""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(name: String): Parsed {
        var s = name.replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        while (true) {
            val t = JUNK.replace(s, "").trim()
            if (t == s) break
            s = t
        }
        s = TRACK_NO.replace(s, "").trim()
        val parts = s.split(DASH, limit = 2)
        return if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            Parsed(parts[0].trim(), parts[1].trim())
        } else {
            Parsed(null, s)
        }
    }

    private fun known(artist: String?) = !artist.isNullOrBlank() && artist != "<unknown>"

    /** Keeps real tags; fills what is missing (or just the file name again) from the file name. */
    fun complete(file: File, artist: String?, title: String?): Pair<String?, String> {
        val base = file.nameWithoutExtension
        val titleOk = !title.isNullOrBlank() && title != base
        if (known(artist) && titleOk) return artist to title!!
        val p = parse(base)
        return (if (known(artist)) artist else p.artist) to (if (titleOk) title!! else p.title)
    }
}
