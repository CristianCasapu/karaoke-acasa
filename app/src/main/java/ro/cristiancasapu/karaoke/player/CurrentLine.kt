package ro.cristiancasapu.karaoke.player

import ro.cristiancasapu.karaoke.lyrics.LrcLine

object CurrentLine {
    /** Index of the last line whose time has come (binary search), or -1 before the first line. */
    fun index(lines: List<LrcLine>, positionMs: Long): Int {
        var lo = 0
        var hi = lines.size - 1
        var found = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                found = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return found
    }
}
