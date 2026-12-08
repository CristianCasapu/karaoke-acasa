package ro.cristiancasapu.karaoke.lyrics

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.text.Normalizer

enum class StanzaKind { INTRO, VERSE, PRE_CHORUS, CHORUS, BRIDGE, OUTRO, OTHER }

/** [first] and [count] index the verses: `Lyrics.lines` when synced, the non-blank lines of `Lyrics.text` otherwise. */
data class Stanza(val kind: StanzaKind, val first: Int, val count: Int)

/** What the lyrics panel draws, top to bottom. */
sealed interface LyricRow {
    data object Gap : LyricRow
    data class Label(val kind: StanzaKind) : LyricRow
    /** [index]: the verse's index for karaoke (the index in `lines` when synced, in the split text otherwise). */
    data class Verse(val index: Int, val text: String, val chorus: Boolean) : LyricRow
}

/**
 * The stanzas of a song's lyrics (#54): read from the server's answer, kept in the lyrics file itself (a label row
 * in a .txt, one tag row in a .lrc) and turned into the rows the screen shows. An empty list always means "structure
 * unknown": the lyrics are then shown and written exactly as before.
 */
object Stanzas {
    const val LRC_TAG = "strofe"
    const val MAX_STANZAS = 100
    const val MAX_LINES = 100

    private val API_KINDS = mapOf(
        "intro" to StanzaKind.INTRO, "verse" to StanzaKind.VERSE, "pre_chorus" to StanzaKind.PRE_CHORUS,
        "chorus" to StanzaKind.CHORUS, "bridge" to StanzaKind.BRIDGE, "outro" to StanzaKind.OUTRO,
    )

    /**
     * The server's `lyrics.stanzas`, accepted only when it keeps the server's own promise: without times the
     * stanzas' lines, in order, are exactly [verses]; with times the `line_ids` are exactly 0..n-1, ascending.
     * Anything else, a wrong shape included, is "structure unknown": the lyrics are never refused for it.
     */
    fun fromApi(raw: JsonElement?, synced: Boolean, verses: List<String>): List<Stanza> {
        val array = raw as? JsonArray ?: return emptyList()
        if (array.isEmpty() || array.size > MAX_STANZAS) return emptyList()
        val out = ArrayList<Stanza>(array.size)
        var next = 0
        for (e in array) {
            val o = e as? JsonObject ?: return emptyList()
            val kind = API_KINDS[string(o["kind"])] ?: StanzaKind.OTHER
            val count = if (synced) {
                val ids = (o["line_ids"] as? JsonArray)?.map { int(it) ?: return emptyList() } ?: return emptyList()
                if (ids.indices.any { ids[it] != next + it }) return emptyList()
                ids.size
            } else {
                val lines = (o["lines"] as? JsonArray)?.map { string(it) ?: return emptyList() } ?: return emptyList()
                if (next + lines.size > verses.size) return emptyList()
                if (lines.indices.any { lines[it].trim() != verses[next + it].trim() }) return emptyList()
                lines.size
            }
            if (count !in 1..MAX_LINES) return emptyList()
            out += Stanza(kind, next, count)
            next += count
        }
        return if (next == verses.size) out else emptyList()
    }

