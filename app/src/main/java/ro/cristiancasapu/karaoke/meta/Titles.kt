package ro.cristiancasapu.karaoke.meta

import ro.cristiancasapu.karaoke.library.fold

/**
 * Whether two titles name the same song (owner, 2026-12-08): capitals, diacritics, signs and what stands in
 * brackets ("(Live)", "[Official Video]") do not count; every word and every number does. What the server found
 * names a song and reaches its file only when it is about the title that was asked.
 */
object Titles {
    private val BRACKETS = Regex("\\([^)]*\\)|\\[[^\\]]*\\]")
    private val SIGNS = Regex("[^\\p{L}\\p{N}]+")

    private fun words(s: String) = fold(s).replace(SIGNS, " ").trim()

    /** A title that is nothing but a bracket is compared as it is. */
    private fun key(s: String) = words(s.replace(BRACKETS, " ")).ifEmpty { words(s) }

    private val GAPS = Regex("\\s+")

    /**
     * How the song's title is written from now on (owner, 2026-12-08): as the song itself writes it ([own]), with
     * the diacritics of [found], the server's spelling of the same title. Not the server's capitals ("20 De Ani") and
     * not its brackets ("(Live)"). When the words are joined another way ("Ti am" / "Ți-am") the server's spelling
     * is taken, without the brackets.
     */
    fun spelling(own: String, found: String): String {
        if (!same(own, found)) return own
        val mine = own.trim().split(GAPS)
        val theirs = BRACKETS.replace(found, " ").trim().split(GAPS).filter { it.isNotEmpty() }
        fun bare(w: String) = fold(w).replace(SIGNS, "")
        if (theirs.isEmpty()) return own
        if (mine.size != theirs.size || mine.indices.any { bare(mine[it]) != bare(theirs[it]) }) return theirs.joinToString(" ")
        return mine.indices.joinToString(" ") { word(mine[it], theirs[it]) }
    }

    /** [mine] with the diacritics of [theirs]: each plain letter takes the server's letter, in its own case. */
    private fun word(mine: String, theirs: String): String {
        val letters = theirs.filter { it.isLetterOrDigit() }
        if (letters.length != mine.count { it.isLetterOrDigit() }) return mine
        var j = 0
        return buildString {
            for (c in mine) {
                if (!c.isLetterOrDigit()) { append(c); continue }
                val t = letters[j++]
                val plain = fold(c.toString()) == c.lowercase()
                append(
                    when {
                        !plain || fold(t.toString()) != c.lowercase() -> c
                        c.isUpperCase() -> t.uppercaseChar()
                        else -> t.lowercaseChar()
                    },
                )
            }
        }
    }

    fun same(a: String?, b: String?): Boolean {
        if (a.isNullOrBlank() || b.isNullOrBlank()) return false
        val x = key(a)
        return x.isNotEmpty() && x == key(b)
    }
}
