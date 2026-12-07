package ro.cristiancasapu.karaoke.lyrics

import ro.cristiancasapu.karaoke.library.SongName

/**
 * Artist and title for the lyrics lookup: from tags when present (cleaned like the file name), else from the file
 * name (see SongName). [raw] is the file name without extension, for the server's AI step (ringtone-api 0.7.2);
 * it is not part of equality.
 */
data class TitleGuess(val artist: String?, val title: String) {
    /** The raw file name, for the server's AI step; outside equality, and not kept by copy(): use [withRaw]. */
    var raw: String? = null
        private set

    fun withRaw(r: String?): TitleGuess = copy().also { it.raw = r }

    companion object {
        fun from(tagArtist: String?, tagTitle: String?, fileName: String): TitleGuess {
            val base = fileName.substringBeforeLast('.', fileName)
            val file = SongName.parse(base).let { TitleGuess(it.artist, it.title) }
            val artist = tagArtist?.let(SongName::cleanTag)?.takeIf { it.isNotEmpty() } ?: file.artist
            val title = tagTitle?.let(SongName::cleanTag)?.takeIf { it.isNotEmpty() } ?: file.title
            return TitleGuess(artist, title).withRaw(base)
        }
    }
}
