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

    fun same(a: String?, b: String?): Boolean {
        if (a.isNullOrBlank() || b.isNullOrBlank()) return false
        val x = key(a)
        return x.isNotEmpty() && x == key(b)
    }
}
