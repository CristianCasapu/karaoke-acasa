package ro.cristiancasapu.karaoke.lyrics

/** "Trimite versurile" (owner, 2026-12-08): the lyrics as text for a message, without times and without tags. */
object LyricsShare {
    /** More than any song has; keeps what is handed to another program small. */
    const val MAX = 100_000

    /** "Titlu – Artist", an empty line, then the stanzas with an empty line between them; [chorus] sits above a chorus. */
    fun text(title: String, artist: String?, lyrics: Lyrics, chorus: String): String {
        val head = listOfNotNull(title.trim(), artist?.trim()?.takeIf { it.isNotEmpty() }).joinToString(" – ")
        val body = ArrayList<String>()
        for (row in Stanzas.rows(lyrics)) {
            val line = when (row) {
                is LyricRow.Verse -> row.text.trim()
                is LyricRow.Label -> chorus
                else -> ""
            }
            // One empty line between stanzas, however many the file has; none at the start.
            if (line.isEmpty() && (body.isEmpty() || body.last().isEmpty())) continue
            body += line
        }
        while (body.isNotEmpty() && body.last().isEmpty()) body.removeAt(body.size - 1)
        return (head + "\n\n" + body.joinToString("\n")).take(MAX).trimEnd()
    }
}
