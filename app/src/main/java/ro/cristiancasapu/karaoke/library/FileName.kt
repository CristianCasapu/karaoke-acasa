package ro.cristiancasapu.karaoke.library

import java.io.File

/** "Artist - Titlu" from a file name, for songs without tags (owner, 2026-12-06); the rules live in [SongName]. */
object FileName {
    data class Parsed(val artist: String?, val title: String)

    fun parse(name: String): Parsed = SongName.parse(name).let { Parsed(it.artist, it.title) }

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
