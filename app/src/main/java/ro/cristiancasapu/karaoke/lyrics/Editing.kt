package ro.cristiancasapu.karaoke.lyrics

import java.util.Locale

/** "Înlocuiește peste tot": case-insensitive search, the replacement takes the case of each match. */
object ReplaceAll {
    data class Result(val text: String, val count: Int)

    private val RO = Locale.forLanguageTag("ro")

    fun apply(text: String, from: String, to: String, wholeWords: Boolean): Result {
        if (from.isEmpty()) return Result(text, 0)
        val core = Regex.escape(from)
        val pattern = if (wholeWords) "(?<![\\p{L}\\p{N}])$core(?![\\p{L}\\p{N}])" else core
        val re = Regex(pattern, setOf(RegexOption.IGNORE_CASE))
        var n = 0
        val out = re.replace(text) { m ->
            n++
            withCaseOf(m.value, to)
        }
        return Result(out, n)
    }

    private fun withCaseOf(match: String, to: String): String = when {
        to.isEmpty() -> to
        match.length > 1 && match == match.uppercase(RO) -> to.uppercase(RO)
        match[0].isUpperCase() -> to.replaceFirstChar { it.titlecase(RO) }
        else -> to
    }
}

/** Edits made in the app. An edited .lrc carries the tag [re:Karaoke Acasă, editat]; edited .txt files are
 *  remembered in the settings by path (a .txt has no place for tags). */
object Edits {
    const val TAG_KEY = "re"
    const val TAG_VALUE = "Karaoke Acasă, editat"

    fun isMarked(l: Lyrics) = l.tags[TAG_KEY] == TAG_VALUE

    fun applyLines(original: Lyrics, texts: List<String>): Lyrics {
        require(texts.size == original.lines.size) { "numărul de versuri nu se schimbă" }
        val lines = original.lines.zip(texts) { line, t -> line.copy(text = t.replace("\n", " ").trim()) }
        return original.copy(lines = lines, text = lines.joinToString("\n") { it.text }, tags = original.tags + (TAG_KEY to TAG_VALUE))
    }

    /** What the editor shows for plain lyrics: the text as it is on disk, the stanza labels being rows of it (#54). */
    fun editableText(original: Lyrics): String = Stanzas.encodeTxt(original.text, original.stanzas)

    /** [text] is the edited [editableText]: its label rows, kept, corrected or removed, give the stanzas again. */
    fun applyText(original: Lyrics, text: String): Lyrics {
        val (shown, stanzas) = Stanzas.decodeTxt(text.trim('\n', '\r'))
        return original.copy(text = shown, stanzas = stanzas)
    }
}
