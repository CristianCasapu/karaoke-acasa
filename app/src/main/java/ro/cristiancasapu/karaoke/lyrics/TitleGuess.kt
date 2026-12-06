package ro.cristiancasapu.karaoke.lyrics

/** Artist and title for the lyrics lookup: from tags when present, else from "Artist - Title.ext" (rules of ringtone-api split_title). */
data class TitleGuess(val artist: String?, val title: String) {
    companion object {
        private val JUNK = Regex("""\s*[(\[][^)\]]*(official|video|audio|lyric|lyrics|visualizer|hd|4k|remaster)[^)\]]*[)\]]""", RegexOption.IGNORE_CASE)
        private val FEAT = Regex("""\s+(ft\.?|feat\.?|featuring)\s+.*$""", RegexOption.IGNORE_CASE)
        private val TRACK_NO = Regex("""^\d{1,3}\s*(?:[.)]\s*|-\s+|\s+)""")
        private val SEPS = listOf(" - ", " – ", " — ")

        fun from(tagArtist: String?, tagTitle: String?, fileName: String): TitleGuess {
            val file = fromFileName(fileName)
            val artist = tagArtist?.trim()?.takeIf { it.isNotEmpty() } ?: file.artist
            val title = tagTitle?.trim()?.takeIf { it.isNotEmpty() } ?: file.title
            return TitleGuess(artist, title)
        }

        private fun fromFileName(fileName: String): TitleGuess {
            val base = fileName.substringBeforeLast('.', fileName)
            val clean = JUNK.replace(base, "").replace(TRACK_NO, "").trim()
            for (sep in SEPS) {
                val i = clean.indexOf(sep)
                if (i > 0) return TitleGuess(clean.substring(0, i).trim(), FEAT.replace(clean.substring(i + sep.length), "").trim())
            }
            return TitleGuess(null, FEAT.replace(clean, "").trim())
        }
    }
}
