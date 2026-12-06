package ro.cristiancasapu.karaoke.lyrics

import ro.cristiancasapu.karaoke.library.SongName

/** Artist and title for the lyrics lookup: from tags when present, else from the file name (see SongName). */
data class TitleGuess(val artist: String?, val title: String) {
    companion object {
        fun from(tagArtist: String?, tagTitle: String?, fileName: String): TitleGuess {
            val file = fromFileName(fileName)
            val artist = tagArtist?.trim()?.takeIf { it.isNotEmpty() } ?: file.artist
            val title = tagTitle?.trim()?.takeIf { it.isNotEmpty() } ?: file.title
            return TitleGuess(artist, title)
        }

        private fun fromFileName(fileName: String): TitleGuess =
            SongName.parse(fileName.substringBeforeLast('.', fileName)).let { TitleGuess(it.artist, it.title) }
    }
}
