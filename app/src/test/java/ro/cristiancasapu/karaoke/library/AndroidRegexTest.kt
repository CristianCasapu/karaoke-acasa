package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Android compiles regexes with ICU, which refuses a lone ']' or '}' outside a character class; the JVM (and so
 * Robolectric) accepts them. 0.5.0 crashed at start on the phone for that (2026-12-07). Every Regex(...) in the
 * app's sources is checked here against ICU's rule.
 */
class AndroidRegexTest {
    /** The pattern given to each Regex( call: its string literals joined (raw and escaped, concatenated with +). */
    private fun patterns(src: String): List<String> {
        val out = mutableListOf<String>()
        var i = src.indexOf("Regex(")
        while (i >= 0) {
            var j = i + "Regex(".length
            var depth = 0
            val sb = StringBuilder()
            while (j < src.length) {
                when {
                    src.startsWith("\"\"\"", j) -> {
                        val end = src.indexOf("\"\"\"", j + 3)
                        sb.append(src, j + 3, end); j = end + 3; continue
                    }
                    src[j] == '"' -> {
                        j++
                        while (src[j] != '"') {
                            if (src[j] == '\\') { j++; sb.append(src[j]) } else sb.append(src[j])
                            j++
                        }
                        j++; continue
                    }
                    src[j] == '(' -> depth++
                    src[j] == ')' -> if (depth == 0) break else depth--
                    src[j] == ',' && depth == 0 -> break // options after the pattern
                }
                j++
            }
            if (sb.isNotEmpty()) out += sb.toString()
            i = src.indexOf("Regex(", j)
        }
        return out
    }

    /**
     * Null when ICU would accept the pattern's brackets and braces. ICU reads "{...}" inside a set as a string
     * (so "[^{}]" is invalid: what crashed 0.5.0); a lone ']' or '}' outside a set is escaped too, to be safe.
     */
    private fun icuProblem(p: String): String? {
        val quantifier = Regex("""\{\d+(,\d*)?\}""")
        var i = 0
        var classDepth = 0
        while (i < p.length) {
            val c = p[i]
            when {
                c == '\\' -> {
                    // \p{L}, \P{Lu}, \N{...}, \x{...}: the braces belong to the escape
                    if (p.getOrNull(i + 1) in setOf('p', 'P', 'N', 'x') && p.getOrNull(i + 2) == '{') i = p.indexOf('}', i) else i++
                }
                classDepth > 0 && (c == '{' || c == '}') -> return "unescaped '$c' inside a set at $i"
                classDepth > 0 && c == '[' -> classDepth++
                classDepth > 0 && c == ']' -> classDepth--
                classDepth > 0 -> Unit
                c == '[' -> classDepth = 1
                c == ']' -> return "lone ']' at $i"
                c == '}' -> return "lone '}' at $i"
                c == '{' -> {
                    val m = quantifier.matchAt(p, i) ?: return "'{' that is not a quantifier at $i"
                    i = m.range.last
                }
            }
            i++
        }
        return null
    }

    @Test
    fun theCheckerCatchesWhatCrashed() {
        assertEquals("lone ']' at 21", icuProblem("""\([^()]*\)|\[[^\[\]]*]|\{[^{}]*}"""))
        assertEquals("unescaped '{' inside a set at 28", icuProblem("""\([^()]*\)|\[[^\[\]]*\]|\{[^{}]*\}"""))
        assertEquals(null, icuProblem("""\([^()]*\)|\[[^\[\]]*\]|\{[^\{\}]*\}"""))
        assertEquals(null, icuProblem("""(?<=\p{Ll})\s{2,}[\p{L}.']"""))
        assertEquals(null, icuProblem("""\d{1,3}x{2}"""))
    }

    @Test
    fun everyRegexInTheAppCompilesOnAndroid() {
        val root = File("src/main/java")
        assertTrue(root.isDirectory)
        val problems = root.walk().filter { it.extension == "kt" }.flatMap { f ->
            patterns(f.readText()).mapNotNull { p -> icuProblem(p)?.let { "${f.name}: $it in $p" } }
        }.toList()
        assertEquals(emptyList<String>(), problems)
    }
}