    private fun string(e: JsonElement?): String? = (e as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun int(e: JsonElement?): Int? = (e as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toIntOrNull()

    /** The non-blank lines of a plain text: the verses [Stanza.first] counts. */
    fun verses(text: String): List<String> = text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

    private fun fits(stanzas: List<Stanza>, verseCount: Int): Boolean {
        if (stanzas.isEmpty()) return false
        var next = 0
        for (s in stanzas) {
            if (s.first != next || s.count < 1) return false
            next += s.count
        }
        return next == verseCount
    }

    // ---- .txt: a label row above every stanza that is not a plain verse ----

    private val TXT_LABELS = mapOf(
        StanzaKind.CHORUS to "[Refren]", StanzaKind.PRE_CHORUS to "[Pre-refren]", StanzaKind.BRIDGE to "[Punte]",
        StanzaKind.INTRO to "[Intro]", StanzaKind.OUTRO to "[Final]",
    )

    private val LABEL = Regex("""^\[\s*(refren|chorus|pre-?refren|pre-?chorus|punte|bridge|intro|final|outro|strofa|verse)\s*\d{0,3}\s*:?\s*\]$""")

    private fun labelKind(line: String): StanzaKind? {
        val plain = Normalizer.normalize(line.trim(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
        val word = LABEL.matchEntire(plain)?.groupValues?.get(1) ?: return null
        return when (word.replace("-", "")) {
            "refren", "chorus" -> StanzaKind.CHORUS
            "prerefren", "prechorus" -> StanzaKind.PRE_CHORUS
            "punte", "bridge" -> StanzaKind.BRIDGE
            "intro" -> StanzaKind.INTRO
            "final", "outro" -> StanzaKind.OUTRO
            else -> StanzaKind.VERSE
        }
    }

    /** The text as it goes into the .txt; without a structure that fits it, [text] itself. */
    fun encodeTxt(text: String, stanzas: List<Stanza>): String {
        val verses = verses(text)
        if (!fits(stanzas, verses.size)) return text
        return stanzas.joinToString("\n\n") { s ->
            (listOfNotNull(TXT_LABELS[s.kind]) + verses.subList(s.first, s.first + s.count)).joinToString("\n")
        }
    }

    /**
     * A .txt as read from disk: the text to show and its stanzas. A row is a label only when it opens a block that
     * has verses under it and is one of the known labels; a text without any such row comes back untouched, with no
     * structure, so the files the owner wrote by hand read exactly as before.
     */
    fun decodeTxt(raw: String): Pair<String, List<Stanza>> {
        val blocks = ArrayList<List<String>>()
        var current = ArrayList<String>()
        for (line in raw.split("\n")) {
            val t = line.trim()
            if (t.isEmpty()) {
                if (current.isNotEmpty()) { blocks += current; current = ArrayList() }
            } else {
                current += t
            }
        }
        if (current.isNotEmpty()) blocks += current
        val kinds = blocks.map { b -> if (b.size >= 2) labelKind(b[0]) else null }
        if (kinds.all { it == null } || blocks.size > MAX_STANZAS) return raw to emptyList()
        val stanzas = ArrayList<Stanza>(blocks.size)
        val text = StringBuilder()
        var next = 0
        blocks.forEachIndexed { i, b ->
            val lines = if (kinds[i] != null) b.drop(1) else b
            stanzas += Stanza(kinds[i] ?: StanzaKind.VERSE, next, lines.size)
            next += lines.size
            if (i > 0) text.append("\n\n")
            text.append(lines.joinToString("\n"))
        }
        return text.toString() to stanzas
    }

    // ---- .lrc: one tag row, "[strofe:v0,c4,v8]": the kind's letter and the stanza's first verse ----

    private val LETTERS = mapOf(
        StanzaKind.INTRO to 'i', StanzaKind.VERSE to 'v', StanzaKind.PRE_CHORUS to 'p', StanzaKind.CHORUS to 'c',
        StanzaKind.BRIDGE to 'b', StanzaKind.OUTRO to 'o', StanzaKind.OTHER to 'x',
    )
    private val BY_LETTER = LETTERS.entries.associate { it.value to it.key }

    fun encodeLrcTag(stanzas: List<Stanza>): String = stanzas.joinToString(",") { "${LETTERS.getValue(it.kind)}${it.first}" }

    /** Accepted only when it still fits the file: starts at 0, strictly ascending, inside [lineCount]. */
    fun decodeLrcTag(value: String?, lineCount: Int): List<Stanza> {
        val parts = value?.split(",")?.map { it.trim() } ?: return emptyList()
        if (parts.isEmpty() || parts.size > MAX_STANZAS) return emptyList()
        val starts = parts.map { p ->
            val kind = p.firstOrNull()?.let { BY_LETTER[it] } ?: return emptyList()
            val first = p.drop(1).takeIf { it.length in 1..6 && it.all(Char::isDigit) }?.toInt() ?: return emptyList()
            kind to first
        }
        if (starts.first().second != 0) return emptyList()
        return starts.mapIndexed { i, (kind, first) ->
            val end = if (i + 1 < starts.size) starts[i + 1].second else lineCount
            if (end <= first || end > lineCount) return emptyList()
            Stanza(kind, first, end - first)
        }
    }

    // ---- the screen ----

    /** Without a structure (or with one that does not fit): one row per line, a gap for a blank one, as before #54. */
    fun rows(lyrics: Lyrics): List<LyricRow> {
        val verses = if (lyrics.synced) lyrics.lines.map { it.text } else verses(lyrics.text)
        if (!fits(lyrics.stanzas, verses.size)) {
            val lines = if (lyrics.synced) verses else lyrics.text.split("\n")
            return lines.mapIndexed { i, l -> if (l.isBlank()) LyricRow.Gap else LyricRow.Verse(i, l, false) }
        }
        val out = ArrayList<LyricRow>(verses.size + lyrics.stanzas.size * 2)
        lyrics.stanzas.forEachIndexed { n, s ->
            if (n > 0) out += LyricRow.Gap
            val chorus = s.kind == StanzaKind.CHORUS
            if (chorus) out += LyricRow.Label(StanzaKind.CHORUS)
            for (i in s.first until s.first + s.count) {
                out += if (verses[i].isBlank()) LyricRow.Gap else LyricRow.Verse(i, verses[i], chorus)
            }
        }
        return out
    }

    fun rowOf(rows: List<LyricRow>, verseIndex: Int): Int = rows.indexOfFirst { it is LyricRow.Verse && it.index == verseIndex }
}
