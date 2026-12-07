package ro.cristiancasapu.karaoke.settings

import kotlin.math.pow

/**
 * The song's key, in steps (#41, owner 2026-12-07): −4…+4, a general step in Settings for every song and a song's
 * own step, set from the player, first. Stored as "path\tsteps" lines.
 */
object Transpose {
    const val MIN = -4
    const val MAX = 4

    fun clamp(n: Int): Int = n.coerceIn(MIN, MAX)

    /** The step a song plays at: its own, else the general one; a song without a path takes the general one. */
    fun effective(path: String?, own: Map<String, Int>, general: Int): Int = clamp(path?.let { own[it] } ?: general)

    /** The player's pitch factor (speed stays 1): 2^(n/12). */
    fun pitch(n: Int): Float = 2.0.pow(clamp(n) / 12.0).toFloat()

    /** One step more or less for [path], from what is stored; a song equal to the general step keeps no setting. */
    fun shift(own: Map<String, Int>, general: Int, path: String, delta: Int): Map<String, Int> {
        val n = clamp(effective(path, own, general) + delta)
        return if (n == clamp(general)) own - path else own + (path to n)
    }

    /** The settings that stay once the general step is [general]: the songs equal to it go. */
    fun withGeneral(own: Map<String, Int>, general: Int): Map<String, Int> = own.filterValues { it != clamp(general) }

    fun encode(m: Map<String, Int>): Set<String> = m.map { (p, n) -> "$p\t$n" }.toSet()

    fun decode(s: Set<String>): Map<String, Int> = s.mapNotNull { line ->
        val cut = line.lastIndexOf('\t')
        if (cut <= 0) return@mapNotNull null
        val n = line.substring(cut + 1).toIntOrNull() ?: return@mapNotNull null
        line.substring(0, cut) to clamp(n)
    }.toMap()

    fun remap(s: Set<String>, moves: Map<String, String>): Set<String> =
        encode(decode(s).entries.associate { (p, n) -> (moves[p] ?: p) to n })
}
