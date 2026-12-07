package ro.cristiancasapu.karaoke.lyrics

data class LrcLine(val timeMs: Long, val text: String)

data class LrcDoc(val lines: List<LrcLine>, val tags: Map<String, String> = emptyMap())

/** LRC read/write. Times are absolute (offset already applied), so writing drops `[offset:]`. */
object Lrc {
    private val TIME = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?\]""")
    private val TAG = Regex("""^\[([a-zA-Z]+):(.*)\]\s*$""")

    fun looksLikeLrc(text: String): Boolean = text.removePrefix("\uFEFF").lineSequence().any { TIME.find(it.trim())?.range?.first == 0 }

    fun parse(text: String): LrcDoc {
        val tags = linkedMapOf<String, String>()
        val raw = mutableListOf<LrcLine>()
        var lastTime = 0L
        for (line in text.removePrefix("\uFEFF").lineSequence()) {
            val trimmed = line.trim()
            val times = generateSequence(TIME.matchAt(trimmed, 0)) { prev -> TIME.matchAt(trimmed, prev.range.last + 1) }.toList()
            if (times.isEmpty()) {
                val tag = TAG.find(trimmed)
                if (tag != null) {
                    tags[tag.groupValues[1].lowercase()] = tag.groupValues[2].trim()
                } else if (trimmed.isNotEmpty()) {
                    // A verse without a time keeps its place: it takes the time of the verse before it.
                    raw += LrcLine(lastTime, trimmed)
                }
                continue
            }
            val content = trimmed.substring(times.last().range.last + 1).trim()
            for (m in times) raw += LrcLine(toMs(m), content)
            lastTime = toMs(times.first())
        }
        val offset = tags.remove("offset")?.trim()?.removePrefix("+")?.toLongOrNull() ?: 0L
        val lines = raw.map { it.copy(timeMs = maxOf(0L, it.timeMs - offset)) }.sortedBy { it.timeMs }
        return LrcDoc(lines, tags)
    }

    fun write(doc: LrcDoc): String = buildString {
        for ((k, v) in doc.tags) if (k != "offset") append("[").append(k).append(":").append(v).append("]\n")
        for (l in doc.lines.sortedBy { it.timeMs }) append(stamp(l.timeMs)).append(l.text).append("\n")
    }

    private fun toMs(m: MatchResult): Long {
        val (min, sec, frac) = m.destructured
        val fracMs = when (frac.length) {
            0 -> 0L
            1 -> frac.toLong() * 100
            2 -> frac.toLong() * 10
            else -> frac.toLong()
        }
        return min.toLong() * 60_000 + sec.toLong() * 1_000 + fracMs
    }

    private fun stamp(ms: Long) = "[%02d:%02d.%03d]".format(ms / 60_000, (ms / 1_000) % 60, ms % 1_000)
}
