package ro.cristiancasapu.karaoke.library.cleanup

import ro.cristiancasapu.karaoke.library.Kind
import java.io.File

/** The owner's format (2026-12-06): "Artist - Titlu - melodie|negativ". */
object TargetName {
    /** Bytes for the base name; the extension (at most ".flac") and a " (99)" suffix still fit under 180. */
    private const val MAX_BASE_BYTES = 170
    private val FORBIDDEN = Regex("""[/\\:*?"<>|\x00-\x1F\x7F]""")
    private val SPACES = Regex("""\s+""")
    private val SHAPE = Regex("""^(.+?) - (.+) - (melodie|negativ)(?: \(\d+\))?$""")
    private val SUFFIX = Regex(""" \(\d+\)$""")
    private val BRACKETS = Regex("""[()\[\]\{\}]""")

    fun word(kind: Kind): String = if (kind == Kind.NEGATIVE) "negativ" else "melodie"

    private fun clean(s: String): String = SPACES.replace(FORBIDDEN.replace(s, " "), " ").trim()

    private fun bytes(s: String) = s.toByteArray(Charsets.UTF_8).size

    /** Cuts whole characters (never half a UTF-8 sequence) until [s] fits in [max] bytes. */
    private fun cut(s: String, max: Int): String {
        if (bytes(s) <= max) return s
        val sb = StringBuilder()
        var used = 0
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            val n = bytes(String(Character.toChars(cp)))
            if (used + n > max) break
            sb.appendCodePoint(cp); used += n; i += Character.charCount(cp)
        }
        return sb.toString().trim()
    }

    fun base(artist: String, title: String, kind: Kind): String {
        var a = clean(artist)
        val tail = " - ${word(kind)}"
        val fixed = bytes(tail) + 3 // " - " between artist and title
        // The title is cut first; the artist only when it alone leaves no room for 20 bytes of title.
        a = cut(a, MAX_BASE_BYTES - fixed - 20)
        val t = cut(clean(title), MAX_BASE_BYTES - fixed - bytes(a))
        return "$a - $t$tail"
    }

    /** True when [base] already has the owner's format for [kind] (spacing aside) and nothing to clean. */
    fun isTarget(base: String, kind: Kind): Boolean {
        val m = SHAPE.matchEntire(SPACES.replace(base.trim(), " ")) ?: return false
        if (m.groupValues[3] != word(kind)) return false
        val (a, t) = m.groupValues[1].trim() to m.groupValues[2].trim()
        return a.isNotEmpty() && t.isNotEmpty() && !BRACKETS.containsMatchIn(a + t) && !FORBIDDEN.containsMatchIn(a + t)
    }

    /** True when [current] is [wanted] or a numbered copy of it ("[wanted] (2)"): nothing to rename. */
    fun sameAs(current: String, wanted: String): Boolean = current == wanted || SUFFIX.replace(current, "") == wanted

    /** [base], or "[base] (n)" when a file with that name exists in [dir] or is [taken] by this batch. */
    fun free(dir: File, base: String, ext: String, taken: Set<String>): String {
        val lowerTaken = taken.mapTo(HashSet()) { it.lowercase() }
        fun isFree(b: String) = "$b.$ext".lowercase() !in lowerTaken && !File(dir, "$b.$ext").exists()
        if (isFree(base)) return base
        var n = 2
        while (!isFree("$base ($n)")) n++
        return "$base ($n)"
    }
}
